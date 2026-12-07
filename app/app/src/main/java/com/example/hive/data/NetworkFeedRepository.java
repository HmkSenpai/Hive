package com.example.hive.data;

import com.example.hive.data.contract.HiveClient;
import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.payload.FeedPayloads;

import java.util.List;

/** Répository du fil branché sur FEED_LIST du serveur Hive. */
public final class NetworkFeedRepository implements FeedRepository {

    private final HiveClient client;

    public NetworkFeedRepository(HiveClient client) {
        this.client = client;
    }

    @Override
    public void loadFeed(ResultCallback<List<FeedPost>> callback) {
        client.feedList("ALL", new ResultCallback<FeedPayloads.FeedListResponse>() {
            @Override public void onSuccess(FeedPayloads.FeedListResponse value) {
                callback.onSuccess(value.posts);
            }
            @Override public void onError(com.example.hive.protocol.envelope.ErrorPayload error) {
                callback.onError(error);
            }
        });
    }
}
