package com.example.hive.data;

import com.example.hive.protocol.model.FeedPost;

import java.util.ArrayList;
import java.util.List;

/** Règle d'affichage du carrousel « Épinglé », issue de la PR contract. */
public final class FeedLimit {

    /** Plafond défini dans protocol.md §5.4 et Protocol.FEED_PINNED_LIMIT. */
    public static final int PINNED_LIMIT = 5;

    private FeedLimit() { }

    /** Renvoie au plus {@link #PINNED_LIMIT} publications épinglées, dans leur ordre d'origine. */
    public static List<FeedPost> capPinned(List<FeedPost> posts) {
        List<FeedPost> capped = new ArrayList<>();
        for (FeedPost post : posts) {
            if (capped.size() == PINNED_LIMIT) {
                break;
            }
            if (post.isPinned()) {
                capped.add(post);
            }
        }
        return capped;
    }
}
