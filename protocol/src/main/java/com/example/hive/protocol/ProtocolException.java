package com.example.hive.protocol;

/**
 * Exception levée lorsqu'une trame ou un message ne respecte pas le contrat du protocole.
 */
public class ProtocolException extends Exception {

    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
