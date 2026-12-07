package com.example.hive.server.config;

import com.example.hive.protocol.ProtocolConstants;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

/**
 * Configuration du serveur Hive chargée depuis un fichier {@code .properties} ou par défaut.
 */
public class ServerConfig {

    private String serverVersion = "0.1.0";
    private int tcpPort = ProtocolConstants.DEFAULT_PORT;
    private int discoveryPort = ProtocolConstants.DEFAULT_DISCOVERY_PORT;
    private Path dbPath = Paths.get("data/hive.db");
    private Path storageDir = Paths.get("storage");
    private int chunkSize = ProtocolConstants.DEFAULT_CHUNK_SIZE;
    private long maxFileSize = ProtocolConstants.DEFAULT_MAX_FILE_SIZE;
    private String schoolSiteUrl = "";
    private int collectorIntervalMinutes = 30;
    private int maxLoginAttempts = 5;
    private long loginLockoutMs = 300_000L;
    private int syncMaxEvents = 500;
    private Set<String> blockedExtensions = defaultBlockedExtensions();

    public static ServerConfig defaults() {
        return new ServerConfig();
    }

    /**
     * Chemin de configuration par défaut : {@code server/config.properties} depuis la racine du
     * dépôt, sinon {@code config.properties} quand on lance depuis le dossier du module serveur.
     */
    public static Path defaultConfigPath() {
        Path fromRoot = Paths.get("server", "config.properties");
        return Files.exists(fromRoot) ? fromRoot : Paths.get("config.properties");
    }

    public static ServerConfig load(Path propertiesFile) throws IOException {
        ServerConfig config = new ServerConfig();
        if (propertiesFile == null || !Files.exists(propertiesFile)) {
            return config;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(propertiesFile)) {
            props.load(in);
        }
        config.serverVersion = props.getProperty("server.version", config.serverVersion).trim();
        config.tcpPort = parseInt(props, "server.tcp.port", config.tcpPort);
        config.discoveryPort = parseInt(props, "server.discovery.port", config.discoveryPort);
        config.dbPath = Paths.get(props.getProperty("server.db.path", config.dbPath.toString()).trim());
        config.storageDir = Paths.get(props.getProperty("server.storage.dir", config.storageDir.toString()).trim());
        config.chunkSize = parseInt(props, "server.file.chunkSize", config.chunkSize);
        config.maxFileSize = parseLong(props, "server.file.maxSize", config.maxFileSize);
        config.schoolSiteUrl = props.getProperty("server.collector.url", "").trim();
        config.collectorIntervalMinutes = parseInt(
                props, "server.collector.intervalMinutes", config.collectorIntervalMinutes);
        config.maxLoginAttempts = parseInt(props, "server.auth.maxAttempts", config.maxLoginAttempts);
        config.loginLockoutMs = parseLong(props, "server.auth.lockoutMs", config.loginLockoutMs);
        config.syncMaxEvents = parseInt(props, "server.sync.maxEvents", config.syncMaxEvents);
        return config;
    }

    private static int parseInt(Properties props, String key, int fallback) {
        String raw = props.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return Integer.parseInt(raw.trim());
    }

    private static long parseLong(Properties props, String key, long fallback) {
        String raw = props.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return Long.parseLong(raw.trim());
    }

    private static Set<String> defaultBlockedExtensions() {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                ".exe", ".apk", ".bat", ".cmd", ".sh", ".msi", ".dll", ".ps1", ".vbs", ".jar", ".com", ".scr")));
    }

    public String getServerVersion() {
        return serverVersion;
    }

    public void setServerVersion(String serverVersion) {
        this.serverVersion = serverVersion;
    }

    public int getTcpPort() {
        return tcpPort;
    }

    public void setTcpPort(int tcpPort) {
        this.tcpPort = tcpPort;
    }

    public int getDiscoveryPort() {
        return discoveryPort;
    }

    public void setDiscoveryPort(int discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    public Path getDbPath() {
        return dbPath;
    }

    public void setDbPath(Path dbPath) {
        this.dbPath = dbPath;
    }

    public Path getStorageDir() {
        return storageDir;
    }

    public void setStorageDir(Path storageDir) {
        this.storageDir = storageDir;
    }

    public int getChunkSize() {
        return chunkSize;
    }

    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    public long getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(long maxFileSize) {
        this.maxFileSize = maxFileSize;
    }

    public String getSchoolSiteUrl() {
        return schoolSiteUrl;
    }

    public void setSchoolSiteUrl(String schoolSiteUrl) {
        this.schoolSiteUrl = schoolSiteUrl;
    }

    public int getCollectorIntervalMinutes() {
        return collectorIntervalMinutes;
    }

    public void setCollectorIntervalMinutes(int collectorIntervalMinutes) {
        this.collectorIntervalMinutes = collectorIntervalMinutes;
    }

    public int getMaxLoginAttempts() {
        return maxLoginAttempts;
    }

    public void setMaxLoginAttempts(int maxLoginAttempts) {
        this.maxLoginAttempts = maxLoginAttempts;
    }

    public long getLoginLockoutMs() {
        return loginLockoutMs;
    }

    public void setLoginLockoutMs(long loginLockoutMs) {
        this.loginLockoutMs = loginLockoutMs;
    }

    public int getSyncMaxEvents() {
        return syncMaxEvents;
    }

    public void setSyncMaxEvents(int syncMaxEvents) {
        this.syncMaxEvents = syncMaxEvents;
    }

    public Set<String> getBlockedExtensions() {
        return blockedExtensions;
    }
}
