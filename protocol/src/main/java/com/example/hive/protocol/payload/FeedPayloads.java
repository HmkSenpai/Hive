package com.example.hive.protocol.payload;

import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.model.FeedTarget;
import java.util.ArrayList;
import java.util.List;

/**
 * Payloads liés au fil d'actualités et aux annonces.
 */
public final class FeedPayloads {

    private FeedPayloads() {
    }

    public static class FeedListRequest {
        public Long beforeId;
        public Integer limit;
        public String source;

        public FeedListRequest() {
        }

        public FeedListRequest(Long beforeId, Integer limit, String source) {
            this.beforeId = beforeId;
            this.limit = limit;
            this.source = source;
        }
    }

    public static class FeedListResponse {
        public List<FeedPost> posts = new ArrayList<>();
        public boolean hasMore;

        public FeedListResponse() {
        }

        public FeedListResponse(List<FeedPost> posts, boolean hasMore) {
            this.posts = posts != null ? posts : new ArrayList<>();
            this.hasMore = hasMore;
        }
    }

    public static class FeedPublishRequest {
        public String title;
        public String body;
        public FeedTarget target;
        public boolean pinned;
        public boolean urgent;
        public List<Long> attachmentIds = new ArrayList<>();

        public FeedPublishRequest() {
        }
    }

    public static class FeedPostResponse {
        public FeedPost post;

        public FeedPostResponse() {
        }

        public FeedPostResponse(FeedPost post) {
            this.post = post;
        }
    }

    public static class FeedPostIdRequest {
        public long postId;

        public FeedPostIdRequest() {
        }

        public FeedPostIdRequest(long postId) {
            this.postId = postId;
        }
    }
}
