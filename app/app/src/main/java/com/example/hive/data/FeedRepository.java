package com.example.hive.data;

import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.model.FeedPost;

import java.util.List;

/** Source des publications du fil, reseau ou donnees de test. */
public interface FeedRepository {

    /** Charge les publications ; le callback est invoque sur le thread principal. */
    void loadFeed(ResultCallback<List<FeedPost>> callback);
}
