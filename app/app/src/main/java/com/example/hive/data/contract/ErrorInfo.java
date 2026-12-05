package com.example.hive.data.contract;

/** Erreur renvoyée par le serveur (protocol.md §3 et §8). */
public final class ErrorInfo {
    private final String code;
    private final String message;

    public ErrorInfo(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
}
