package com.example.hive.protocol.envelope;

/**
 * Détail d'erreur dans une réponse serveur ({@code ok: false}).
 */
public class ErrorPayload {

    private String code;
    private String message;

    public ErrorPayload() {
    }

    public ErrorPayload(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
