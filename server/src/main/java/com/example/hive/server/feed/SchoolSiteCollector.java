package com.example.hive.server.feed;

import com.example.hive.protocol.MessageType;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.payload.EventPayloads;
import com.example.hive.server.db.AuthRepository;
import com.example.hive.server.db.FeedRepository;
import com.example.hive.server.net.SessionManager;
import com.example.hive.server.util.ServerLogger;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.jsoup.select.Elements;

/**
 * Collecteur périodique des actualités du site web officiel de l'école (RSS ou HTML).
 * Tolère l'absence de connexion internet : les articles déjà en cache restent accessibles.
 */
public class SchoolSiteCollector {

    private final String siteUrl;
    private final FeedRepository feedRepo;
    private final AuthRepository authRepo;
    private final SessionManager sessionManager;

    public SchoolSiteCollector(
            String siteUrl,
            FeedRepository feedRepo,
            AuthRepository authRepo,
            SessionManager sessionManager) {
        this.siteUrl = siteUrl;
        this.feedRepo = feedRepo;
        this.authRepo = authRepo;
        this.sessionManager = sessionManager;
    }

    public void collectOnceSafe() {
        try {
            int added = collectOnce();
            if (added > 0) {
                ServerLogger.info("COLLECTOR", added + " nouvelle(s) actualité(s) collectée(s) depuis le site.");
            }
        } catch (IOException e) {
            ServerLogger.warn("COLLECTOR", "Site de l'école inaccessible (mode hors ligne ?) : " + e.getMessage());
        } catch (Exception e) {
            ServerLogger.error("COLLECTOR", "Échec collecte du site", e);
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
            String summary = textOrEmpty(item.selectFirst("description, summary, content"));
            if (!title.isEmpty() && !link.isEmpty()) {
                if (storeAndNotify(title, Jsoup.parse(summary).text(), link)) {
                    count++;
                }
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
            if (!title.isEmpty() && !url.isEmpty()) {
                if (storeAndNotify(title, text, url)) {
                    count++;
                }
            }
        }
        return count;
    }

    private boolean storeAndNotify(String title, String body, String url) throws SQLException {
        FeedPost post = feedRepo.publishFromSchoolSite(title, body, url, System.currentTimeMillis());
        if (post == null) {
            return false;
        }
        List<Long> allUsers = authRepo.findAllUserIdsByScope("ALL", null);
        sessionManager.pushEventToUsers(
                allUsers, MessageType.EVT_FEED_POST, new EventPayloads.FeedPostEvent(post));
        return true;
    }

    private static String textOrEmpty(Element el) {
        return el != null ? el.text().trim() : "";
    }
}
