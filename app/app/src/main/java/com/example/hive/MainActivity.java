package com.example.hive;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.hive.ui.FeedFragment;
import com.example.hive.ui.PlaceholderFragment;

/** Hôte des trois onglets : Actualités, Discussions, Commerce. */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        show(new FeedFragment());
        View.OnClickListener actualites = v -> show(new FeedFragment());
        findViewById(R.id.navActualites).setOnClickListener(actualites);
        findViewById(R.id.navHexButton).setOnClickListener(actualites);
        findViewById(R.id.navDiscussions).setOnClickListener(v -> show(
                PlaceholderFragment.newInstance(getString(R.string.nav_discussions))));
        findViewById(R.id.navCommerce).setOnClickListener(v -> show(
                PlaceholderFragment.newInstance(getString(R.string.nav_commerce))));
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, fragment)
                .commit();
    }
}
