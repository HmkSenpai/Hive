package com.example.hive.ui.onboarding;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.hive.MainActivity;
import com.example.hive.R;
import com.example.hive.data.contract.AuthResult;
import com.example.hive.data.contract.ErrorInfo;
import com.example.hive.data.contract.HiveClient;
import com.example.hive.data.contract.MockHiveClient;
import com.example.hive.data.contract.ResultCallback;

/** Parcours ouverture → détection serveur → compte → accueil. Données fictives, types du contrat. */
public final class OnboardingActivity extends AppCompatActivity implements OnboardingListener {

    private HiveClient client;
    private SharedPreferences prefs;
    private String matricule;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        client = new MockHiveClient();
        prefs = getSharedPreferences("hive_session", MODE_PRIVATE);

        String token = prefs.getString("token", null);
        if (token == null) {
            show(new IntroFragment());
            return;
        }
        client.resume(token, prefs.getLong("lastSeq", 0), new ResultCallback<AuthResult>() {
            @Override public void onSuccess(AuthResult value) { startHome(); }
            @Override public void onError(ErrorInfo error) { show(new IntroFragment()); }
        });
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.onboardingContainer, fragment)
                .commit();
    }

    HiveClient getHiveClient() { return client; }
    String getMatricule() { return matricule; }

    @Override public void onIntroContinue() { show(new ServerFragment()); }
    @Override public void onServerConnected(String address) { show(new MatriculeFragment()); }
    @Override public void onMatriculeFound(String value) { matricule = value; show(new ActivationFragment()); }
    @Override public void onLoginSuccess(AuthResult result) { show(new ProfileFragment()); }
    @Override public void onChangeServer() { show(new ServerFragment()); }

    @Override
    public void onProfileDone(String pseudo) {
        prefs.edit()
                .putString("token", "mock-token-24T118")
                .putLong("lastSeq", 0)
                .putString("pseudo", pseudo)
                .apply();
        startHome();
    }

    private void startHome() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
