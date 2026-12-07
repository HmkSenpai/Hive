package com.example.hive.protocol.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Message échangé dans un groupe ou une conversation directe.
 */
public class Message {

    private long id;
    private String clientId;
    private long groupId;
    private long senderId;
    private MessageKind kind;
    private String body;
    private List<Attachment> attachments = new ArrayList<>();
    private long sentAt;

    public Message() {
    }

    public Message(
            long id,
            String clientId,
            long groupId,
            long senderId,
            MessageKind kind,
            String body,
            List<Attachment> attachments,
            long sentAt) {
        this.id = id;
        this.clientId = clientId;
        this.groupId = groupId;
        this.senderId = senderId;
        this.kind = kind;
        this.body = body;
        this.attachments = attachments != null ? attachments : new ArrayList<>();
        this.sentAt = sentAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public long getSenderId() {
        return senderId;
    }

    public void setSenderId(long senderId) {
        this.senderId = senderId;
    }

    public MessageKind getKind() {
        return kind;
    }

    public void setKind(MessageKind kind) {
        this.kind = kind;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public List<Attachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = attachments != null ? attachments : new ArrayList<>();
    }

    public long getSentAt() {
        return sentAt;
    }

    public void setSentAt(long sentAt) {
        this.sentAt = sentAt;
    }
}
