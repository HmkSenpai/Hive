package com.example.hive.model;

import java.util.Objects;

/**
 * Miroir local du modèle FeedPost décrit dans protocol.md §4.
 * À remplacer par la classe partagée com.hive.protocol.FeedPost après fusion de la PR contract.
 */
public final class FeedPost {

    public enum Source { INTERNAL, SCHOOL_SITE }
    public enum Scope { ALL, FILIERE, SALLE }

    private final long id;
    private final Source source;
    private final String title;
    private final String body;
    private final String authorLabel;
    private final Scope scope;
    private final boolean pinned;
    private final boolean urgent;
    private final long publishedAt;
    private final String url;

    public FeedPost(long id, Source source, String title, String body, String authorLabel,
                    Scope scope, boolean pinned, boolean urgent, long publishedAt, String url) {
        this.id = id;
        this.source = Objects.requireNonNull(source, "source");
        this.title = Objects.requireNonNull(title, "title");
        this.body = Objects.requireNonNull(body, "body");
        this.authorLabel = Objects.requireNonNull(authorLabel, "authorLabel");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.pinned = pinned;
        this.urgent = urgent;
        this.publishedAt = publishedAt;
        this.url = url;
    }

    public long getId() { return id; }
    public Source getSource() { return source; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getAuthorLabel() { return authorLabel; }
    public Scope getScope() { return scope; }
    public boolean isPinned() { return pinned; }
    public boolean isUrgent() { return urgent; }
    public long getPublishedAt() { return publishedAt; }
    public String getUrl() { return url; }
}
