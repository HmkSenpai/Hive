package com.example.hive.protocol.model;

/**
 * Pièce jointe (fichier ou message vocal) associée à un message ou une annonce.
 */
public class Attachment {

    private long fileId;
    private String name;
    private String mime;
    private long size;
    private Long durationMs;

    public Attachment() {
    }

    public Attachment(long fileId, String name, String mime, long size, Long durationMs) {
        this.fileId = fileId;
        this.name = name;
        this.mime = mime;
        this.size = size;
        this.durationMs = durationMs;
    }

    public long getFileId() {
        return fileId;
    }

    public void setFileId(long fileId) {
        this.fileId = fileId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMime() {
        return mime;
    }

    public void setMime(String mime) {
        this.mime = mime;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }
}
