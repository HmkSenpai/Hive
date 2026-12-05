package com.example.hive.server.file;

import com.example.hive.protocol.ErrorCode;
import com.example.hive.server.config.ServerConfig;
import com.example.hive.server.db.FileRepository;
import com.example.hive.server.handler.ServerException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Gestionnaire des transferts de fichiers et messages vocaux (envoi par morceaux, reprise et téléchargement).
 */
public class FileTransferManager {

    private static final class UploadSession {
        final int transferId;
        final long uploaderId;
        final String originalName;
        final String mime;
        final long expectedSize;
        final Long durationMs;
        final Path tempPath;
        int nextIndex = 0;
        long bytesWritten = 0L;

        UploadSession(
                int transferId,
                long uploaderId,
                String originalName,
                String mime,
                long expectedSize,
                Long durationMs,
                Path tempPath) {
            this.transferId = transferId;
            this.uploaderId = uploaderId;
            this.originalName = originalName;
            this.mime = mime;
            this.expectedSize = expectedSize;
            this.durationMs = durationMs;
            this.tempPath = tempPath;
        }
    }

    public static final class DownloadPlan {
        public final int transferId;
        public final Path filePath;
        public final long size;
        public final int chunkCount;
        public final int fromIndex;
        public final int chunkSize;

        public DownloadPlan(int transferId, Path filePath, long size, int chunkCount, int fromIndex, int chunkSize) {
            this.transferId = transferId;
            this.filePath = filePath;
            this.size = size;
            this.chunkCount = chunkCount;
            this.fromIndex = fromIndex;
            this.chunkSize = chunkSize;
        }
    }

    private final ServerConfig config;
    private final FileRepository fileRepository;
    private final Path storageDir;
    private final Path tempDir;
    private final AtomicInteger transferIdSeq = new AtomicInteger(1);
    private final Map<Integer, UploadSession> activeUploads = new ConcurrentHashMap<>();

    public FileTransferManager(ServerConfig config, FileRepository fileRepository) throws IOException {
        this.config = config;
        this.fileRepository = fileRepository;
        this.storageDir = config.getStorageDir().toAbsolutePath();
        this.tempDir = storageDir.resolve("tmp");
        Files.createDirectories(storageDir);
        Files.createDirectories(tempDir);
    }

    public int initUpload(long userId, String name, String mime, long size, Long durationMs)
            throws ServerException, IOException {
        if (name == null || name.isBlank()) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Nom de fichier manquant.");
        }
        String sanitized = sanitizeDisplayName(name);
        String ext = extractExtension(sanitized);
        if (config.getBlockedExtensions().contains(ext)) {
            throw new ServerException(ErrorCode.FILE_TYPE_REJECTED, "Type de fichier interdit : " + ext);
        }
        if (size <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Taille de fichier invalide.");
        }
        if (size > config.getMaxFileSize()) {
            throw new ServerException(
                    ErrorCode.FILE_TOO_LARGE,
                    "Fichier trop volumineux (max " + config.getMaxFileSize() + " octets).");
        }

        int transferId = transferIdSeq.getAndIncrement();
        Path tempPath = tempDir.resolve("upload-" + transferId + "-" + UUID.randomUUID() + ".part");
        Files.createFile(tempPath);

        String safeMime = (mime == null || mime.isBlank()) ? "application/octet-stream" : mime.trim();
        UploadSession session = new UploadSession(
                transferId, userId, sanitized, safeMime, size, durationMs, tempPath);
        activeUploads.put(transferId, session);
        return transferId;
    }

    public void acceptChunk(long userId, int transferId, int index, byte[] data)
            throws ServerException, IOException {
        UploadSession session = activeUploads.get(transferId);
        if (session == null || session.uploaderId != userId) {
            throw new ServerException(ErrorCode.TRANSFER_UNKNOWN, "Transfert inconnu ou expiré.");
        }
        synchronized (session) {
            if (index < session.nextIndex) {
                return;
            }
            if (index > session.nextIndex) {
                throw new ServerException(
                        ErrorCode.BAD_REQUEST,
                        "Index de morceau inattendu : attendu " + session.nextIndex + ", reçu " + index);
            }
            if (session.bytesWritten + data.length > config.getMaxFileSize()
                    || session.bytesWritten + data.length > session.expectedSize) {
                throw new ServerException(ErrorCode.FILE_TOO_LARGE, "La taille reçue dépasse la limite autorisée.");
            }
            try (OutputStream out = Files.newOutputStream(session.tempPath, StandardOpenOption.APPEND)) {
                out.write(data);
            }
            session.bytesWritten += data.length;
            session.nextIndex++;
        }
    }

    public int getUploadNextIndex(long userId, int transferId) throws ServerException {
        UploadSession session = activeUploads.get(transferId);
        if (session == null || session.uploaderId != userId) {
            throw new ServerException(ErrorCode.TRANSFER_UNKNOWN, "Transfert inconnu ou expiré.");
        }
        synchronized (session) {
            return session.nextIndex;
        }
    }

    public long finishUpload(long userId, int transferId, int chunkCount)
            throws ServerException, IOException, SQLException {
        UploadSession session = activeUploads.get(transferId);
        if (session == null || session.uploaderId != userId) {
            throw new ServerException(ErrorCode.TRANSFER_UNKNOWN, "Transfert inconnu ou expiré.");
        }
        synchronized (session) {
            if (session.nextIndex != chunkCount) {
                throw new ServerException(
                        ErrorCode.BAD_REQUEST,
                        "Nombre de morceaux incomplet : reçu " + session.nextIndex + " sur " + chunkCount);
            }
            if (session.bytesWritten != session.expectedSize) {
                throw new ServerException(
                        ErrorCode.BAD_REQUEST,
                        "Taille finale incorrecte : reçu " + session.bytesWritten
                                + " octets sur " + session.expectedSize);
            }
            String storedName = UUID.randomUUID() + ".bin";
            Path finalPath = storageDir.resolve(storedName);
            Files.move(session.tempPath, finalPath, StandardCopyOption.REPLACE_EXISTING);
            activeUploads.remove(transferId);
            return fileRepository.createFile(
                    userId,
                    session.originalName,
                    storedName,
                    session.mime,
                    session.bytesWritten,
                    session.durationMs);
        }
    }

    public DownloadPlan initDownload(long fileId, int fromIndex) throws ServerException {
        FileRepository.StoredFile stored;
        try {
            stored = fileRepository.findById(fileId);
        } catch (SQLException e) {
            throw new ServerException(ErrorCode.INTERNAL, "Erreur de lecture des métadonnées fichier.");
        }
        if (stored == null) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Fichier introuvable.");
        }
        Path path = storageDir.resolve(stored.storedName);
        if (!Files.exists(path)) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Contenu du fichier introuvable sur le disque.");
        }
        int chunkSize = config.getChunkSize();
        long size = stored.attachment.getSize();
        int chunkCount = (int) Math.max(1L, (size + chunkSize - 1L) / chunkSize);
        if (fromIndex < 0 || fromIndex >= chunkCount) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Index de reprise invalide.");
        }
        int transferId = transferIdSeq.getAndIncrement();
        return new DownloadPlan(transferId, path, size, chunkCount, fromIndex, chunkSize);
    }

    public void cleanupUserUploads(long userId) {
        activeUploads.entrySet().removeIf(entry -> {
            UploadSession session = entry.getValue();
            if (session.uploaderId == userId) {
                try {
                    Files.deleteIfExists(session.tempPath);
                } catch (IOException ignored) {
                }
                return true;
            }
            return false;
        });
    }

    public byte[] readChunk(Path filePath, int index, int chunkSize) throws IOException {
        long offset = (long) index * chunkSize;
        try (InputStream in = Files.newInputStream(filePath)) {
            long skipped = 0;
            while (skipped < offset) {
                long s = in.skip(offset - skipped);
                if (s <= 0) {
                    if (in.read() == -1) {
                        return new byte[0];
                    }
                    s = 1;
                }
                skipped += s;
            }
            byte[] buffer = new byte[chunkSize];
            int totalRead = 0;
            while (totalRead < chunkSize) {
                int r = in.read(buffer, totalRead, chunkSize - totalRead);
                if (r == -1) {
                    break;
                }
                totalRead += r;
            }
            if (totalRead == chunkSize) {
                return buffer;
            }
            byte[] trimmed = new byte[totalRead];
            System.arraycopy(buffer, 0, trimmed, 0, totalRead);
            return trimmed;
        }
    }

    private static String sanitizeDisplayName(String name) {
        String base = name.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        return base.replaceAll("[\\r\\n\\t]", "_").trim();
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot).toLowerCase(Locale.ROOT);
    }
}
