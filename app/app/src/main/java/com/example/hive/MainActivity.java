package com.example.hive;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.hive.data.FeedRepository;
import com.example.hive.data.NetworkFeedRepository;
import com.example.hive.data.contract.TcpHiveClient;
import com.example.hive.ui.FeedFragment;
import com.example.hive.ui.PlaceholderFragment;
import com.example.hive.ui.onboarding.OnboardingActivity;

/** Hôte des trois onglets : Actualités, Discussions, Commerce. */
public class MainActivity extends AppCompatActivity {

    private TcpHiveClient client;
    private FeedRepository feedRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SharedPreferences prefs = getSharedPreferences("hive_session", MODE_PRIVATE);
        String address = prefs.getString("address", null);
        String token = prefs.getString("token", null);
        if (address == null || token == null) {
            startOnboarding();
            finish();
            return;
        }
        client = new TcpHiveClient(address);
        client.setSession(token, prefs.getLong("lastSeq", 0L));
        client.setSessionExpiredListener(() -> {
            prefs.edit().clear().apply();
            startOnboarding();
            finish();
        });
        feedRepository = new NetworkFeedRepository(client);

        show(new FeedFragment());
        View.OnClickListener actualites = v -> show(new FeedFragment());
        findViewById(R.id.navActualites).setOnClickListener(actualites);
        findViewById(R.id.navHexButton).setOnClickListener(actualites);
        findViewById(R.id.navDiscussions).setOnClickListener(v -> show(
                PlaceholderFragment.newInstance(getString(R.string.nav_discussions))));
        findViewById(R.id.navCommerce).setOnClickListener(v -> show(
                PlaceholderFragment.newInstance(getString(R.string.nav_commerce))));
    }

    public FeedRepository getFeedRepository() {
        return feedRepository;
    }

    private void startOnboarding() {
        Intent intent = new Intent(this, OnboardingActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, fragment)
                .commit();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) {
            client.close();
        }
    }
}
