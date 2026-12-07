package com.example.hive.protocol.envelope;

import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolJson;
import com.google.gson.JsonObject;

/**
 * Enveloppe de réponse envoyée par le serveur au client.
 */
public class ResponseEnvelope {

    private int v = ProtocolConstants.PROTOCOL_VERSION;
    private String type;
    private String replyTo;
    private boolean ok;
    private JsonObject payload;
    private ErrorPayload error;

    public ResponseEnvelope() {
    }

    public static ResponseEnvelope ok(String type, String replyTo, Object payloadObj) {
        ResponseEnvelope env = new ResponseEnvelope();
        env.v = ProtocolConstants.PROTOCOL_VERSION;
        env.type = type;
        env.replyTo = replyTo;
        env.ok = true;
        env.payload = payloadObj instanceof JsonObject
                ? (JsonObject) payloadObj
                : ProtocolJson.toJsonObject(payloadObj);
        return env;
    }

    public static ResponseEnvelope error(String type, String replyTo, String code, String message) {
        ResponseEnvelope env = new ResponseEnvelope();
        env.v = ProtocolConstants.PROTOCOL_VERSION;
        env.type = type;
        env.replyTo = replyTo;
        env.ok = false;
        env.error = new ErrorPayload(code, message);
        return env;
    }

    public int getV() {
        return v;
    }

    public void setV(int v) {
        this.v = v;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getReplyTo() {
        return replyTo;
    }

    public void setReplyTo(String replyTo) {
        this.replyTo = replyTo;
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public JsonObject getPayload() {
        return payload;
    }

    public void setPayload(JsonObject payload) {
        this.payload = payload;
    }

    public ErrorPayload getError() {
        return error;
    }

    public void setError(ErrorPayload error) {
        this.error = error;
    }
}
