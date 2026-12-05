package com.example.hive.server.db;

import com.example.hive.protocol.ProtocolException;
import com.example.hive.protocol.ProtocolJson;
import com.example.hive.protocol.envelope.EventEnvelope;
import com.google.gson.JsonObject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestion de la séquence d'événements par utilisateur pour la resynchronisation.
 */
public class EventRepository {

    public static final class SyncResult {
        public final List<EventEnvelope> events;
        public final boolean complete;

        public SyncResult(List<EventEnvelope> events, boolean complete) {
            this.events = events;
            this.complete = complete;
        }
    }

    private final Database db;

    public EventRepository(Database db) {
        this.db = db;
    }

    public long getLastSeq(long userId) throws SQLException {
        return db.query(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT last_seq FROM user_seq_counters WHERE user_id = ?")) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong("last_seq") : 0L;
                }
            }
        });
    }

    public EventEnvelope appendEvent(long userId, String type, Object payloadObj) throws SQLException {
        JsonObject payload = ProtocolJson.toJsonObject(payloadObj);
        String payloadJson = ProtocolJson.toJson(payload);
        long now = System.currentTimeMillis();

        return db.inTransaction(conn -> appendEventInTx(conn, userId, type, payload, payloadJson, now));
    }

    public static EventEnvelope appendEventInTx(
            Connection conn,
            long userId,
            String type,
            JsonObject payload,
            String payloadJson,
            long now) throws SQLException {
        try (PreparedStatement init = conn.prepareStatement(
                "INSERT OR IGNORE INTO user_seq_counters(user_id, last_seq) VALUES(?, 0)")) {
            init.setLong(1, userId);
            init.executeUpdate();
        }
        try (PreparedStatement inc = conn.prepareStatement(
                "UPDATE user_seq_counters SET last_seq = last_seq + 1 WHERE user_id = ?")) {
            inc.setLong(1, userId);
            inc.executeUpdate();
        }
        long seq;
        try (PreparedStatement get = conn.prepareStatement(
                "SELECT last_seq FROM user_seq_counters WHERE user_id = ?")) {
            get.setLong(1, userId);
            try (ResultSet rs = get.executeQuery()) {
                rs.next();
                seq = rs.getLong("last_seq");
            }
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO user_events(user_id, seq, type, payload_json, created_at) VALUES(?, ?, ?, ?, ?)")) {
            ins.setLong(1, userId);
            ins.setLong(2, seq);
            ins.setString(3, type);
            ins.setString(4, payloadJson);
            ins.setLong(5, now);
            ins.executeUpdate();
        }
        return new EventEnvelope(type, seq, payload);
    }

    public SyncResult listEventsSince(long userId, long lastSeq, int maxEvents) throws SQLException {
        return db.query(conn -> {
            String sql = """
                    SELECT seq, type, payload_json
                    FROM user_events
                    WHERE user_id = ? AND seq > ?
                    ORDER BY seq ASC
                    LIMIT ?
                    """;
            List<EventEnvelope> events = new ArrayList<>();
            boolean hasOverflow = false;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, userId);
                ps.setLong(2, lastSeq);
                ps.setInt(3, maxEvents + 1);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (events.size() == maxEvents) {
                            hasOverflow = true;
                            break;
                        }
                        long seq = rs.getLong("seq");
                        String type = rs.getString("type");
                        String json = rs.getString("payload_json");
                        try {
                            events.add(new EventEnvelope(type, seq, ProtocolJson.parseObject(json)));
                        } catch (ProtocolException e) {
                            throw new SQLException("Payload d'événement corrompu pour seq=" + seq, e);
                        }
                    }
                }
            }
            return new SyncResult(events, !hasOverflow);
        });
    }
}
