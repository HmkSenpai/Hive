package com.example.hive.protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Encodage et décodage des trames TCP selon le format :
 * [longueur : 4 octets big-endian][type : 1 octet][charge utile : n octets].
 */
public final class FrameCodec {

    private FrameCodec() {
    }

    /**
     * Lit une trame complète depuis le flux. Retourne {@code null} si le flux est fermé proprement
     * avant le premier octet d'en-tête.
     */
    public static Frame readFrame(InputStream in) throws IOException, ProtocolException {
        DataInputStream dis = in instanceof DataInputStream ? (DataInputStream) in : new DataInputStream(in);
        int firstByte = dis.read();
        if (firstByte == -1) {
            return null;
        }
        int b2 = dis.read();
        int b3 = dis.read();
        int b4 = dis.read();
        if ((b2 | b3 | b4) < 0) {
            throw new EOFException("Fin de flux inattendue pendant la lecture de la longueur de trame.");
        }
        int length = (firstByte << 24) | (b2 << 16) | (b3 << 8) | b4;
        if (length < 1) {
            throw new ProtocolException("Longueur de trame invalide : " + length);
        }

        byte typeCode = dis.readByte();
        FrameType type = FrameType.fromCode(typeCode);
        int payloadLength = length - 1;

        switch (type) {
            case PING:
                if (payloadLength != 0) {
                    throw new ProtocolException("Une trame PING doit avoir une charge utile vide.");
                }
                return Frame.ping();

            case PONG:
                if (payloadLength != 0) {
                    throw new ProtocolException("Une trame PONG doit avoir une charge utile vide.");
                }
                return Frame.pong();

            case JSON:
                if (payloadLength == 0 || payloadLength > ProtocolConstants.MAX_JSON_FRAME_BYTES) {
                    throw new ProtocolException("Taille de trame JSON hors limites : " + payloadLength);
                }
                byte[] jsonBytes = new byte[payloadLength];
                dis.readFully(jsonBytes);
                return Frame.json(new String(jsonBytes, StandardCharsets.UTF_8));

            case FILE_CHUNK:
                if (payloadLength < 8 || payloadLength > ProtocolConstants.MAX_FILE_CHUNK_FRAME_BYTES) {
                    throw new ProtocolException("Taille de trame FILE_CHUNK hors limites : " + payloadLength);
                }
                int transferId = dis.readInt();
                int index = dis.readInt();
                byte[] chunkData = new byte[payloadLength - 8];
                dis.readFully(chunkData);
                return Frame.fileChunk(transferId, index, chunkData);

            default:
                throw new ProtocolException("Type de trame non géré : " + type);
        }
    }

    /**
     * Écrit une trame complète sur le flux de sortie.
     */
    public static void writeFrame(OutputStream out, Frame frame) throws IOException {
        DataOutputStream dos = out instanceof DataOutputStream ? (DataOutputStream) out : new DataOutputStream(out);
        byte[] bytes = encodeToBytes(frame);
        dos.write(bytes);
        dos.flush();
    }

    /**
     * Sérialise une trame en tableau d'octets prêt à l'envoi.
     */
    public static byte[] encodeToBytes(Frame frame) {
        FrameType type = frame.getType();
        byte[] payload = frame.getPayload();
        int payloadLength = type == FrameType.FILE_CHUNK ? payload.length + 8 : payload.length;
        int frameLength = 1 + payloadLength;

        ByteBuffer buffer = ByteBuffer.allocate(4 + frameLength);
        buffer.putInt(frameLength);
        buffer.put(type.getCode());
        if (type == FrameType.FILE_CHUNK) {
            buffer.putInt(frame.getTransferId());
            buffer.putInt(frame.getChunkIndex());
        }
        if (payload.length > 0) {
            buffer.put(payload);
        }
        return buffer.array();
    }
}
