package com.example.hive.server.db;

import com.example.hive.protocol.model.Attachment;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.model.FeedSource;
import com.example.hive.protocol.model.FeedTarget;
import com.example.hive.protocol.model.TargetScope;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Accès aux donnees du fil d'actualites et des accuses de lecture d'annonces.
 */
public class FeedRepository {

    public static final class FeedPage {
        public final List<FeedPost> posts;
        public final boolean hasMore;

        public FeedPage(List<FeedPost> posts, boolean hasMore) {
            this.posts = posts;
            this.hasMore = hasMore;
        }
    }

    private final Database db;

    public FeedRepository(Database db) {
        this.db = db;
    }

    public FeedPage listPosts(
            Long filiereId,
            Long salleId,
            boolean privilegedViewer,
            Long beforeId,
            int limit,
            String sourceFilter) throws SQLException {
        return db.query(conn -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT id, source, title, body, author_id, author_label, target_scope, target_id, "
                            + "pinned, urgent, published_at, url FROM feed_posts WHERE deleted = 0 ");
            List<Object> params = new ArrayList<>();

            if (sourceFilter != null && !"ALL".equalsIgnoreCase(sourceFilter)) {
                sql.append("AND source = ? ");
                params.add(sourceFilter);
            }
            if (!privilegedViewer) {
                sql.append("AND (target_scope = 'ALL' ");
                if (filiereId != null) {
                    sql.append("OR (target_scope = 'FILIERE' AND target_id = ?) ");
                    params.add(filiereId);
                }
                if (salleId != null) {
                    sql.append("OR (target_scope = 'SALLE' AND target_id = ?) ");
                    params.add(salleId);
                }
                sql.append(") ");
            }
            if (beforeId != null) {
                sql.append("AND id < ? ");
                params.add(beforeId);
            }
            sql.append("ORDER BY id DESC LIMIT ?");
            params.add(limit + 1);

            List<FeedPost> posts = new ArrayList<>();
            boolean hasMore = false;
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (posts.size() == limit) {
                            hasMore = true;
                            break;
                        }
                        posts.add(mapPost(conn, rs));
                    }
                }
            }
            return new FeedPage(posts, hasMore);
        });
    }

    public FeedPost publishInternal(
            long authorId,
            String authorLabel,
            String title,
            String body,
            FeedTarget target,
            boolean pinned,
            boolean urgent,
            List<Long> attachmentIds) throws SQLException {
        long now = System.currentTimeMillis();
        FeedTarget safeTarget = target != null ? target : FeedTarget.all();

        return db.inTransaction(conn -> {
            if (attachmentIds != null) {
                for (Long fileId : attachmentIds) {
                    if (fileId == null || !FileRepository.fileExists(conn, fileId)) {
                        throw new IllegalArgumentException("FILE_NOT_FOUND:" + fileId);
                    }
                }
            }
            String sql = """
                    INSERT INTO feed_posts(
                        source, title, body, author_id, author_label,
                        target_scope, target_id, pinned, urgent, published_at, url, deleted
                    ) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, 0)
                    """;
            long postId;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, FeedSource.INTERNAL.name());
                ps.setString(2, title);
                ps.setString(3, body);
                ps.setLong(4, authorId);
                ps.setString(5, authorLabel);
                ps.setString(6, safeTarget.getScope().name());
                if (safeTarget.getId() != null) {
                    ps.setLong(7, safeTarget.getId());
                } else {
                    ps.setNull(7, Types.INTEGER);
                }
                ps.setInt(8, pinned ? 1 : 0);
                ps.setInt(9, urgent ? 1 : 0);
                ps.setLong(10, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    postId = keys.getLong(1);
                }
            }
            if (attachmentIds != null && !attachmentIds.isEmpty()) {
                try (PreparedStatement att = conn.prepareStatement(
                        "INSERT INTO feed_attachments(post_id, file_id, position) VALUES(?, ?, ?)")) {
                    for (int i = 0; i < attachmentIds.size(); i++) {
                        att.setLong(1, postId);
                        att.setLong(2, attachmentIds.get(i));
                        att.setInt(3, i);
                        att.addBatch();
                    }
                    att.executeBatch();
                }
            }
            return findById(conn, postId);
        });
    }

    public FeedPost publishFromSchoolSite(String title, String body, String url, long publishedAt)
            throws SQLException {
        return db.inTransaction(conn -> {
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT id FROM feed_posts WHERE url = ?")) {
                check.setString(1, url);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        return null;
                    }
                }
            }
            String sql = """
                    INSERT INTO feed_posts(
                        source, title, body, author_id, author_label,
                        target_scope, target_id, pinned, urgent, published_at, url, deleted
                    ) VALUES(?, ?, ?, NULL, ?, 'ALL', NULL, 0, 0, ?, ?, 0)
                    """;
            long postId;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, FeedSource.SCHOOL_SITE.name());
                ps.setString(2, title);
                ps.setString(3, body);
                ps.setString(4, "Site de l'ecole");
                ps.setLong(5, publishedAt);
                ps.setString(6, url);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    postId = keys.getLong(1);
                }
            }
            return findById(conn, postId);
        });
    }

    public FeedPost findById(long postId) throws SQLException {
        return db.query(conn -> findById(conn, postId));
    }

    public boolean softDelete(long postId) throws SQLException {
        return db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE feed_posts SET deleted = 1 WHERE id = ? AND deleted = 0")) {
                ps.setLong(1, postId);
                return ps.executeUpdate() > 0;
            }
        });
    }

    public boolean ackPost(long postId, long userId) throws SQLException {
        long now = System.currentTimeMillis();
        return db.inTransaction(conn -> {
            if (findById(conn, postId) == null) {
                return false;
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT OR IGNORE INTO feed_acks(post_id, user_id, acked_at) VALUES(?, ?, ?)")) {
                ps.setLong(1, postId);
                ps.setLong(2, userId);
                ps.setLong(3, now);
                ps.executeUpdate();
            }
            return true;
        });
    }

    /** Attache une image déjà stockée à une annonce collectée sur le site de l'école. */
    public void attachFile(long postId, long fileId) throws SQLException {
        db.inTransaction(conn -> {
            String sql = "INSERT OR IGNORE INTO feed_attachments(post_id, file_id, position) "
                    + "SELECT ?, ?, COALESCE(MAX(position) + 1, 0) FROM feed_attachments WHERE post_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, postId);
                ps.setLong(2, fileId);
                ps.setLong(3, postId);
                ps.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private static FeedPost findById(Connection conn, long postId) throws SQLException {
        String sql = "SELECT id, source, title, body, author_id, author_label, target_scope, target_id, "
                + "pinned, urgent, published_at, url FROM feed_posts WHERE id = ? AND deleted = 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, postId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapPost(conn, rs) : null;
            }
        }
    }

    private static FeedPost mapPost(Connection conn, ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        long authorRaw = rs.getLong("author_id");
        Long authorId = rs.wasNull() ? null : authorRaw;
        long targetIdRaw = rs.getLong("target_id");
        Long targetId = rs.wasNull() ? null : targetIdRaw;
        List<Attachment> attachments = FileRepository.loadAttachments(
                conn, "feed_attachments", "post_id", id);

        FeedPost post = new FeedPost();
        post.setId(id);
        post.setSource(FeedSource.valueOf(rs.getString("source")));
        post.setTitle(rs.getString("title"));
        post.setBody(rs.getString("body"));
        post.setAuthorId(authorId);
        post.setAuthorLabel(rs.getString("author_label"));
        post.setTarget(new FeedTarget(TargetScope.valueOf(rs.getString("target_scope")), targetId));
        post.setPinned(rs.getInt("pinned") != 0);
        post.setUrgent(rs.getInt("urgent") != 0);
        post.setPublishedAt(rs.getLong("published_at"));
        post.setUrl(rs.getString("url"));
        post.setAttachments(attachments);
        return post;
    }
}
