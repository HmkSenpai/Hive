package com.example.hive.ui.onboarding;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.hive.MainActivity;
import com.example.hive.R;
import com.example.hive.data.contract.HiveClient;
import com.example.hive.data.contract.ResultCallback;
import com.example.hive.data.contract.TcpHiveClient;
import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.payload.AuthPayloads;

/** Parcours ouverture → découverte → activation → profil → accueil, branché au serveur TCP. */
public final class OnboardingActivity extends AppCompatActivity implements OnboardingListener {

    private HiveClient client;
    private SharedPreferences prefs;
    private String matricule;
    private AuthPayloads.AuthResponse auth;
    private String serverAddress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        prefs = getSharedPreferences("hive_session", MODE_PRIVATE);
        client = new TcpHiveClient();

        serverAddress = prefs.getString("address", null);
        String token = prefs.getString("token", null);
        if (token != null && serverAddress != null) {
            client = new TcpHiveClient(serverAddress);
            client.resume(token, prefs.getLong("lastSeq", 0),
                    new ResultCallback<AuthPayloads.ResumeResponse>() {
                        @Override public void onSuccess(AuthPayloads.ResumeResponse value) {
                            startHome();
                        }
                        @Override public void onError(ErrorPayload error) {
                            show(new IntroFragment());
                        }
                    });
        } else {
            show(new IntroFragment());
        }
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.onboardingContainer, fragment)
                .commit();
    }

    HiveClient getHiveClient() { return client; }
    String getMatricule() { return matricule; }

    @Override public void onIntroContinue() { show(new ServerFragment()); }

    @Override
    public void onServerConnected(String address) {
        serverAddress = address;
        client.close();
        client = new TcpHiveClient(address);
        show(new MatriculeFragment());
    }

    @Override public void onMatriculeFound(String value) {
        matricule = value;
        show(new ActivationFragment());
    }

    @Override public void onLoginSuccess(AuthPayloads.AuthResponse result) {
        auth = result;
        show(new ProfileFragment());
    }

    @Override public void onChangeServer() { show(new ServerFragment()); }

    @Override
    public void onProfileDone(String pseudo) {
        if (auth != null) {
            prefs.edit()
                    .putString("address", serverAddress)
                    .putString("token", auth.token)
                    .putLong("lastSeq", auth.lastSeq)
                    .putString("pseudo", pseudo)
                    .putString("matricule", matricule)
                    .apply();
        }
        startHome();
    }

    private void startHome() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) {
            client.close();
        }
    }
}
