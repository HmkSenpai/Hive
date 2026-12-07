package com.example.hive.protocol.model;

/**
 * Rôles utilisateurs dans Hive.
 */
public enum Role {
    STUDENT,
    DELEGATE,
    COUNCIL,
    ADMIN,
    SUPERADMIN;

    public boolean canPublishFeed() {
        return this == COUNCIL || this == ADMIN || this == SUPERADMIN;
    }
}
