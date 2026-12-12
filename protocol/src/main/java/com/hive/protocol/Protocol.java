package com.hive.protocol;

/** Constantes partagees par l'app et le serveur (voir protocol.md). */
public final class Protocol {
    public static final int VERSION = 1;
    /** Nombre maximal de publications epinglees renvoyees par une reponse FEED_LIST. */
    public static final int FEED_PINNED_LIMIT = 5;

    private Protocol() { }
}
