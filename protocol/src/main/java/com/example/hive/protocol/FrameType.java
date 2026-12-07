package com.example.hive.protocol;

/**
 * Types de trames binaires sur le flux TCP.
 */
public enum FrameType {
    JSON((byte) 0x01),
    FILE_CHUNK((byte) 0x02),
    PING((byte) 0x03),
    PONG((byte) 0x04);

    private final byte code;

    FrameType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public static FrameType fromCode(byte code) throws ProtocolException {
        for (FrameType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new ProtocolException("Type de trame inconnu : 0x" + Integer.toHexString(code & 0xFF));
    }
}
