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
import com.example.hive.protocol.model.User;
import com.example.hive.protocol.payload.AuthPayloads;

/** Parcours dynamique : decouverte → matricule → connexion/activation → profil → accueil. */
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
                            saveUser(value.user);
                            startHome();
                        }
                        @Override public void onError(ErrorPayload error) {
                            show(new IntroFragment(), false);
                        }
                    });
        } else {
            show(new IntroFragment(), false);
        }
    }

    private void show(Fragment fragment, boolean addToBack) {
        androidx.fragment.app.FragmentTransaction tx = getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.anim.slide_in_right, R.anim.slide_out_left,
                        R.anim.fade_in, R.anim.fade_in)
                .replace(R.id.onboardingContainer, fragment);
        if (addToBack) {
            tx.addToBackStack(null);
        }
        tx.commit();
    }

    HiveClient getHiveClient() { return client; }
    String getMatricule() { return matricule; }

    @Override public void onIntroContinue() { show(new ServerFragment(), true); }

    @Override
    public void onServerConnected(String address) {
        serverAddress = address;
        client.close();
        client = new TcpHiveClient(address);
        show(new MatriculeFragment(), true);
    }

    @Override public void onMatriculeFound(String value) {
        matricule = value;
        show(new LoginFragment(), true);
    }

    @Override public void onActivationRequired(String value) {
        matricule = value;
        show(new ActivationFragment(), true);
    }

    @Override public void onLoginSuccess(AuthPayloads.AuthResponse result) {
        auth = result;
        show(new ProfileFragment(), true);
    }

    @Override public void onChangeServer() { show(new ServerFragment(), true); }

    @Override public void onBack() {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStackImmediate();
        } else {
            show(new IntroFragment(), false);
        }
    }

    @Override
    public void onProfileDone(String pseudo) {
        if (auth != null) {
            saveUser(auth.user);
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

    private void saveUser(User user) {
        if (user == null) {
            return;
        }
        String name = (user.getPrenom() == null ? "" : user.getPrenom()) + " "
                + (user.getNom() == null ? "" : user.getNom());
        prefs.edit()
                .putString("user_name", name.trim())
                .putString("user_role", user.getRole() == null ? "" : user.getRole().name())
                .putString("user_matricule", user.getMatricule())
                .apply();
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
