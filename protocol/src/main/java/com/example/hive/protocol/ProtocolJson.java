package com.example.hive.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

/**
 * Utilitaire de sérialisation/désérialisation JSON conforme au protocole Hive.
 */
public final class ProtocolJson {

    private static final Gson GSON = new GsonBuilder()
            .disableHtmlEscaping()
            .create();

    private ProtocolJson() {
    }

    public static Gson gson() {
        return GSON;
    }

    public static String toJson(Object value) {
        return GSON.toJson(value);
    }

    public static JsonObject toJsonObject(Object value) {
        if (value == null) {
            return new JsonObject();
        }
        JsonElement element = GSON.toJsonTree(value);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("Le payload doit être un objet JSON.");
        }
        return element.getAsJsonObject();
    }

    public static <T> T fromJson(String json, Class<T> clazz) throws ProtocolException {
        try {
            return GSON.fromJson(json, clazz);
        } catch (JsonSyntaxException e) {
            throw new ProtocolException("JSON invalide : " + e.getMessage(), e);
        }
    }

    public static <T> T fromJsonElement(JsonElement element, Class<T> clazz) throws ProtocolException {
        try {
            return GSON.fromJson(element, clazz);
        } catch (JsonSyntaxException e) {
            throw new ProtocolException("Payload JSON invalide : " + e.getMessage(), e);
        }
    }

    public static JsonObject parseObject(String json) throws ProtocolException {
        try {
            JsonElement el = JsonParser.parseString(json);
            if (!el.isJsonObject()) {
                throw new ProtocolException("Le message JSON doit être un objet.");
            }
            return el.getAsJsonObject();
        } catch (JsonSyntaxException e) {
            throw new ProtocolException("JSON invalide : " + e.getMessage(), e);
        }
    }
}
