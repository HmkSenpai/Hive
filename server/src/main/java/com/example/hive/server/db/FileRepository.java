package com.example.hive.server.db;

import com.example.hive.protocol.model.Attachment;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Accès aux métadonnées des fichiers et messages vocaux stockés sur disque.
 */
public class FileRepository {

    public static final class StoredFile {
        public final Attachment attachment;
        public final long uploaderId;
        public final String storedName;

        public StoredFile(Attachment attachment, long uploaderId, String storedName) {
            this.attachment = attachment;
            this.uploaderId = uploaderId;
            this.storedName = storedName;
        }
    }

    private final Database db;

    public FileRepository(Database db) {
        this.db = db;
    }

    public long createFile(
            long uploaderId,
            String originalName,
            String storedName,
            String mime,
            long size,
            Long durationMs) throws SQLException {
        long now = System.currentTimeMillis();
        return db.inTransaction(conn -> {
            String sql = """
                    INSERT INTO files(uploader_id, original_name, stored_name, mime, size, duration_ms, created_at)
                    VALUES(?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, uploaderId);
                ps.setString(2, originalName);
                ps.setString(3, storedName);
                ps.setString(4, mime);
                ps.setLong(5, size);
                if (durationMs != null) {
                    ps.setLong(6, durationMs);
                } else {
                    ps.setNull(6, Types.INTEGER);
                }
                ps.setLong(7, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    return keys.getLong(1);
                }
            }
        });
    }

    public StoredFile findById(long fileId) throws SQLException {
        return db.query(conn -> {
            String sql = """
                    SELECT id, uploader_id, original_name, stored_name, mime, size, duration_ms
                    FROM files
                    WHERE id = ?
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, fileId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    long durRaw = rs.getLong("duration_ms");
                    Long durationMs = rs.wasNull() ? null : durRaw;
                    Attachment att = new Attachment(
                            rs.getLong("id"),
                            rs.getString("original_name"),
                            rs.getString("mime"),
                            rs.getLong("size"),
                            durationMs);
                    return new StoredFile(att, rs.getLong("uploader_id"), rs.getString("stored_name"));
                }
            }
        });
    }

    static List<Attachment> loadAttachments(Connection conn, String joinTable, String fkColumn, long parentId)
            throws SQLException {
        String sql = "SELECT f.id, f.original_name, f.mime, f.size, f.duration_ms "
                + "FROM files f INNER JOIN " + joinTable + " jt ON jt.file_id = f.id "
                + "WHERE jt." + fkColumn + " = ? ORDER BY jt.position ASC";
        List<Attachment> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, parentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long durRaw = rs.getLong("duration_ms");
                    Long durationMs = rs.wasNull() ? null : durRaw;
                    list.add(new Attachment(
                            rs.getLong("id"),
                            rs.getString("original_name"),
                            rs.getString("mime"),
                            rs.getLong("size"),
                            durationMs));
                }
            }
        }
        return list;
    }

    static boolean fileExists(Connection conn, long fileId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM files WHERE id = ?")) {
            ps.setLong(1, fileId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}
