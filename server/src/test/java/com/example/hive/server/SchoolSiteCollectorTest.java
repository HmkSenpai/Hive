package com.example.hive.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.hive.protocol.model.FeedSource;
import com.example.hive.server.db.AuthRepository;
import com.example.hive.server.db.Database;
import com.example.hive.server.db.EventRepository;
import com.example.hive.server.db.FeedRepository;
import com.example.hive.server.feed.SchoolSiteCollector;
import com.example.hive.server.net.SessionManager;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SchoolSiteCollectorTest {

    @TempDir
    Path tempDir;

    @Test
    void parsesRssAndHtmlWithoutDuplicatingUrls() throws Exception {
        try (Database db = new Database(tempDir.resolve("collector.db"))) {
            FeedRepository feedRepo = new FeedRepository(db);
            AuthRepository authRepo = new AuthRepository(db);
            SessionManager sessionManager = new SessionManager(new EventRepository(db));
            SchoolSiteCollector collector = new SchoolSiteCollector(
                    "https://ecole.local/rss", feedRepo, authRepo, sessionManager);

            String rss = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <rss version="2.0">
                      <channel>
                        <item>
                          <title>Calendrier des examens</title>
                          <link>https://ecole.local/news/examens</link>
                          <description>Session de janvier confirmée.</description>
                        </item>
                      </channel>
                    </rss>
                    """;
            assertEquals(1, collector.parseAndStore(rss, "https://ecole.local"));
            assertEquals(0, collector.parseAndStore(rss, "https://ecole.local"));

            String html = """
                    <html><body>
                      <article>
                        <h2>Journée culturelle</h2>
                        <p>Rendez-vous vendredi au campus.</p>
                        <a href="https://ecole.local/news/culture">Lire la suite</a>
                      </article>
                    </body></html>
                    """;
            assertEquals(1, collector.parseAndStore(html, "https://ecole.local"));

            FeedRepository.FeedPage page = feedRepo.listPosts(null, null, true, null, 20, "SCHOOL_SITE");
            assertEquals(2, page.posts.size());
            assertEquals(FeedSource.SCHOOL_SITE, page.posts.get(0).getSource());
        }
    }
}
