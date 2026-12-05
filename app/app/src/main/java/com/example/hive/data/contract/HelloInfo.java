package com.example.hive.data.contract;

/** Réponse de HELLO (protocol.md §5.1). */
public final class HelloInfo {
    private final String serverVersion;
    private final int chunkSize;
    private final long maxFileSize;
    private final long serverTime;

    public HelloInfo(String serverVersion, int chunkSize, long maxFileSize, long serverTime) {
        this.serverVersion = serverVersion;
        this.chunkSize = chunkSize;
        this.maxFileSize = maxFileSize;
        this.serverTime = serverTime;
    }

    public String getServerVersion() { return serverVersion; }
    public int getChunkSize() { return chunkSize; }
    public long getMaxFileSize() { return maxFileSize; }
    public long getServerTime() { return serverTime; }
}
