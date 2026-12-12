package com.example.hive.server.feed;

import com.example.hive.protocol.MessageType;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.payload.EventPayloads;
import com.example.hive.server.db.AuthRepository;
import com.example.hive.server.db.FeedRepository;
import com.example.hive.server.db.FileRepository;
import com.example.hive.server.net.SessionManager;
import com.example.hive.server.util.ServerLogger;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.jsoup.select.Elements;

/**
 * Collecteur periodique des actualites du site web officiel de l'ecole (RSS ou HTML).
 * Telecharge le texte integral et l'illustration cote serveur : le telephone n'a jamais besoin d'internet.
 * Tolere l'absence de connexion : les articles deja en cache restent accessibles.
 */
public class SchoolSiteCollector {

    private static final long MAX_IMAGE_BYTES = 5_000_000L;

    private final String siteUrl;
    private final FeedRepository feedRepo;
    private final AuthRepository authRepo;
    private final SessionManager sessionManager;
    private final FileRepository fileRepo;
    private final Path storageDir;

    /** Constructeur sans stockage de fichiers (utilise par les tests). */
    public SchoolSiteCollector(
            String siteUrl,
            FeedRepository feedRepo,
            AuthRepository authRepo,
            SessionManager sessionManager) {
        this(siteUrl, feedRepo, authRepo, sessionManager, null, null);
    }

    public SchoolSiteCollector(
            String siteUrl,
            FeedRepository feedRepo,
            AuthRepository authRepo,
            SessionManager sessionManager,
            FileRepository fileRepo,
            Path storageDir) {
        this.siteUrl = siteUrl;
        this.feedRepo = feedRepo;
        this.authRepo = authRepo;
        this.sessionManager = sessionManager;
        this.fileRepo = fileRepo;
        this.storageDir = storageDir;
    }

    public void collectOnceSafe() {
        try {
            int added = collectOnce();
            if (added > 0) {
                ServerLogger.info("COLLECTOR", added + " nouvelle(s) actualite(s) collectee(s) depuis le site.");
            }
        } catch (IOException e) {
            ServerLogger.warn("COLLECTOR", "Site de l'ecole inaccessible (mode hors ligne ?) : " + e.getMessage());
        } catch (Exception e) {
            ServerLogger.error("COLLECTOR", "echec collecte du site", e);
        }
    }

    public int collectOnce() throws IOException, SQLException {
        String body = Jsoup.connect(siteUrl)
                .userAgent("HiveSchoolCollector/0.1")
                .timeout(10_000)
                .ignoreContentType(true)
                .execute()
                .body();
        return parseAndStore(body, siteUrl);
    }

    public int parseAndStore(String rawContent, String baseUrl) throws SQLException {
        if (rawContent == null || rawContent.isBlank()) {
            return 0;
        }
        String trimmed = rawContent.trim();
        if (trimmed.startsWith("<?xml") || trimmed.contains("<rss") || trimmed.contains("<feed")) {
            return parseRssOrAtom(trimmed);
        }
        return parseHtml(trimmed, baseUrl);
    }

    private int parseRssOrAtom(String xml) throws SQLException {
        Document doc = Jsoup.parse(xml, "", Parser.xmlParser());
        Elements items = doc.select("item, entry");
        int count = 0;
        for (Element item : items) {
            String title = textOrEmpty(item.selectFirst("title"));
            String link = textOrEmpty(item.selectFirst("link"));
            if (link.isEmpty()) {
                Element linkEl = item.selectFirst("link[href]");
                if (linkEl != null) {
                    link = linkEl.attr("abs:href");
                    if (link.isEmpty()) {
                        link = linkEl.attr("href");
                    }
                }
            }
            Element contentEl = childByLocalName(item, "encoded");
            String contentHtml = contentEl != null ? contentEl.data() : "";
            if (!contentHtml.contains("<") && contentEl != null) {
                contentHtml = contentEl.html();
            }
            contentHtml = Parser.unescapeEntities(contentHtml, false);

            String summary = textOrEmpty(item.selectFirst("description, summary"));
            String body = contentHtml.contains("<")
                    ? htmlToText(contentHtml)
                    : Jsoup.parse(summary).text();
            body = stripWordpressFooter(body);
            if (!title.isEmpty() && !link.isEmpty()
                    && storeAndNotify(title, body, link, findImageUrl(contentHtml, link),
                            parsePublishedAt(item))) {
                count++;
            }
        }
        return count;
    }

    private int parseHtml(String html, String baseUrl) throws SQLException {
        Document doc = Jsoup.parse(html, baseUrl);
        Elements articles = doc.select("article");
        int count = 0;
        for (Element article : articles) {
            Element linkEl = article.selectFirst("a[href]");
            Element titleEl = article.selectFirst("h1, h2, h3, a[href]");
            if (linkEl == null || titleEl == null) {
                continue;
            }
            String title = titleEl.text().trim();
            String url = linkEl.absUrl("href");
            if (url.isEmpty()) {
                url = linkEl.attr("href");
            }
            String text = article.text().trim();
            if (!title.isEmpty() && !url.isEmpty()
                    && storeAndNotify(title, text, url, findImageUrl(article.html(), url),
                            System.currentTimeMillis())) {
                count++;
            }
        }
        return count;
    }

    private boolean storeAndNotify(
            String title, String body, String url, String imageUrl, long publishedAt) throws SQLException {
        FeedPost post = feedRepo.publishFromSchoolSite(title, body, url, publishedAt);
        if (post == null) {
            return false;
        }
        Long fileId = imageUrl == null ? null : storeImage(imageUrl);
        if (fileId != null) {
            feedRepo.attachFile(post.getId(), fileId);
        }
        List<Long> allUsers = authRepo.findAllUserIdsByScope("ALL", null);
        sessionManager.pushEventToUsers(
                allUsers, MessageType.EVT_FEED_POST, new EventPayloads.FeedPostEvent(post));
        return true;
    }

    /** Telecharge l'illustration sur le serveur et l'enregistre dans le stockage local. */
    private Long storeImage(String imageUrl) {
        if (fileRepo == null || storageDir == null) {
            return null;
        }
        try {
            byte[] bytes = Jsoup.connect(imageUrl)
                    .userAgent("HiveSchoolCollector/0.1")
                    .timeout(10_000)
                    .ignoreContentType(true)
                    .execute()
                    .bodyAsBytes();
            if (bytes.length < 100 || bytes.length > MAX_IMAGE_BYTES) {
                return null;
            }
            Long owner = authRepo.findFirstUserId();
            if (owner == null) {
                return null;
            }
            Files.createDirectories(storageDir);
            String storedName = UUID.randomUUID() + ".bin";
            Files.write(storageDir.resolve(storedName), bytes);
            String originalName = imageUrl.substring(imageUrl.lastIndexOf('/') + 1);
            if (originalName.length() > 120) {
                originalName = originalName.substring(originalName.length() - 120);
            }
            return fileRepo.createFile(owner, originalName, storedName, mimeOf(imageUrl),
                    bytes.length, null);
        } catch (Exception e) {
            ServerLogger.warn("COLLECTOR", "Illustration ignoree : " + e.getMessage());
            return null;
        }
    }

    private static String findImageUrl(String html, String baseUrl) {
        if (html == null || html.isBlank()) {
            return null;
        }
        Document doc = Jsoup.parse(html, baseUrl);
        for (Element img : doc.select("img[src]")) {
            String url = img.absUrl("src");
            if (url.isEmpty()) {
                url = img.attr("src");
            }
            String lower = url.toLowerCase(Locale.ROOT);
            if (lower.contains("/wp-content/uploads/")
                    && !lower.contains("logo") && !lower.contains("icone") && !lower.contains("icon")) {
                return url;
            }
        }
        return null;
    }

    private static String mimeOf(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }

    private static long parsePublishedAt(Element item) {
        Element dateEl = item.selectFirst("pubDate, published, updated");
        if (dateEl != null) {
            try {
                return ZonedDateTime.parse(dateEl.text().trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
                        .toInstant().toEpochMilli();
            } catch (Exception ignored) {
                // Date absente ou non conforme : on garde la date de collecte.
            }
        }
        return System.currentTimeMillis();
    }

    private static Element childByLocalName(Element parent, String localName) {
        for (Element child : parent.children()) {
            String tag = child.tagName();
            int colon = tag.indexOf(':');
            String simple = colon >= 0 ? tag.substring(colon + 1) : tag;
            if (simple.equalsIgnoreCase(localName)) {
                return child;
            }
        }
        return null;
    }

    /** Convertit le HTML d'un article en texte lisible, en conservant les sauts de ligne. */
    private static String htmlToText(String html) {
        Document doc = Jsoup.parse(html);
        StringBuilder sb = new StringBuilder();
        appendText(doc.body(), sb);
        return cleanText(sb.toString());
    }

    private static void appendText(Element element, StringBuilder sb) {
        for (Node node : element.childNodes()) {
            if (node instanceof TextNode) {
                String text = ((TextNode) node).getWholeText().replace('\u00a0', ' ').trim();
                if (!text.isEmpty()) {
                    if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') {
                        sb.append(' ');
                    }
                    sb.append(text);
                }
            } else if (node instanceof Element) {
                Element child = (Element) node;
                String name = child.normalName();
                if ("script".equals(name) || "style".equals(name)) {
                    continue;
                }
                if ("br".equals(name)) {
                    sb.append('\n');
                    continue;
                }
                appendText(child, sb);
                if (child.isBlock() || "li".equals(name)) {
                    sb.append('\n');
                }
            }
        }
    }

    /** Retire le pied de page automatique ajoute par WordPress dans le flux RSS. */
    private static String stripWordpressFooter(String body) {
        StringBuilder sb = new StringBuilder();
        for (String line : body.split("\\R")) {
            if (line.contains("est apparu en premier") || line.contains("appeared first on")) {
                continue;
            }
            sb.append(line).append('\n');
        }
        return cleanText(sb.toString()).trim();
    }

    private static String cleanText(String raw) {
        String[] lines = raw.split("\\R");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.replaceAll("[ \\t]+", " ").trim();
            if (trimmed.isEmpty()) {
                if (sb.length() > 0 && !sb.toString().endsWith("\n\n")) {
                    sb.append('\n');
                }
            } else {
                sb.append(trimmed).append('\n');
            }
        }
        return sb.toString().trim();
    }

    private static String textOrEmpty(Element el) {
        return el != null ? el.text().trim() : "";
    }
}
