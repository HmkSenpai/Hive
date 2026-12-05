package com.example.hive.protocol.envelope;

import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolJson;
import com.google.gson.JsonObject;

/**
 * Enveloppe d'événement poussé par le serveur vers le client (sans requête).
 */
public class EventEnvelope {

    private int v = ProtocolConstants.PROTOCOL_VERSION;
    private String type;
    private long seq;
    private JsonObject payload;

    public EventEnvelope() {
    }

    public EventEnvelope(String type, long seq, JsonObject payload) {
        this.v = ProtocolConstants.PROTOCOL_VERSION;
        this.type = type;
        this.seq = seq;
        this.payload = payload != null ? payload : new JsonObject();
    }

    public static EventEnvelope of(String type, long seq, Object payloadObj) {
        return new EventEnvelope(type, seq, ProtocolJson.toJsonObject(payloadObj));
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

    public long getSeq() {
        return seq;
    }

    public void setSeq(long seq) {
        this.seq = seq;
    }

    public JsonObject getPayload() {
        return payload;
    }

    public void setPayload(JsonObject payload) {
        this.payload = payload;
    }
}
