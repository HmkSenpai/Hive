package com.hive.protocol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Publication du fil (protocol.md §4). */
public final class FeedPost {
    private final long id;
    private final FeedSource source;
    private final String title;
    private final String body;
    private final long authorId;
    private final String authorLabel;
    private final TargetScope targetScope;
    private final Long targetId;
    private final boolean pinned;
    private final boolean urgent;
    private final long publishedAt;
    private final String url;
    private final List<Attachment> attachments;

    public FeedPost(long id, FeedSource source, String title, String body, long authorId,
                    String authorLabel, TargetScope targetScope, Long targetId,
                    boolean pinned, boolean urgent, long publishedAt, String url,
                    List<Attachment> attachments) {
        this.id = id;
        this.source = Objects.requireNonNull(source, "source");
        this.title = Objects.requireNonNull(title, "title");
        this.body = Objects.requireNonNull(body, "body");
        this.authorId = authorId;
        this.authorLabel = Objects.requireNonNull(authorLabel, "authorLabel");
        this.targetScope = Objects.requireNonNull(targetScope, "targetScope");
        this.targetId = targetId;
        this.pinned = pinned;
        this.urgent = urgent;
        this.publishedAt = publishedAt;
        this.url = url;
        this.attachments = Collections.unmodifiableList(new ArrayList<>(
                Objects.requireNonNull(attachments, "attachments")));
    }

    public long getId() { return id; }
    public FeedSource getSource() { return source; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public long getAuthorId() { return authorId; }
    public String getAuthorLabel() { return authorLabel; }
    public TargetScope getTargetScope() { return targetScope; }
    public Long getTargetId() { return targetId; }
    public boolean isPinned() { return pinned; }
    public boolean isUrgent() { return urgent; }
    public long getPublishedAt() { return publishedAt; }
    public String getUrl() { return url; }
    public List<Attachment> getAttachments() { return attachments; }
}
