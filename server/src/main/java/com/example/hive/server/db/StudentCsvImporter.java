package com.example.hive.server.db;

import com.example.hive.protocol.model.GroupKind;
import com.example.hive.protocol.model.Role;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Importateur CSV des étudiants (format : {@code matricule,nom,prenom,filiere,niveau,salle}).
 * Crée automatiquement les filières, les salles, les groupes {@code ROOM} et inscrit chaque étudiant.
 */
public class StudentCsvImporter {

    public static final class ImportReport {
        public final int imported;
        public final int updated;
        public final int roomsCreated;

        public ImportReport(int imported, int updated, int roomsCreated) {
            this.imported = imported;
            this.updated = updated;
            this.roomsCreated = roomsCreated;
        }
    }

    private final Database db;

    public StudentCsvImporter(Database db) {
        this.db = db;
    }

    public ImportReport importFile(Path csvPath) throws IOException, SQLException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        return importLines(lines);
    }

    public ImportReport importLines(List<String> lines) throws SQLException {
        long now = System.currentTimeMillis();
        return db.inTransaction(conn -> {
            int imported = 0;
            int updated = 0;
            int roomsCreated = 0;
            boolean firstNonEmpty = true;

            for (int lineIdx = 0; lineIdx < lines.size(); lineIdx++) {
                String raw = lines.get(lineIdx);
                if (raw == null) {
                    continue;
                }
                if (lineIdx == 0 && !raw.isEmpty() && raw.charAt(0) == '\uFEFF') {
                    raw = raw.substring(1);
                }
                String trimmed = raw.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] cols = parseCsvLine(trimmed);
                if (firstNonEmpty) {
                    firstNonEmpty = false;
                    if (cols.length >= 1 && "matricule".equalsIgnoreCase(cols[0].trim())) {
                        continue;
                    }
                }
                if (cols.length < 6) {
                    throw new IllegalArgumentException(
                            "Ligne CSV invalide (" + (lineIdx + 1) + ") : 6 colonnes attendues.");
                }
                String matricule = cols[0].trim();
                String nom = cols[1].trim();
                String prenom = cols[2].trim();
                String filiere = cols[3].trim();
                String niveau = cols[4].trim();
                String salle = cols[5].trim();
                if (matricule.isEmpty() || nom.isEmpty() || prenom.isEmpty()
                        || filiere.isEmpty() || niveau.isEmpty() || salle.isEmpty()) {
                    throw new IllegalArgumentException(
                            "Champ vide dans le CSV à la ligne " + (lineIdx + 1));
                }

                long filiereId = ensureFiliere(conn, filiere);
                long salleId = ensureSalle(conn, salle, filiereId, niveau);
                RoomResult roomResult = ensureRoomGroup(conn, salle, salleId, now);
                if (roomResult.created) {
                    roomsCreated++;
                }

                UpsertResult userResult = upsertStudent(conn, matricule, nom, prenom, salleId, filiereId, now);
                if (userResult.created) {
                    imported++;
                } else {
                    updated++;
                }
                ensureGroupMember(conn, roomResult.groupId, userResult.userId, now);
            }
            return new ImportReport(imported, updated, roomsCreated);
        });
    }

    private static String[] parseCsvLine(String line) {
        char delimiter = (line.indexOf(';') >= 0 && line.indexOf(',') < 0) ? ';' : ',';
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == delimiter && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields.toArray(new String[0]);
    }

    private static long ensureFiliere(Connection conn, String code) throws SQLException {
        try (PreparedStatement ins = conn.prepareStatement("INSERT OR IGNORE INTO filieres(code) VALUES(?)")) {
            ins.setString(1, code);
            ins.executeUpdate();
        }
        try (PreparedStatement sel = conn.prepareStatement("SELECT id FROM filieres WHERE code = ?")) {
            sel.setString(1, code);
            try (ResultSet rs = sel.executeQuery()) {
                rs.next();
                return rs.getLong("id");
            }
        }
    }

    private static long ensureSalle(Connection conn, String code, long filiereId, String niveau) throws SQLException {
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT OR IGNORE INTO salles(code, filiere_id, niveau) VALUES(?, ?, ?)")) {
            ins.setString(1, code);
            ins.setLong(2, filiereId);
            ins.setString(3, niveau);
            ins.executeUpdate();
        }
        try (PreparedStatement sel = conn.prepareStatement("SELECT id FROM salles WHERE code = ?")) {
            sel.setString(1, code);
            try (ResultSet rs = sel.executeQuery()) {
                rs.next();
                return rs.getLong("id");
            }
        }
    }

    private static final class RoomResult {
        final long groupId;
        final boolean created;

        RoomResult(long groupId, boolean created) {
            this.groupId = groupId;
            this.created = created;
        }
    }

    private static RoomResult ensureRoomGroup(Connection conn, String salleName, long salleId, long now)
            throws SQLException {
        try (PreparedStatement sel = conn.prepareStatement("SELECT id FROM groups WHERE salle_id = ?")) {
            sel.setLong(1, salleId);
            try (ResultSet rs = sel.executeQuery()) {
                if (rs.next()) {
                    return new RoomResult(rs.getLong("id"), false);
                }
            }
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO groups(name, kind, salle_id, created_by, created_at) VALUES(?, ?, ?, NULL, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ins.setString(1, salleName);
            ins.setString(2, GroupKind.ROOM.name());
            ins.setLong(3, salleId);
            ins.setLong(4, now);
            ins.executeUpdate();
            try (ResultSet keys = ins.getGeneratedKeys()) {
                keys.next();
                return new RoomResult(keys.getLong(1), true);
            }
        }
    }

    private static final class UpsertResult {
        final long userId;
        final boolean created;

        UpsertResult(long userId, boolean created) {
            this.userId = userId;
            this.created = created;
        }
    }

    private static UpsertResult upsertStudent(
            Connection conn,
            String matricule,
            String nom,
            String prenom,
            long salleId,
            long filiereId,
            long now) throws SQLException {
        Long existingId = null;
        try (PreparedStatement sel = conn.prepareStatement("SELECT id FROM users WHERE matricule = ?")) {
            sel.setString(1, matricule);
            try (ResultSet rs = sel.executeQuery()) {
                if (rs.next()) {
                    existingId = rs.getLong("id");
                }
            }
        }
        if (existingId != null) {
            try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE users SET nom = ?, prenom = ?, salle_id = ?, filiere_id = ? WHERE id = ?")) {
                upd.setString(1, nom);
                upd.setString(2, prenom);
                upd.setLong(3, salleId);
                upd.setLong(4, filiereId);
                upd.setLong(5, existingId);
                upd.executeUpdate();
            }
            return new UpsertResult(existingId, false);
        }

        long userId;
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO users(matricule, nom, prenom, role, salle_id, filiere_id, activated, created_at) "
                        + "VALUES(?, ?, ?, ?, ?, ?, 0, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ins.setString(1, matricule);
            ins.setString(2, nom);
            ins.setString(3, prenom);
            ins.setString(4, Role.STUDENT.name());
            ins.setLong(5, salleId);
            ins.setLong(6, filiereId);
            ins.setLong(7, now);
            ins.executeUpdate();
            try (ResultSet keys = ins.getGeneratedKeys()) {
                keys.next();
                userId = keys.getLong(1);
            }
        }
        try (PreparedStatement seq = conn.prepareStatement(
                "INSERT OR IGNORE INTO user_seq_counters(user_id, last_seq) VALUES(?, 0)")) {
            seq.setLong(1, userId);
            seq.executeUpdate();
        }
        return new UpsertResult(userId, true);
    }

    private static void ensureGroupMember(Connection conn, long groupId, long userId, long now) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO group_members(group_id, user_id, joined_at) VALUES(?, ?, ?)")) {
            ps.setLong(1, groupId);
            ps.setLong(2, userId);
            ps.setLong(3, now);
            ps.executeUpdate();
        }
    }
}
