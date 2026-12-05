package com.example.hive.protocol.payload;

/**
 * Payloads liés aux transferts de fichiers et messages vocaux.
 */
public final class FilePayloads {

    private FilePayloads() {
    }

    public static class UploadInitRequest {
        public String name;
        public String mime;
        public long size;
        public Long durationMs;

        public UploadInitRequest() {
        }

        public UploadInitRequest(String name, String mime, long size, Long durationMs) {
            this.name = name;
            this.mime = mime;
            this.size = size;
            this.durationMs = durationMs;
        }
    }

    public static class UploadInitResponse {
        public int transferId;
        public int chunkSize;

        public UploadInitResponse() {
        }

        public UploadInitResponse(int transferId, int chunkSize) {
            this.transferId = transferId;
            this.chunkSize = chunkSize;
        }
    }

    public static class UploadEndRequest {
        public int transferId;
        public int chunkCount;

        public UploadEndRequest() {
        }

        public UploadEndRequest(int transferId, int chunkCount) {
            this.transferId = transferId;
            this.chunkCount = chunkCount;
        }
    }

    public static class UploadEndResponse {
        public long fileId;

        public UploadEndResponse() {
        }

        public UploadEndResponse(long fileId) {
            this.fileId = fileId;
        }
    }

    public static class UploadStatusRequest {
        public int transferId;

        public UploadStatusRequest() {
        }

        public UploadStatusRequest(int transferId) {
            this.transferId = transferId;
        }
    }

    public static class UploadStatusResponse {
        public int nextIndex;

        public UploadStatusResponse() {
        }

        public UploadStatusResponse(int nextIndex) {
            this.nextIndex = nextIndex;
        }
    }

    public static class DownloadInitRequest {
        public long fileId;
        public int fromIndex;

        public DownloadInitRequest() {
        }

        public DownloadInitRequest(long fileId, int fromIndex) {
            this.fileId = fileId;
            this.fromIndex = fromIndex;
        }
    }

    public static class DownloadInitResponse {
        public int transferId;
        public long size;
        public int chunkCount;

        public DownloadInitResponse() {
        }

        public DownloadInitResponse(int transferId, long size, int chunkCount) {
            this.transferId = transferId;
            this.size = size;
            this.chunkCount = chunkCount;
        }
    }
}
