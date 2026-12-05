package com.example.hive.protocol;

/**
 * Codes d'erreur standardisés renvoyés par le serveur.
 */
public final class ErrorCode {

    public static final String PROTOCOL_UNSUPPORTED = "PROTOCOL_UNSUPPORTED";
    public static final String BAD_REQUEST = "BAD_REQUEST";
    public static final String AUTH_REQUIRED = "AUTH_REQUIRED";
    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String UNKNOWN_MATRICULE = "UNKNOWN_MATRICULE";
    public static final String ACTIVATION_REQUIRED = "ACTIVATION_REQUIRED";
    public static final String TOO_MANY_ATTEMPTS = "TOO_MANY_ATTEMPTS";
    public static final String TOKEN_INVALID = "TOKEN_INVALID";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String NOT_A_MEMBER = "NOT_A_MEMBER";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String FILE_TOO_LARGE = "FILE_TOO_LARGE";
    public static final String FILE_TYPE_REJECTED = "FILE_TYPE_REJECTED";
    public static final String TRANSFER_UNKNOWN = "TRANSFER_UNKNOWN";
    public static final String RATE_LIMITED = "RATE_LIMITED";
    public static final String INTERNAL = "INTERNAL";

    private ErrorCode() {
    }
}
