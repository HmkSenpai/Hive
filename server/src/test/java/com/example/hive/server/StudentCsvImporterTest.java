package com.example.hive.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.GroupKind;
import com.example.hive.server.db.AuthRepository;
import com.example.hive.server.db.Database;
import com.example.hive.server.db.GroupRepository;
import com.example.hive.server.db.StudentCsvImporter;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StudentCsvImporterTest {

    @TempDir
    Path tempDir;

    @Test
    void importsStudentsAndCreatesRoomGroupsAutomatically() throws Exception {
        try (Database db = new Database(tempDir.resolve("test.db"))) {
            StudentCsvImporter importer = new StudentCsvImporter(db);
            List<String> csv = List.of(
                    "matricule,nom,prenom,filiere,niveau,salle",
                    "21A001,NGONO,Marie,ITT,L2,ITT2-IR",
                    "21A002,KAMGA,Paul,ITT,L2,ITT2-IR",
                    "21B010,TALLA,Awa,GI,L1,GI1-A");

            StudentCsvImporter.ImportReport first = importer.importLines(csv);
            assertEquals(3, first.imported);
            assertEquals(0, first.updated);
            assertEquals(2, first.roomsCreated);

            AuthRepository authRepo = new AuthRepository(db);
            GroupRepository groupRepo = new GroupRepository(db);

            AuthRepository.UserRecord marie = authRepo.findByMatricule("21A001");
            assertNotNull(marie);
            assertNotNull(marie.user.getSalleId());

            List<Group> marieGroups = groupRepo.listGroupsForUser(marie.user.getId());
            assertEquals(1, marieGroups.size());
            Group room = marieGroups.get(0);
            assertEquals("ITT2-IR", room.getName());
            assertEquals(GroupKind.ROOM, room.getKind());
            assertEquals(2, room.getMemberCount());

            StudentCsvImporter.ImportReport second = importer.importLines(csv);
            assertEquals(0, second.imported);
            assertEquals(3, second.updated);
            assertEquals(0, second.roomsCreated);
            assertTrue(groupRepo.isMember(room.getId(), marie.user.getId()));
        }
    }
}
