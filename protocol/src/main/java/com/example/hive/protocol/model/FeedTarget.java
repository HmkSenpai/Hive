package com.example.hive.protocol.model;

/**
 * Cible d'une annonce du fil d'actualités (école, filière ou salle).
 */
public class FeedTarget {

    private TargetScope scope;
    private Long id;

    public FeedTarget() {
    }

    public FeedTarget(TargetScope scope, Long id) {
        this.scope = scope;
        this.id = id;
    }

    public static FeedTarget all() {
        return new FeedTarget(TargetScope.ALL, null);
    }

    public TargetScope getScope() {
        return scope;
    }

    public void setScope(TargetScope scope) {
        this.scope = scope;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
