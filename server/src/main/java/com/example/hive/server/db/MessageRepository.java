package com.example.hive.server.db;

import com.example.hive.protocol.model.Attachment;
import com.example.hive.protocol.model.Message;
import com.example.hive.protocol.model.MessageKind;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Accès aux données des messages et accusés de lecture.
 */
public class MessageRepository {

    public static final class SendResult {
        public final Message message;
        public final boolean created;

        public SendResult(Message message, boolean created) {
            this.message = message;
            this.created = created;
        }
    }

    public static final class HistoryPage {
        public final List<Message> messages;
        public final boolean hasMore;

        public HistoryPage(List<Message> messages, boolean hasMore) {
            this.messages = messages;
            this.hasMore = hasMore;
        }
    }

    private final Database db;

    public MessageRepository(Database db) {
        this.db = db;
    }

    public SendResult createMessageIdempotent(
            long senderId,
            String clientId,
            long groupId,
            MessageKind kind,
            String body,
            List<Long> attachmentIds) throws SQLException {
        long now = System.currentTimeMillis();
        return db.inTransaction(conn -> {
            Message existing = findBySenderAndClientId(conn, senderId, clientId);
            if (existing != null) {
                return new SendResult(existing, false);
            }
            if (attachmentIds != null) {
                for (Long fileId : attachmentIds) {
                    if (fileId == null || !FileRepository.fileExists(conn, fileId)) {
                        throw new IllegalArgumentException("FILE_NOT_FOUND:" + fileId);
                    }
                }
            }
            long messageId;
            String sql = """
                    INSERT INTO messages(client_id, group_id, sender_id, kind, body, sent_at)
                    VALUES(?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, clientId);
                ps.setLong(2, groupId);
                ps.setLong(3, senderId);
                ps.setString(4, kind.name());
                ps.setString(5, body);
                ps.setLong(6, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    messageId = keys.getLong(1);
                }
            }
            if (attachmentIds != null && !attachmentIds.isEmpty()) {
                try (PreparedStatement att = conn.prepareStatement(
                        "INSERT INTO message_attachments(message_id, file_id, position) VALUES(?, ?, ?)")) {
                    for (int i = 0; i < attachmentIds.size(); i++) {
                        att.setLong(1, messageId);
                        att.setLong(2, attachmentIds.get(i));
                        att.setInt(3, i);
                        att.addBatch();
                    }
                    att.executeBatch();
                }
            }
            return new SendResult(findById(conn, messageId), true);
        });
    }

    public HistoryPage listHistory(long groupId, Long beforeId, int limit) throws SQLException {
        return db.query(conn -> {
            String sql = beforeId == null
                    ? "SELECT id, client_id, group_id, sender_id, kind, body, sent_at "
                            + "FROM messages WHERE group_id = ? ORDER BY id DESC LIMIT ?"
                    : "SELECT id, client_id, group_id, sender_id, kind, body, sent_at "
                            + "FROM messages WHERE group_id = ? AND id < ? ORDER BY id DESC LIMIT ?";
            List<Message> list = new ArrayList<>();
            boolean hasMore = false;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, groupId);
                if (beforeId == null) {
                    ps.setInt(2, limit + 1);
                } else {
                    ps.setLong(2, beforeId);
                    ps.setInt(3, limit + 1);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (list.size() == limit) {
                            hasMore = true;
                            break;
                        }
                        list.add(mapMessage(conn, rs));
                    }
                }
            }
            Collections.reverse(list);
            return new HistoryPage(list, hasMore);
        });
    }

    public void markRead(long groupId, long userId, long upToId) throws SQLException {
        long now = System.currentTimeMillis();
        db.inTransaction(conn -> {
            String sql = """
                    INSERT INTO read_receipts(group_id, user_id, up_to_id, updated_at)
                    VALUES(?, ?, ?, ?)
                    ON CONFLICT(group_id, user_id) DO UPDATE SET
                        up_to_id = MAX(read_receipts.up_to_id, excluded.up_to_id),
                        updated_at = excluded.updated_at
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, groupId);
                ps.setLong(2, userId);
                ps.setLong(3, upToId);
                ps.setLong(4, now);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static Message findBySenderAndClientId(Connection conn, long senderId, String clientId)
            throws SQLException {
        String sql = "SELECT id, client_id, group_id, sender_id, kind, body, sent_at "
                + "FROM messages WHERE sender_id = ? AND client_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, senderId);
            ps.setString(2, clientId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMessage(conn, rs) : null;
            }
        }
    }

    private static Message findById(Connection conn, long messageId) throws SQLException {
        String sql = "SELECT id, client_id, group_id, sender_id, kind, body, sent_at "
                + "FROM messages WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMessage(conn, rs) : null;
            }
        }
    }

    private static Message mapMessage(Connection conn, ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        List<Attachment> attachments = FileRepository.loadAttachments(
                conn, "message_attachments", "message_id", id);
        return new Message(
                id,
                rs.getString("client_id"),
                rs.getLong("group_id"),
                rs.getLong("sender_id"),
                MessageKind.valueOf(rs.getString("kind")),
                rs.getString("body"),
                attachments,
                rs.getLong("sent_at"));
    }
}
