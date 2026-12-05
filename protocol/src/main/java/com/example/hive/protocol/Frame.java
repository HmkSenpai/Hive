package com.example.hive.protocol;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Représentation d'une trame binaire du protocole Hive.
 */
public final class Frame {

    private final FrameType type;
    private final byte[] payload;
    private final int transferId;
    private final int chunkIndex;

    private Frame(FrameType type, byte[] payload, int transferId, int chunkIndex) {
        this.type = type;
        this.payload = payload;
        this.transferId = transferId;
        this.chunkIndex = chunkIndex;
    }

    public static Frame json(String jsonText) throws ProtocolException {
        if (jsonText == null) {
            throw new ProtocolException("Le contenu JSON ne peut pas être nul.");
        }
        byte[] bytes = jsonText.getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0 || bytes.length > ProtocolConstants.MAX_JSON_FRAME_BYTES) {
            throw new ProtocolException("Taille JSON invalide : " + bytes.length + " octets.");
        }
        return new Frame(FrameType.JSON, bytes, 0, 0);
    }

    public static Frame fileChunk(int transferId, int chunkIndex, byte[] data) throws ProtocolException {
        if (chunkIndex < 0) {
            throw new ProtocolException("Index de morceau négatif : " + chunkIndex);
        }
        byte[] safeData = data == null ? new byte[0] : Arrays.copyOf(data, data.length);
        if (safeData.length + 8 > ProtocolConstants.MAX_FILE_CHUNK_FRAME_BYTES) {
            throw new ProtocolException("Morceau de fichier trop grand : " + safeData.length);
        }
        return new Frame(FrameType.FILE_CHUNK, safeData, transferId, chunkIndex);
    }

    public static Frame ping() {
        return new Frame(FrameType.PING, new byte[0], 0, 0);
    }

    public static Frame pong() {
        return new Frame(FrameType.PONG, new byte[0], 0, 0);
    }

    public FrameType getType() {
        return type;
    }

    public byte[] getPayload() {
        return payload;
    }

    public String getJsonText() {
        if (type != FrameType.JSON) {
            throw new IllegalStateException("La trame n'est pas de type JSON.");
        }
        return new String(payload, StandardCharsets.UTF_8);
    }

    public int getTransferId() {
        if (type != FrameType.FILE_CHUNK) {
            throw new IllegalStateException("La trame n'est pas de type FILE_CHUNK.");
        }
        return transferId;
    }

    public int getChunkIndex() {
        if (type != FrameType.FILE_CHUNK) {
            throw new IllegalStateException("La trame n'est pas de type FILE_CHUNK.");
        }
        return chunkIndex;
    }
}
