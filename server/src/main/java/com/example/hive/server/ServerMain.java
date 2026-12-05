package com.example.hive.server;

import com.example.hive.server.config.ServerConfig;
import com.example.hive.server.net.HiveServer;
import com.example.hive.server.util.ServerLogger;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;

/**
 * Point d'entrée principal du serveur Hive.
 */
public class ServerMain {

    public static void main(String[] args) throws Exception {
        Path configPath = args.length > 0 ? Paths.get(args[0]) : ServerConfig.defaultConfigPath();
        ServerConfig config = ServerConfig.load(configPath);

        HiveServer server = new HiveServer(config);
        CountDownLatch shutdownLatch = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.close();
            shutdownLatch.countDown();
        }, "hive-shutdown"));

        server.start();
        ServerLogger.info("MAIN", "Hive prêt. Appuyez sur Ctrl+C pour arrêter.");
        shutdownLatch.await();
    }
}
