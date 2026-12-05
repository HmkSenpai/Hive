package com.example.hive.server.db;

import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.GroupKind;
import com.example.hive.protocol.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Accès aux données des groupes, conversations directes et membres.
 */
public class GroupRepository {

    public static final class DirectOpenResult {
        public final Group group;
        public final boolean created;

        public DirectOpenResult(Group group, boolean created) {
            this.group = group;
            this.created = created;
        }
    }

    private final Database db;

    public GroupRepository(Database db) {
        this.db = db;
    }

    public List<Group> listGroupsForUser(long userId) throws SQLException {
        return db.query(conn -> {
            String sql = """
                    SELECT g.id, g.name, g.kind, g.created_by, g.created_at,
                           (SELECT COUNT(*) FROM group_members gm2 WHERE gm2.group_id = g.id) AS member_count
                    FROM groups g
                    INNER JOIN group_members gm ON gm.group_id = g.id
                    WHERE gm.user_id = ?
                    ORDER BY g.created_at DESC, g.id DESC
                    """;
            List<Group> groups = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        groups.add(mapGroup(rs));
                    }
                }
            }
            return groups;
        });
    }

    public Group findById(long groupId) throws SQLException {
        return db.query(conn -> findGroupById(conn, groupId));
    }

    public boolean isMember(long groupId, long userId) throws SQLException {
        return db.query(conn -> isMemberInTx(conn, groupId, userId));
    }

    public List<Long> listMemberIds(long groupId) throws SQLException {
        return db.query(conn -> {
            List<Long> ids = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT user_id FROM group_members WHERE group_id = ? ORDER BY user_id")) {
                ps.setLong(1, groupId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ids.add(rs.getLong("user_id"));
                    }
                }
            }
            return ids;
        });
    }

    public List<User> listMembers(long groupId) throws SQLException {
        return db.query(conn -> {
            String sql = """
                    SELECT u.id, u.matricule, u.nom, u.prenom, u.role, u.salle_id
                    FROM users u
                    INNER JOIN group_members gm ON gm.user_id = u.id
                    WHERE gm.group_id = ?
                    ORDER BY u.nom, u.prenom
                    """;
            List<User> members = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, groupId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        members.add(AuthRepository.mapUser(rs));
                    }
                }
            }
            return members;
        });
    }

    public Group createUserGroup(String name, long creatorId, List<Long> memberIds) throws SQLException {
        long now = System.currentTimeMillis();
        Set<Long> uniqueMembers = new LinkedHashSet<>();
        uniqueMembers.add(creatorId);
        if (memberIds != null) {
            uniqueMembers.addAll(memberIds);
        }

        return db.inTransaction(conn -> {
            String sql = "INSERT INTO groups(name, kind, created_by, created_at) VALUES(?, ?, ?, ?)";
            long groupId;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                ps.setString(2, GroupKind.USER.name());
                ps.setLong(3, creatorId);
                ps.setLong(4, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    groupId = keys.getLong(1);
                }
            }
            try (PreparedStatement add = conn.prepareStatement(
                    "INSERT OR IGNORE INTO group_members(group_id, user_id, joined_at) VALUES(?, ?, ?)")) {
                for (Long memberId : uniqueMembers) {
                    if (AuthRepository.findUserById(conn, memberId) == null) {
                        throw new IllegalArgumentException("UNKNOWN_USER:" + memberId);
                    }
                    add.setLong(1, groupId);
                    add.setLong(2, memberId);
                    add.setLong(3, now);
                    add.addBatch();
                }
                add.executeBatch();
            }
            return findGroupById(conn, groupId);
        });
    }

    public Group addMember(long groupId, long userId) throws SQLException {
        long now = System.currentTimeMillis();
        return db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT OR IGNORE INTO group_members(group_id, user_id, joined_at) VALUES(?, ?, ?)")) {
                ps.setLong(1, groupId);
                ps.setLong(2, userId);
                ps.setLong(3, now);
                ps.executeUpdate();
            }
            return findGroupById(conn, groupId);
        });
    }

    public Group removeMember(long groupId, long userId) throws SQLException {
        return db.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM group_members WHERE group_id = ? AND user_id = ?")) {
                ps.setLong(1, groupId);
                ps.setLong(2, userId);
                ps.executeUpdate();
            }
            return findGroupById(conn, groupId);
        });
    }

    public DirectOpenResult openDirect(long userAId, long userBId) throws SQLException {
        long low = Math.min(userAId, userBId);
        long high = Math.max(userAId, userBId);
        String directKey = low + ":" + high;
        long now = System.currentTimeMillis();

        return db.inTransaction(conn -> {
            try (PreparedStatement find = conn.prepareStatement(
                    "SELECT id FROM groups WHERE direct_key = ?")) {
                find.setString(1, directKey);
                try (ResultSet rs = find.executeQuery()) {
                    if (rs.next()) {
                        return new DirectOpenResult(findGroupById(conn, rs.getLong("id")), false);
                    }
                }
            }

            AuthRepository.UserRecord other = AuthRepository.findUserById(conn, userBId);
            if (other == null) {
                return null;
            }
            String name = other.user.getPrenom() + " " + other.user.getNom();
            long groupId;
            try (PreparedStatement ins = conn.prepareStatement(
                    "INSERT INTO groups(name, kind, direct_key, created_by, created_at) VALUES(?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ins.setString(1, name);
                ins.setString(2, GroupKind.DIRECT.name());
                ins.setString(3, directKey);
                ins.setLong(4, userAId);
                ins.setLong(5, now);
                ins.executeUpdate();
                try (ResultSet keys = ins.getGeneratedKeys()) {
                    keys.next();
                    groupId = keys.getLong(1);
                }
            }
            try (PreparedStatement add = conn.prepareStatement(
                    "INSERT OR IGNORE INTO group_members(group_id, user_id, joined_at) VALUES(?, ?, ?)")) {
                add.setLong(1, groupId);
                add.setLong(2, userAId);
                add.setLong(3, now);
                add.addBatch();
                if (userBId != userAId) {
                    add.setLong(1, groupId);
                    add.setLong(2, userBId);
                    add.setLong(3, now);
                    add.addBatch();
                }
                add.executeBatch();
            }
            return new DirectOpenResult(findGroupById(conn, groupId), true);
        });
    }

    static Group findGroupById(Connection conn, long groupId) throws SQLException {
        String sql = """
                SELECT g.id, g.name, g.kind, g.created_by, g.created_at,
                       (SELECT COUNT(*) FROM group_members gm WHERE gm.group_id = g.id) AS member_count
                FROM groups g
                WHERE g.id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, groupId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapGroup(rs) : null;
            }
        }
    }

    static boolean isMemberInTx(Connection conn, long groupId, long userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM group_members WHERE group_id = ? AND user_id = ?")) {
            ps.setLong(1, groupId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static Group mapGroup(ResultSet rs) throws SQLException {
        long createdByRaw = rs.getLong("created_by");
        Long createdBy = rs.wasNull() ? null : createdByRaw;
        return new Group(
                rs.getLong("id"),
                rs.getString("name"),
                GroupKind.valueOf(rs.getString("kind")),
                createdBy,
                rs.getInt("member_count"),
                rs.getLong("created_at"));
    }
}
