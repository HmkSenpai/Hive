package com.example.hive.data.contract;

import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.payload.AuthPayloads;
import com.example.hive.protocol.payload.FeedPayloads;

/** Operations du contrat utilisees par l'app. Implementees par le client TCP. */
public interface HiveClient {

    /** Decouverte UDP : renvoie "hôte:port". */
    void discoverServer(ResultCallback<String> callback);

    void hello(ResultCallback<AuthPayloads.HelloResponse> callback);

    void lookup(String matricule, ResultCallback<AuthPayloads.LookupResponse> callback);

    void login(String matricule, String password, ResultCallback<AuthPayloads.AuthResponse> callback);

    void activate(String matricule, String newPassword,
                  ResultCallback<AuthPayloads.AuthResponse> callback);

    void resume(String token, long lastSeq,
                ResultCallback<AuthPayloads.ResumeResponse> callback);

    void feedList(String source, ResultCallback<FeedPayloads.FeedListResponse> callback);

    void close();
}
