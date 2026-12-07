package com.example.hive.protocol.model;

/**
 * Représentation d'un groupe ou d'une conversation directe.
 */
public class Group {

    private long id;
    private String name;
    private GroupKind kind;
    private Long createdBy;
    private int memberCount;
    private long createdAt;

    public Group() {
    }

    public Group(long id, String name, GroupKind kind, Long createdBy, int memberCount, long createdAt) {
        this.id = id;
        this.name = name;
        this.kind = kind;
        this.createdBy = createdBy;
        this.memberCount = memberCount;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public GroupKind getKind() {
        return kind;
    }

    public void setKind(GroupKind kind) {
        this.kind = kind;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public int getMemberCount() {
        return memberCount;
    }

    public void setMemberCount(int memberCount) {
        this.memberCount = memberCount;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
