package com.example.hive.data;

import com.example.hive.model.FeedPost;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Données fictives pour développer l'UI sans serveur (jamais de données d'étudiants réelles). */
public final class FakeFeedRepository implements FeedRepository {

    private static final long MINUTE = 60_000L;
    private static final long HOUR = 60 * MINUTE;

    private final List<FeedPost> posts;

    public FakeFeedRepository() {
        long now = System.currentTimeMillis();
        this.posts = Collections.unmodifiableList(Arrays.asList(
                pinned(1, "Sortie scolaire",
                        "Rendez-vous à 8 h devant le portail principal. Pensez à votre carte "
                                + "et à l'autorisation signée.", "Administration", now - 60 * MINUTE),
                pinned(2, "Réunion des délégués",
                        "Ordre du jour affiché au tableau d'entrée.", "Conseil des étudiants",
                        now - 3 * HOUR),
                pinned(3, "Emprunt de manuels",
                        "Le secrétariat distribue les manuels cette semaine.", "Administration",
                        now - 5 * HOUR),
                pinned(4, "Atelier réseaux",
                        "Salle B2, mercredi à 10 h.", "Conseil des étudiants", now - 8 * HOUR),
                pinned(5, "Vote des délégués",
                        "Le scrutin est ouvert jusqu'à vendredi.", "Conseil des étudiants",
                        now - 12 * HOUR),
                pinned(6, "Journée portes ouvertes",
                        "Les visiteurs sont attendus au hall principal.", "Administration",
                        now - 24 * HOUR),
                pinned(7, "Collecte de fournitures",
                        "Dépôt des dons au bureau du conseil.", "Conseil des étudiants",
                        now - 26 * HOUR),
                site(8, "Inscriptions au concours d'excellence ouvertes",
                        "Candidatures reçues jusqu'au 30 novembre, avec le bulletin du "
                                + "1er semestre.", now - HOUR),
                site(9, "Bulletins du 1er trimestre",
                        "Les bulletins sont consultables au secrétariat.", now - 6 * HOUR),
                site(10, "Nouveaux ouvrages à la bibliothèque",
                        "Une sélection de romans est arrivée cette semaine.", now - 2 * HOUR),
                site(11, "Conférence sur les réseaux",
                        "Intervention d'un ingénieur jeudi à 14 h en amphithéâtre.", now - 4 * HOUR),
                internal(12, "Changement de salle pour le TD",
                        "Le TD de jeudi aura lieu en B2 au lieu de A11.", "Administration",
                        now - 3 * HOUR),
                internal(13, "Rappel : carte étudiante",
                        "Pensez à présenter votre carte à l'entrée du campus.", "Administration",
                        now - 7 * HOUR)
        ));
    }

    @Override
    public List<FeedPost> getPosts() {
        return posts;
    }

    @Override
    public List<FeedPost> getPinnedPosts() {
        return FeedLimit.capPinned(posts);
    }

    private static FeedPost pinned(long id, String title, String body, String author, long at) {
        return new FeedPost(id, FeedPost.Source.INTERNAL, title, body, author,
                FeedPost.Scope.ALL, true, false, at, null);
    }

    private static FeedPost internal(long id, String title, String body, String author, long at) {
        return new FeedPost(id, FeedPost.Source.INTERNAL, title, body, author,
                FeedPost.Scope.ALL, false, false, at, null);
    }

    private static FeedPost site(long id, String title, String body, long at) {
        return new FeedPost(id, FeedPost.Source.SCHOOL_SITE, title, body, "Site de l'école",
                FeedPost.Scope.ALL, false, false, at, "https://ecole.example/actualites/" + id);
    }
}
