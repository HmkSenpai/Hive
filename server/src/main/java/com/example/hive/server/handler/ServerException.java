package com.example.hive.server.handler;

/**
 * Exception metier associee à un code d'erreur du protocole Hive.
 */
public class ServerException extends Exception {

    private final String code;

    public ServerException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
