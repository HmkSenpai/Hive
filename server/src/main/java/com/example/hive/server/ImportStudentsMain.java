package com.example.hive.server;

import com.example.hive.server.config.ServerConfig;
import com.example.hive.server.db.Database;
import com.example.hive.server.db.StudentCsvImporter;
import com.example.hive.server.util.ServerLogger;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Point d'entrée en ligne de commande pour importer la liste officielle des étudiants.
 */
public class ImportStudentsMain {

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.err.println("Usage : importStudents <chemin-vers-etudiants.csv> [config.properties]");
            System.exit(1);
        }
        Path csvPath = Paths.get(args[0]);
        Path configPath = args.length > 1 ? Paths.get(args[1]) : ServerConfig.defaultConfigPath();
        ServerConfig config = ServerConfig.load(configPath);

        try (Database db = new Database(config.getDbPath())) {
            StudentCsvImporter importer = new StudentCsvImporter(db);
            StudentCsvImporter.ImportReport report = importer.importFile(csvPath);
            ServerLogger.info(
                    "CSV",
                    "Import terminé : " + report.imported + " créés, "
                            + report.updated + " mis à jour, "
                            + report.roomsCreated + " salles créées.");
        }
    }
}
