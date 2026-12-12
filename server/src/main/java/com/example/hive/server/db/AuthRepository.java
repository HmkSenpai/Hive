package com.example.hive.server.db;

import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.model.Role;
import com.example.hive.protocol.model.User;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.mindrot.jbcrypt.BCrypt;

/**
 * Accès aux donnees utilisateurs et sessions d'authentification.
 */
public class AuthRepository {

    public static final class UserRecord {
        public final User user;
        public final Long filiereId;
        public final String passwordHash;
        public final boolean activated;

        public UserRecord(User user, Long filiereId, String passwordHash, boolean activated) {
            this.user = user;
            this.filiereId = filiereId;
            this.passwordHash = passwordHash;
            this.activated = activated;
        }
    }

    private final Database db;
    private final SecureRandom random = new SecureRandom();

    public AuthRepository(Database db) {
        this.db = db;
    }

    public UserRecord findByMatricule(String matricule) throws SQLException {
        return db.query(conn -> findUserByColumn(conn, "matricule", matricule));
    }

    /** Informations publiques d'un etudiant, sans mot de passe ni jeton (USER_LOOKUP). */
    public static final class LookupResult {
        public final boolean found;
        public final String matricule;
        public final String nom;
        public final String prenom;
        public final String filiere;
        public final String niveau;
        public final String salle;
        public final boolean activated;

        private LookupResult(boolean found, String matricule, String nom, String prenom,
                             String filiere, String niveau, String salle, boolean activated) {
            this.found = found;
            this.matricule = matricule;
            this.nom = nom;
            this.prenom = prenom;
            this.filiere = filiere;
            this.niveau = niveau;
            this.salle = salle;
            this.activated = activated;
        }

        static LookupResult notFound() {
            return new LookupResult(false, null, null, null, null, null, null, false);
        }
    }

    public LookupResult lookupPublic(String matricule) throws SQLException {
        if (matricule == null || matricule.isBlank()) {
            return LookupResult.notFound();
        }
        return db.query(conn -> {
            String sql = """
                    SELECT u.matricule, u.nom, u.prenom, u.activated,
                           f.code AS filiere_code, s.code AS salle_code, s.niveau AS niveau
                    FROM users u
                    LEFT JOIN filieres f ON f.id = u.filiere_id
                    LEFT JOIN salles s ON s.id = u.salle_id
                    WHERE u.matricule = ?
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, matricule.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return LookupResult.notFound();
                    }
                    return new LookupResult(true,
                            rs.getString("matricule"), rs.getString("nom"), rs.getString("prenom"),
                            rs.getString("filiere_code"), rs.getString("niveau"),
                            rs.getString("salle_code"), rs.getInt("activated") != 0);
                }
            }
        });
    }

    public UserRecord findById(long userId) throws SQLException {
        return db.query(conn -> findUserById(conn, userId));
    }

    public UserRecord findByToken(String token) throws SQLException {
        long now = System.currentTimeMillis();
        return db.inTransaction(conn -> {
            String sql = """
                    SELECT s.user_id, s.expires_at
                    FROM sessions s
                    WHERE s.token = ?
                    """;
            Long userId = null;
            long expiresAt = 0L;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, token);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        userId = rs.getLong("user_id");
                        expiresAt = rs.getLong("expires_at");
                    }
                }
            }
            if (userId == null) {
                return null;
            }
            if (expiresAt < now) {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM sessions WHERE token = ?")) {
                    del.setString(1, token);
                    del.executeUpdate();
                }
                return null;
            }
            long newExpiry = now + ProtocolConstants.TOKEN_EXPIRY_MS;
            try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE sessions SET last_active_at = ?, expires_at = ? WHERE token = ?")) {
                upd.setLong(1, now);
                upd.setLong(2, newExpiry);
                upd.setString(3, token);
                upd.executeUpdate();
            }
            return findUserById(conn, userId);
        });
    }

    public void activateAccount(long userId, String rawPassword) throws SQLException {
        String hash = BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));
        db.query(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET password_hash = ?, activated = 1 WHERE id = ?")) {
                ps.setString(1, hash);
                ps.setLong(2, userId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public boolean verifyPassword(UserRecord record, String rawPassword) {
        if (record == null || !record.activated || record.passwordHash == null || rawPassword == null) {
            return false;
        }
        return BCrypt.checkpw(rawPassword, record.passwordHash);
    }

    public String createSession(long userId, String deviceId) throws SQLException {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        long now = System.currentTimeMillis();
        long expiresAt = now + ProtocolConstants.TOKEN_EXPIRY_MS;

        db.inTransaction(conn -> {
            try (PreparedStatement del = conn.prepareStatement("DELETE FROM sessions WHERE user_id = ?")) {
                del.setLong(1, userId);
                del.executeUpdate();
            }
            try (PreparedStatement ins = conn.prepareStatement(
                    "INSERT INTO sessions(token, user_id, device_id, last_active_at, expires_at) VALUES(?, ?, ?, ?, ?)")) {
                ins.setString(1, token);
                ins.setLong(2, userId);
                ins.setString(3, deviceId);
                ins.setLong(4, now);
                ins.setLong(5, expiresAt);
                ins.executeUpdate();
            }
            return null;
        });
        return token;
    }

    public void deleteSession(String token) throws SQLException {
        if (token == null) {
            return;
        }
        db.query(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sessions WHERE token = ?")) {
                ps.setString(1, token);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public List<User> searchUsers(String query, int limit) throws SQLException {
        String pattern = "%" + (query == null ? "" : query.trim().toLowerCase()) + "%";
        return db.query(conn -> {
            String sql = """
                    SELECT id, matricule, nom, prenom, role, salle_id
                    FROM users
                    WHERE LOWER(matricule) LIKE ?
                       OR LOWER(nom) LIKE ?
                       OR LOWER(prenom) LIKE ?
                    ORDER BY nom, prenom
                    LIMIT ?
                    """;
            List<User> users = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
                ps.setInt(4, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        users.add(mapUser(rs));
                    }
                }
            }
            return users;
        });
    }

    public User createStaffUser(String matricule, String nom, String prenom, Role role, String rawPassword)
            throws SQLException {
        long now = System.currentTimeMillis();
        String hash = rawPassword != null ? BCrypt.hashpw(rawPassword, BCrypt.gensalt(10)) : null;
        int activated = hash != null ? 1 : 0;

        return db.inTransaction(conn -> {
            String sql = """
                    INSERT INTO users(matricule, nom, prenom, role, salle_id, filiere_id, password_hash, activated, created_at)
                    VALUES(?, ?, ?, ?, NULL, NULL, ?, ?, ?)
                    """;
            long id;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, matricule);
                ps.setString(2, nom);
                ps.setString(3, prenom);
                ps.setString(4, role.name());
                if (hash != null) {
                    ps.setString(5, hash);
                } else {
                    ps.setNull(5, Types.VARCHAR);
                }
                ps.setInt(6, activated);
                ps.setLong(7, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    id = keys.getLong(1);
                }
            }
            try (PreparedStatement seq = conn.prepareStatement(
                    "INSERT OR IGNORE INTO user_seq_counters(user_id, last_seq) VALUES(?, 0)")) {
                seq.setLong(1, id);
                seq.executeUpdate();
            }
            return new User(id, matricule, nom, prenom, role, null);
        });
    }

    public void updateRole(long userId, Role role) throws SQLException {
        db.query(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET role = ? WHERE id = ?")) {
                ps.setString(1, role.name());
                ps.setLong(2, userId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public List<Long> findAllUserIdsByScope(String scope, Long targetId) throws SQLException {
        return db.query(conn -> {
            String sql;
            if ("SALLE".equals(scope)) {
                sql = "SELECT id FROM users WHERE salle_id = ?";
            } else if ("FILIERE".equals(scope)) {
                sql = "SELECT id FROM users WHERE filiere_id = ?";
            } else {
                sql = "SELECT id FROM users";
            }
            List<Long> ids = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if ("SALLE".equals(scope) || "FILIERE".equals(scope)) {
                    ps.setLong(1, targetId != null ? targetId : -1L);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ids.add(rs.getLong("id"));
                    }
                }
            }
            return ids;
        });
    }

    /** Identifiant d'un compte existant pour rattacher les images importées par le collecteur. */
    public Long findFirstUserId() throws SQLException {
        return db.query(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id FROM users ORDER BY id LIMIT 1");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        });
    }

    static UserRecord findUserById(Connection conn, long userId) throws SQLException {
        String sql = """
                SELECT id, matricule, nom, prenom, role, salle_id, filiere_id, password_hash, activated
                FROM users WHERE id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRecord(rs) : null;
            }
        }
    }

    private static UserRecord findUserByColumn(Connection conn, String column, String value) throws SQLException {
        String sql = "SELECT id, matricule, nom, prenom, role, salle_id, filiere_id, password_hash, activated "
                + "FROM users WHERE " + column + " = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRecord(rs) : null;
            }
        }
    }

    private static UserRecord mapRecord(ResultSet rs) throws SQLException {
        User user = mapUser(rs);
        long filiereRaw = rs.getLong("filiere_id");
        Long filiereId = rs.wasNull() ? null : filiereRaw;
        return new UserRecord(
                user,
                filiereId,
                rs.getString("password_hash"),
                rs.getInt("activated") != 0);
    }

    static User mapUser(ResultSet rs) throws SQLException {
        long salleRaw = rs.getLong("salle_id");
        Long salleId = rs.wasNull() ? null : salleRaw;
        return new User(
                rs.getLong("id"),
                rs.getString("matricule"),
                rs.getString("nom"),
                rs.getString("prenom"),
                Role.valueOf(rs.getString("role")),
                salleId);
    }
}
