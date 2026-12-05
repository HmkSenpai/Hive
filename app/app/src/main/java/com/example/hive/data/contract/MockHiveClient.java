package com.example.hive.data.contract;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Client fictif respectant les types du contrat. À remplacer par un client TCP
 * utilisant les mêmes méthodes quand protocol/ et le serveur seront prêts.
 * Aucune donnée d'étudiant réelle n'est utilisée ici.
 */
public final class MockHiveClient implements HiveClient {

    private static final String SERVER = "192.168.1.10:5050";
    private static final String MATRICULE = "24T118";
    private static final String TOKEN = "mock-token-24T118";
    private static boolean activated;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    public void discoverServer(ResultCallback<String> callback) {
        run(() -> callback.onSuccess(SERVER));
    }

    @Override
    public void hello(ResultCallback<HelloInfo> callback) {
        run(() -> callback.onSuccess(new HelloInfo("0.1.0", 32768, 10_485_760,
                System.currentTimeMillis())));
    }

    @Override
    public void login(String matricule, String password, ResultCallback<AuthResult> callback) {
        run(() -> {
            if (!MATRICULE.equals(matricule)) {
                callback.onError(new ErrorInfo("UNKNOWN_MATRICULE",
                        "Ce matricule est absent de la liste de l'école."));
            } else if (!activated) {
                callback.onError(new ErrorInfo("ACTIVATION_REQUIRED",
                        "Votre compte n'a jamais été activé."));
            } else {
                callback.onSuccess(authResult());
            }
        });
    }

    @Override
    public void activate(String matricule, String newPassword, ResultCallback<AuthResult> callback) {
        run(() -> {
            if (!MATRICULE.equals(matricule)) {
                callback.onError(new ErrorInfo("UNKNOWN_MATRICULE",
                        "Ce matricule est absent de la liste de l'école."));
                return;
            }
            activated = true;
            callback.onSuccess(authResult());
        });
    }

    @Override
    public void resume(String token, long lastSeq, ResultCallback<AuthResult> callback) {
        run(() -> {
            if (!TOKEN.equals(token)) {
                callback.onError(new ErrorInfo("TOKEN_INVALID",
                        "Votre session a expiré. Reconnectez-vous."));
            } else {
                callback.onSuccess(authResult());
            }
        });
    }

    private static AuthResult authResult() {
        return new AuthResult(new User(7, MATRICULE, "TRAORÉ", "Amina", "STUDENT", 3),
                TOKEN, 0);
    }

    /** Simule le temps d'un aller-retour réseau, hors du thread principal. */
    private void run(Runnable work) {
        executor.execute(() -> {
            try {
                Thread.sleep(450);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            main.post(work);
        });
    }
}
