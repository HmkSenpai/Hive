package com.example.hive.protocol.envelope;

import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolJson;
import com.google.gson.JsonObject;

/**
 * Enveloppe de requête envoyée par le client vers le serveur.
 */
public class RequestEnvelope {

    private int v = ProtocolConstants.PROTOCOL_VERSION;
    private String type;
    private String id;
    private JsonObject payload;

    public RequestEnvelope() {
    }

    public RequestEnvelope(String type, String id, JsonObject payload) {
        this.v = ProtocolConstants.PROTOCOL_VERSION;
        this.type = type;
        this.id = id;
        this.payload = payload != null ? payload : new JsonObject();
    }

    public static RequestEnvelope of(String type, String id, Object payloadObj) {
        return new RequestEnvelope(type, id, ProtocolJson.toJsonObject(payloadObj));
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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public JsonObject getPayload() {
        return payload;
    }

    public void setPayload(JsonObject payload) {
        this.payload = payload;
    }
}
