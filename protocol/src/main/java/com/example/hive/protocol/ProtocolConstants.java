package com.example.hive.protocol;

/**
 * Constantes globales du protocole TCP Hive v1.
 */
public final class ProtocolConstants {

    public static final int PROTOCOL_VERSION = 1;
    public static final int DEFAULT_PORT = 5050;
    public static final int DEFAULT_DISCOVERY_PORT = 5051;

    /** Taille maximale d'une charge utile JSON (64 Ko). */
    public static final int MAX_JSON_FRAME_BYTES = 64 * 1024;

    /** Taille par défaut d'un morceau de fichier (32 Ko). */
    public static final int DEFAULT_CHUNK_SIZE = 32 * 1024;

    /** Taille maximale d'une trame FILE_CHUNK (1 Mo + 8 octets d'en-tête). */
    public static final int MAX_FILE_CHUNK_FRAME_BYTES = 1024 * 1024 + 8;

    /** Taille maximale par défaut d'un fichier envoyé (10 Mo). */
    public static final long DEFAULT_MAX_FILE_SIZE = 10L * 1024 * 1024;

    /** Délai d'inactivité avant l'envoi d'un PING (20 s). */
    public static final long KEEPALIVE_IDLE_MS = 20_000L;

    /** Délai d'attente maximal pour recevoir un PONG (10 s). */
    public static final long KEEPALIVE_TIMEOUT_MS = 10_000L;

    /** Durée de validité d'un jeton de session après inactivité (30 jours). */
    public static final long TOKEN_EXPIRY_MS = 30L * 24 * 60 * 60 * 1000;

    private ProtocolConstants() {
    }
}
