package com.example.hive.data.contract;

/** Opérations du contrat utilisées par le parcours d'ouverture. */
public interface HiveClient {
    void discoverServer(ResultCallback<String> callback);
    void hello(ResultCallback<HelloInfo> callback);
    void login(String matricule, String password, ResultCallback<AuthResult> callback);
    void activate(String matricule, String newPassword, ResultCallback<AuthResult> callback);
    void resume(String token, long lastSeq, ResultCallback<AuthResult> callback);
}
