package com.example.hive.protocol;

/**
 * Catalogue des types de messages JSON (requêtes/réponses et événements serveur).
 */
public final class MessageType {

    // Connexion et authentification
    public static final String HELLO = "HELLO";
    public static final String AUTH_LOGIN = "AUTH_LOGIN";
    public static final String AUTH_ACTIVATE = "AUTH_ACTIVATE";
    public static final String AUTH_RESUME = "AUTH_RESUME";
    public static final String AUTH_LOGOUT = "AUTH_LOGOUT";
    public static final String USER_LOOKUP = "USER_LOOKUP";

    // Groupes et utilisateurs
    public static final String GROUP_LIST = "GROUP_LIST";
    public static final String GROUP_CREATE = "GROUP_CREATE";
    public static final String GROUP_MEMBERS = "GROUP_MEMBERS";
    public static final String GROUP_ADD_MEMBER = "GROUP_ADD_MEMBER";
    public static final String GROUP_LEAVE = "GROUP_LEAVE";
    public static final String DIRECT_OPEN = "DIRECT_OPEN";
    public static final String USER_SEARCH = "USER_SEARCH";

    // Messagerie
    public static final String MESSAGE_SEND = "MESSAGE_SEND";
    public static final String MESSAGE_HISTORY = "MESSAGE_HISTORY";
    public static final String MESSAGE_READ = "MESSAGE_READ";

    // Fil d'actualités
    public static final String FEED_LIST = "FEED_LIST";
    public static final String FEED_PUBLISH = "FEED_PUBLISH";
    public static final String FEED_DELETE = "FEED_DELETE";
    public static final String FEED_ACK = "FEED_ACK";

    // Fichiers et vocaux
    public static final String FILE_UPLOAD_INIT = "FILE_UPLOAD_INIT";
    public static final String FILE_UPLOAD_END = "FILE_UPLOAD_END";
    public static final String FILE_UPLOAD_STATUS = "FILE_UPLOAD_STATUS";
    public static final String FILE_DOWNLOAD_INIT = "FILE_DOWNLOAD_INIT";

    // Synchronisation
    public static final String SYNC = "SYNC";

    // Événements serveur
    public static final String EVT_MESSAGE = "EVT_MESSAGE";
    public static final String EVT_GROUP_ADDED = "EVT_GROUP_ADDED";
    public static final String EVT_GROUP_UPDATED = "EVT_GROUP_UPDATED";
    public static final String EVT_GROUP_REMOVED = "EVT_GROUP_REMOVED";
    public static final String EVT_FEED_POST = "EVT_FEED_POST";
    public static final String EVT_FEED_DELETED = "EVT_FEED_DELETED";
    public static final String EVT_READ = "EVT_READ";
    public static final String EVT_FILE_DONE = "EVT_FILE_DONE";
    public static final String EVT_FORCE_LOGOUT = "EVT_FORCE_LOGOUT";

    private MessageType() {
    }
}
