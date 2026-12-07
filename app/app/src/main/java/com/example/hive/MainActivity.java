package com.example.hive;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.hive.data.FakeFeedRepository;
import com.example.hive.data.FeedRepository;
import com.example.hive.data.NetworkFeedRepository;
import com.example.hive.data.contract.HiveClient;
import com.example.hive.data.contract.TcpHiveClient;
import com.example.hive.ui.FeedFragment;
import com.example.hive.ui.PlaceholderFragment;

/** Hôte des trois onglets : Actualités, Discussions, Commerce. */
public class MainActivity extends AppCompatActivity {

    private HiveClient client;
    private FeedRepository feedRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SharedPreferences prefs = getSharedPreferences("hive_session", MODE_PRIVATE);
        String address = prefs.getString("address", null);
        if (address == null) {
            feedRepository = new FakeFeedRepository();
        } else {
            client = new TcpHiveClient(address);
            feedRepository = new NetworkFeedRepository(client);
        }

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
