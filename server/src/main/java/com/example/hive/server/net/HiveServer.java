package com.example.hive.server.net;

import com.example.hive.server.config.ServerConfig;
import com.example.hive.server.db.AuditRepository;
import com.example.hive.server.db.AuthRepository;
import com.example.hive.server.db.Database;
import com.example.hive.server.db.EventRepository;
import com.example.hive.server.db.FeedRepository;
import com.example.hive.server.db.GroupRepository;
import com.example.hive.server.db.MessageRepository;
import com.example.hive.server.db.FileRepository;
import com.example.hive.server.feed.SchoolSiteCollector;
import com.example.hive.server.file.FileTransferManager;
import com.example.hive.server.handler.RequestDispatcher;
import com.example.hive.server.util.ServerLogger;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Serveur TCP principal Hive : accepte les connexions clients, gère la base SQLite,
 * les transferts de fichiers, la decouverte UDP et la collecte du site de l'ecole.
 */
public class HiveServer implements AutoCloseable {

    private final ServerConfig config;
    private final Database database;
    private final AuthRepository authRepo;
    private final GroupRepository groupRepo;
    private final MessageRepository messageRepo;
    private final FeedRepository feedRepo;
    private final EventRepository eventRepo;
    private final FileRepository fileRepo;
    private final AuditRepository auditRepo;
    private final FileTransferManager fileTransferManager;
    private final SessionManager sessionManager;
    private final RequestDispatcher dispatcher;
    private final ExecutorService clientExecutor;
    private final ExecutorService downloadExecutor;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean running = new AtomicBoolean(false);

    private ServerSocket serverSocket;
    private Thread acceptThread;
    private UdpDiscoveryResponder udpResponder;
    private SchoolSiteCollector siteCollector;

    public HiveServer(ServerConfig config) throws SQLException, IOException {
        this.config = config;
        this.database = new Database(config.getDbPath());
        this.authRepo = new AuthRepository(database);
        this.groupRepo = new GroupRepository(database);
        this.messageRepo = new MessageRepository(database);
        this.feedRepo = new FeedRepository(database);
        this.eventRepo = new EventRepository(database);
        this.fileRepo = new FileRepository(database);
        this.auditRepo = new AuditRepository(database);
        this.fileTransferManager = new FileTransferManager(config, fileRepo);
        this.sessionManager = new SessionManager(eventRepo);
        LoginRateLimiter rateLimiter = new LoginRateLimiter(
                config.getMaxLoginAttempts(), config.getLoginLockoutMs());
        this.dispatcher = new RequestDispatcher(
                config,
                authRepo,
                groupRepo,
                messageRepo,
                feedRepo,
                eventRepo,
                auditRepo,
                fileTransferManager,
                sessionManager,
                rateLimiter);
        this.clientExecutor = Executors.newCachedThreadPool();
        this.downloadExecutor = Executors.newFixedThreadPool(4);
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        serverSocket = new ServerSocket(config.getTcpPort());
        ServerLogger.info("SERVER", "Serveur Hive demarre sur le port TCP " + getPort());

        acceptThread = new Thread(this::acceptLoop, "hive-accept");
        acceptThread.start();

        if (config.getDiscoveryPort() > 0) {
            udpResponder = new UdpDiscoveryResponder(
                    config.getDiscoveryPort(), getPort(), config.getServerVersion());
            Thread udpThread = new Thread(udpResponder, "hive-udp-discovery");
            udpThread.setDaemon(true);
            udpThread.start();
        }

        if (config.getSchoolSiteUrl() != null && !config.getSchoolSiteUrl().isBlank()) {
            siteCollector = new SchoolSiteCollector(
                    config.getSchoolSiteUrl(), feedRepo, authRepo, sessionManager,
                    fileRepo, config.getStorageDir());
            long intervalMin = Math.max(1, config.getCollectorIntervalMinutes());
            scheduler.scheduleAtFixedRate(
                    siteCollector::collectOnceSafe, 0, intervalMin, TimeUnit.MINUTES);
        }
    }

    private void acceptLoop() {
        while (running.get()) {
            try {
                Socket client = serverSocket.accept();
                ClientConnection connection = new ClientConnection(
                        client, dispatcher, sessionManager, fileTransferManager, downloadExecutor);
                clientExecutor.execute(connection);
            } catch (IOException e) {
                if (running.get()) {
                    ServerLogger.warn("SERVER", "Erreur accept TCP : " + e.getMessage());
                }
            }
        }
    }

    public int getPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : config.getTcpPort();
    }

    public Database getDatabase() {
        return database;
    }

    public AuthRepository getAuthRepo() {
        return authRepo;
    }

    public GroupRepository getGroupRepo() {
        return groupRepo;
    }

    @Override
    public void close() {
        running.set(false);
        if (udpResponder != null) {
            udpResponder.close();
        }
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        scheduler.shutdownNow();
        downloadExecutor.shutdownNow();
        clientExecutor.shutdownNow();
        try {
            database.close();
        } catch (SQLException ignored) {
        }
        ServerLogger.info("SERVER", "Serveur Hive arrête.");
    }
}
