package com.example.hive.server.db;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Journal d'audit en base de données pour les actions sensibles et d'administration.
 */
public class AuditRepository {

    private final Database db;

    public AuditRepository(Database db) {
        this.db = db;
    }

    public void log(Long actorId, String action, String details) {
        long now = System.currentTimeMillis();
        try {
            db.query(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO audit_logs(actor_id, action, details, created_at) VALUES(?, ?, ?, ?)")) {
                    if (actorId != null) {
                        ps.setLong(1, actorId);
                    } else {
                        ps.setNull(1, Types.INTEGER);
                    }
                    ps.setString(2, action);
                    ps.setString(3, details);
                    ps.setLong(4, now);
                    ps.executeUpdate();
                }
                return null;
            });
        } catch (SQLException ignored) {
            // L'échec de l'audit ne doit pas faire planter l'action principale déjà journalisée.
        }
    }
}
