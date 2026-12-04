package com.example.hive.data;

import com.example.hive.model.FeedPost;

import java.util.List;

/** Source des publications du fil. Permet de remplacer les données fictives par le client TCP. */
public interface FeedRepository {

    /** Publications ordinaires, du plus récent au plus ancien. */
    List<FeedPost> getPosts();

    /** Annonces épinglées, plafonnées à {@link FeedLimit#PINNED_LIMIT}. */
    List<FeedPost> getPinnedPosts();
}
