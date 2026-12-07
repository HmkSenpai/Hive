package com.example.hive.data;

import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.model.FeedPost;

import org.junit.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class FeedRepositoryTest {

    @Test
    public void pinnedPostsAreCappedAtFive() {
        AtomicReference<List<FeedPost>> result = new AtomicReference<>();
        new FakeFeedRepository().loadFeed(new ResultCallback<List<FeedPost>>() {
            @Override public void onSuccess(List<FeedPost> value) { result.set(value); }
            @Override public void onError(ErrorPayload error) { }
        });
        List<FeedPost> pinned = FeedLimit.capPinned(result.get());
        assertEquals(FeedLimit.PINNED_LIMIT, pinned.size());
        for (FeedPost post : pinned) {
            assertEquals(true, post.isPinned());
        }
    }

    @Test
    public void ordinaryPostsAreUnchanged() {
        AtomicReference<List<FeedPost>> result = new AtomicReference<>();
        new FakeFeedRepository().loadFeed(new ResultCallback<List<FeedPost>>() {
            @Override public void onSuccess(List<FeedPost> value) { result.set(value); }
            @Override public void onError(ErrorPayload error) { }
        });
        assertEquals(13, result.get().size());
        assertFalse(result.get().get(7).isPinned());
    }
}
