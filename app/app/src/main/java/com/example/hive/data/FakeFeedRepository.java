package com.example.hive.data;

import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.model.FeedSource;
import com.example.hive.protocol.model.FeedTarget;
import com.example.hive.protocol.model.TargetScope;

import java.util.ArrayList;
import java.util.List;

/** Donnees fictives pour les tests unitaires du fil (jamais de donnees d'etudiant reelles). */
public final class FakeFeedRepository implements FeedRepository {

    @Override
    public void loadFeed(ResultCallback<List<FeedPost>> callback) {
        List<FeedPost> posts = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (int i = 1; i <= 7; i++) {
            FeedPost post = post(55 + i, "Annonce epinglee " + i, "Contenu fictif.",
                    "Administration", true, now - i * 3600_000L);
            posts.add(post);
        }
        for (int i = 1; i <= 6; i++) {
            FeedPost post = post(100 + i, "Article du site " + i, "Contenu fictif collecte.",
                    "Site de l'ecole", false, now - i * 3600_000L);
            post.setSource(FeedSource.SCHOOL_SITE);
            posts.add(post);
        }
        callback.onSuccess(posts);
    }

    private static FeedPost post(long id, String title, String body, String author,
                                 boolean pinned, long publishedAt) {
        FeedPost post = new FeedPost();
        post.setId(id);
        post.setSource(FeedSource.INTERNAL);
        post.setTitle(title);
        post.setBody(body);
        post.setAuthorLabel(author);
        post.setTarget(new FeedTarget(TargetScope.ALL, null));
        post.setPinned(pinned);
        post.setPublishedAt(publishedAt);
        return post;
    }
}
