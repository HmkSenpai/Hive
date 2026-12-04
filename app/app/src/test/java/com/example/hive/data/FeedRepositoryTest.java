package com.example.hive.data;

import com.example.hive.model.FeedPost;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class FeedRepositoryTest {

    @Test
    public void pinnedPostsAreCappedAtFive() {
        List<FeedPost> pinned = new FakeFeedRepository().getPinnedPosts();
        assertEquals(FeedLimit.PINNED_LIMIT, pinned.size());
        for (FeedPost post : pinned) {
            assertEquals("seules les annonces épinglées sont renvoyées", true, post.isPinned());
        }
    }

    @Test
    public void ordinaryPostsAreUnchanged() {
        List<FeedPost> posts = new FakeFeedRepository().getPosts();
        assertEquals(13, posts.size());
        assertFalse(posts.get(7).isPinned());
    }
}
