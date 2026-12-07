package com.example.hive.protocol.payload;

import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.Message;

/**
 * Payloads des événements poussés par le serveur.
 */
public final class EventPayloads {

    private EventPayloads() {
    }

    public static class MessageEvent {
        public Message message;

        public MessageEvent() {
        }

        public MessageEvent(Message message) {
            this.message = message;
        }
    }

    public static class GroupEvent {
        public Group group;

        public GroupEvent() {
        }

        public GroupEvent(Group group) {
            this.group = group;
        }
    }

    public static class GroupRemovedEvent {
        public long groupId;

        public GroupRemovedEvent() {
        }

        public GroupRemovedEvent(long groupId) {
            this.groupId = groupId;
        }
    }

    public static class FeedPostEvent {
        public FeedPost post;

        public FeedPostEvent() {
        }

        public FeedPostEvent(FeedPost post) {
            this.post = post;
        }
    }

    public static class FeedDeletedEvent {
        public long postId;

        public FeedDeletedEvent() {
        }

        public FeedDeletedEvent(long postId) {
            this.postId = postId;
        }
    }

    public static class ReadEvent {
        public long groupId;
        public long userId;
        public long upToId;

        public ReadEvent() {
        }

        public ReadEvent(long groupId, long userId, long upToId) {
            this.groupId = groupId;
            this.userId = userId;
            this.upToId = upToId;
        }
    }

    public static class FileDoneEvent {
        public int transferId;

        public FileDoneEvent() {
        }

        public FileDoneEvent(int transferId) {
            this.transferId = transferId;
        }
    }

    public static class ForceLogoutEvent {
        public String reason;

        public ForceLogoutEvent() {
        }

        public ForceLogoutEvent(String reason) {
            this.reason = reason;
        }
    }
}
