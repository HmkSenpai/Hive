package com.example.hive.protocol.payload;

import com.example.hive.protocol.envelope.EventEnvelope;
import com.example.hive.protocol.model.User;
import java.util.ArrayList;
import java.util.List;

/**
 * Payloads liés au handshake et à l'authentification.
 */
public final class AuthPayloads {

    private AuthPayloads() {
    }

    public static class HelloRequest {
        public int protocol;
        public String appVersion;
        public String deviceId;

        public HelloRequest() {
        }

        public HelloRequest(int protocol, String appVersion, String deviceId) {
            this.protocol = protocol;
            this.appVersion = appVersion;
            this.deviceId = deviceId;
        }
    }

    public static class HelloResponse {
        public String serverVersion;
        public int chunkSize;
        public long maxFileSize;
        public long serverTime;

        public HelloResponse() {
        }

        public HelloResponse(String serverVersion, int chunkSize, long maxFileSize, long serverTime) {
            this.serverVersion = serverVersion;
            this.chunkSize = chunkSize;
            this.maxFileSize = maxFileSize;
            this.serverTime = serverTime;
        }
    }

    public static class LoginRequest {
        public String matricule;
        public String password;

        public LoginRequest() {
        }

        public LoginRequest(String matricule, String password) {
            this.matricule = matricule;
            this.password = password;
        }
    }

    public static class ActivateRequest {
        public String matricule;
        public String newPassword;

        public ActivateRequest() {
        }

        public ActivateRequest(String matricule, String newPassword) {
            this.matricule = matricule;
            this.newPassword = newPassword;
        }
    }

    public static class AuthResponse {
        public User user;
        public String token;
        public long lastSeq;

        public AuthResponse() {
        }

        public AuthResponse(User user, String token, long lastSeq) {
            this.user = user;
            this.token = token;
            this.lastSeq = lastSeq;
        }
    }

    public static class ResumeRequest {
        public String token;
        public long lastSeq;

        public ResumeRequest() {
        }

        public ResumeRequest(String token, long lastSeq) {
            this.token = token;
            this.lastSeq = lastSeq;
        }
    }

    public static class ResumeResponse {
        public User user;
        public List<EventEnvelope> missed = new ArrayList<>();

        public ResumeResponse() {
        }

        public ResumeResponse(User user, List<EventEnvelope> missed) {
            this.user = user;
            this.missed = missed != null ? missed : new ArrayList<>();
        }
    }

    public static class LookupRequest {
        public String matricule;

        public LookupRequest() {
        }

        public LookupRequest(String matricule) {
            this.matricule = matricule;
        }
    }

    /** Réponse publique et limitée à USER_LOOKUP : aucun secret n'est transmis. */
    public static class LookupResponse {
        public boolean found;
        public String matricule;
        public String nom;
        public String prenom;
        public String filiere;
        public String niveau;
        public String salle;
        public boolean activated;

        public LookupResponse() {
        }
    }
}
