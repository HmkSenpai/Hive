package com.example.hive.server.net;

import com.example.hive.protocol.MessageType;
import com.example.hive.protocol.envelope.EventEnvelope;
import com.example.hive.protocol.payload.EventPayloads;
import com.example.hive.server.db.EventRepository;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registre des connexions TCP actives par utilisateur et diffusion des événements temps réel.
 */
public class SessionManager {

    private final EventRepository eventRepository;
    private final Map<Long, ClientConnection> activeConnections = new ConcurrentHashMap<>();

    public SessionManager(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    public void register(long userId, ClientConnection connection) {
        ClientConnection previous = activeConnections.put(userId, connection);
        if (previous != null && previous != connection) {
            EventEnvelope evt = EventEnvelope.of(
                    MessageType.EVT_FORCE_LOGOUT,
                    0L,
                    new EventPayloads.ForceLogoutEvent("SESSION_REPLACED"));
            previous.sendEventAndClose(evt);
        }
    }

    public void unregister(long userId, ClientConnection connection) {
        activeConnections.remove(userId, connection);
    }

    public void pushEventToUser(long userId, String type, Object payload) throws SQLException {
        EventEnvelope evt = eventRepository.appendEvent(userId, type, payload);
        ClientConnection conn = activeConnections.get(userId);
        if (conn != null) {
            conn.sendEvent(evt);
        }
    }

    public void pushEventToUsers(Collection<Long> userIds, String type, Object payload) throws SQLException {
        for (Long userId : userIds) {
            if (userId != null) {
                pushEventToUser(userId, type, payload);
            }
        }
    }

    public ClientConnection getConnection(long userId) {
        return activeConnections.get(userId);
    }
}
