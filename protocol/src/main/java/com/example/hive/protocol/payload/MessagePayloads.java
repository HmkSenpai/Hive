package com.example.hive.protocol.payload;

import com.example.hive.protocol.model.Message;
import com.example.hive.protocol.model.MessageKind;
import java.util.ArrayList;
import java.util.List;

/**
 * Payloads liés à l'envoi et à l'historique des messages.
 */
public final class MessagePayloads {

    private MessagePayloads() {
    }

    public static class SendMessageRequest {
        public String clientId;
        public long groupId;
        public MessageKind kind;
        public String body;
        public List<Long> attachmentIds = new ArrayList<>();

        public SendMessageRequest() {
        }

        public SendMessageRequest(
                String clientId,
                long groupId,
                MessageKind kind,
                String body,
                List<Long> attachmentIds) {
            this.clientId = clientId;
            this.groupId = groupId;
            this.kind = kind;
            this.body = body;
            this.attachmentIds = attachmentIds != null ? attachmentIds : new ArrayList<>();
        }
    }

    public static class SendMessageResponse {
        public Message message;

        public SendMessageResponse() {
        }

        public SendMessageResponse(Message message) {
            this.message = message;
        }
    }

    public static class HistoryRequest {
        public long groupId;
        public Long beforeId;
        public Integer limit;

        public HistoryRequest() {
        }

        public HistoryRequest(long groupId, Long beforeId, Integer limit) {
            this.groupId = groupId;
            this.beforeId = beforeId;
            this.limit = limit;
        }
    }

    public static class HistoryResponse {
        public List<Message> messages = new ArrayList<>();
        public boolean hasMore;

        public HistoryResponse() {
        }

        public HistoryResponse(List<Message> messages, boolean hasMore) {
            this.messages = messages != null ? messages : new ArrayList<>();
            this.hasMore = hasMore;
        }
    }

    public static class ReadRequest {
        public long groupId;
        public long upToId;

        public ReadRequest() {
        }

        public ReadRequest(long groupId, long upToId) {
            this.groupId = groupId;
            this.upToId = upToId;
        }
    }
}
