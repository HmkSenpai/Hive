package com.example.hive.data.contract;

/** Réponse de AUTH_LOGIN / AUTH_ACTIVATE / AUTH_RESUME (protocol.md §5.1). */
public final class AuthResult {
    private final User user;
    private final String token;
    private final long lastSeq;

    public AuthResult(User user, String token, long lastSeq) {
        this.user = user;
        this.token = token;
        this.lastSeq = lastSeq;
    }

    public User getUser() { return user; }
    public String getToken() { return token; }
    public long getLastSeq() { return lastSeq; }
}
