package com.example.hive.protocol.payload;

import com.example.hive.protocol.envelope.EventEnvelope;
import java.util.ArrayList;
import java.util.List;

/**
 * Payloads liés à la synchronisation incrémentale.
 */
public final class SyncPayloads {

    private SyncPayloads() {
    }

    public static class SyncRequest {
        public long lastSeq;

        public SyncRequest() {
        }

        public SyncRequest(long lastSeq) {
            this.lastSeq = lastSeq;
        }
    }

    public static class SyncResponse {
        public List<EventEnvelope> events = new ArrayList<>();
        public boolean complete;

        public SyncResponse() {
        }

        public SyncResponse(List<EventEnvelope> events, boolean complete) {
            this.events = events != null ? events : new ArrayList<>();
            this.complete = complete;
        }
    }
}
