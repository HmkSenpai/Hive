package com.hive.protocol;

import java.util.Objects;

/** Pièce jointe d'un message ou d'une publication (protocol.md §4). */
public final class Attachment {
    private final long fileId;
    private final String name;
    private final String mime;
    private final long size;
    private final Long durationMs;

    public Attachment(long fileId, String name, String mime, long size, Long durationMs) {
        this.fileId = fileId;
        this.name = Objects.requireNonNull(name, "name");
        this.mime = Objects.requireNonNull(mime, "mime");
        this.size = size;
        this.durationMs = durationMs;
    }

    public long getFileId() { return fileId; }
    public String getName() { return name; }
    public String getMime() { return mime; }
    public long getSize() { return size; }
    public Long getDurationMs() { return durationMs; }
}
