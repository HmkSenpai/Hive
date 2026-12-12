package com.example.hive.ui.article;

import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.hive.R;
import com.example.hive.data.contract.ResultCallback;
import com.example.hive.data.contract.TcpHiveClient;
import com.example.hive.protocol.envelope.ErrorPayload;

import java.io.File;

/** Affiche l'article complet et son illustration, telecharges depuis le serveur Hive. */
public final class ArticleActivity extends AppCompatActivity {

    private TcpHiveClient client;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_article);

        ((TextView) findViewById(R.id.articleTitle)).setText(
                getIntent().getStringExtra("title"));
        ((TextView) findViewById(R.id.articleBody)).setText(
                getIntent().getStringExtra("body"));
        findViewById(R.id.articleBack).setOnClickListener(v -> finish());

        long fileId = getIntent().getLongExtra("fileId", -1L);
        if (fileId > 0) {
            loadImage(fileId);
        }
    }

    private void loadImage(long fileId) {
        SharedPreferences prefs = getSharedPreferences("hive_session", MODE_PRIVATE);
        String address = prefs.getString("address", null);
        String token = prefs.getString("token", null);
        if (address == null || token == null) {
            return;
        }
        client = new TcpHiveClient(address);
        client.setSession(token, prefs.getLong("lastSeq", 0L));
        File target = new File(getCacheDir(), "article-" + fileId + ".img");
        client.downloadFile(fileId, target, new ResultCallback<File>() {
            @Override public void onSuccess(File value) {
                ImageView image = findViewById(R.id.articleImage);
                if (image != null && value.exists()) {
                    image.setImageBitmap(BitmapFactory.decodeFile(value.getAbsolutePath()));
                }
            }
            @Override public void onError(ErrorPayload error) {
                Toast.makeText(ArticleActivity.this,
                        getString(R.string.onb_error, error.getMessage()), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) {
            client.close();
        }
    }
}
