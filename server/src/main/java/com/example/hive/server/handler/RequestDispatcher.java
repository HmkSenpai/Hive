package com.example.hive.server.handler;

import com.example.hive.protocol.ErrorCode;
import com.example.hive.protocol.MessageType;
import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolException;
import com.example.hive.protocol.ProtocolJson;
import com.example.hive.protocol.envelope.EventEnvelope;
import com.example.hive.protocol.envelope.RequestEnvelope;
import com.example.hive.protocol.envelope.ResponseEnvelope;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.model.FeedTarget;
import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.GroupKind;
import com.example.hive.protocol.model.MessageKind;
import com.example.hive.protocol.model.TargetScope;
import com.example.hive.protocol.model.User;
import com.example.hive.protocol.payload.AuthPayloads;
import com.example.hive.protocol.payload.EventPayloads;
import com.example.hive.protocol.payload.FeedPayloads;
import com.example.hive.protocol.payload.FilePayloads;
import com.example.hive.protocol.payload.GroupPayloads;
import com.example.hive.protocol.payload.MessagePayloads;
import com.example.hive.protocol.payload.SyncPayloads;
import com.example.hive.server.config.ServerConfig;
import com.example.hive.server.db.AuditRepository;
import com.example.hive.server.db.AuthRepository;
import com.example.hive.server.db.EventRepository;
import com.example.hive.server.db.FeedRepository;
import com.example.hive.server.db.GroupRepository;
import com.example.hive.server.db.MessageRepository;
import com.example.hive.server.file.FileTransferManager;
import com.example.hive.server.net.ClientConnection;
import com.example.hive.server.net.LoginRateLimiter;
import com.example.hive.server.net.SessionManager;
import com.example.hive.server.util.ServerLogger;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Routeur central des requêtes JSON reçues par le serveur Hive.
 */
public class RequestDispatcher {

    public static final class DispatchResult {
        public final ResponseEnvelope response;
        public final Runnable postSendAction;

        public DispatchResult(ResponseEnvelope response, Runnable postSendAction) {
            this.response = response;
            this.postSendAction = postSendAction;
        }

        public static DispatchResult of(ResponseEnvelope response) {
            return new DispatchResult(response, null);
        }
    }

    private final ServerConfig config;
    private final AuthRepository authRepo;
    private final GroupRepository groupRepo;
    private final MessageRepository messageRepo;
    private final FeedRepository feedRepo;
    private final EventRepository eventRepo;
    private final AuditRepository auditRepo;
    private final FileTransferManager fileManager;
    private final SessionManager sessionManager;
    private final LoginRateLimiter rateLimiter;

    public RequestDispatcher(
            ServerConfig config,
            AuthRepository authRepo,
            GroupRepository groupRepo,
            MessageRepository messageRepo,
            FeedRepository feedRepo,
            EventRepository eventRepo,
            AuditRepository auditRepo,
            FileTransferManager fileManager,
            SessionManager sessionManager,
            LoginRateLimiter rateLimiter) {
        this.config = config;
        this.authRepo = authRepo;
        this.groupRepo = groupRepo;
        this.messageRepo = messageRepo;
        this.feedRepo = feedRepo;
        this.eventRepo = eventRepo;
        this.auditRepo = auditRepo;
        this.fileManager = fileManager;
        this.sessionManager = sessionManager;
        this.rateLimiter = rateLimiter;
    }

    public DispatchResult dispatch(
            ClientConnection conn,
            ClientConnection.SessionState state,
            RequestEnvelope req) {
        String type = req.getType();
        String id = req.getId();
        JsonObject payload = req.getPayload() != null ? req.getPayload() : new JsonObject();

        try {
            if (MessageType.HELLO.equals(type)) {
                return DispatchResult.of(handleHello(state, id, payload));
            }
            if (!state.helloDone) {
                throw new ServerException(ErrorCode.BAD_REQUEST, "HELLO doit être le premier message.");
            }

            return switch (type) {
                case MessageType.AUTH_LOGIN -> DispatchResult.of(handleLogin(conn, state, id, payload));
                case MessageType.AUTH_ACTIVATE -> DispatchResult.of(handleActivate(conn, state, id, payload));
                case MessageType.AUTH_RESUME -> DispatchResult.of(handleResume(conn, state, id, payload));
                case MessageType.USER_LOOKUP -> DispatchResult.of(handleUserLookup(id, payload));
                case MessageType.AUTH_LOGOUT -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleLogout(conn, state, id));
                }
                case MessageType.GROUP_LIST -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleGroupList(state, id));
                }
                case MessageType.GROUP_CREATE -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleGroupCreate(state, id, payload));
                }
                case MessageType.GROUP_MEMBERS -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleGroupMembers(state, id, payload));
                }
                case MessageType.GROUP_ADD_MEMBER -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleGroupAddMember(state, id, payload));
                }
                case MessageType.GROUP_LEAVE -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleGroupLeave(state, id, payload));
                }
                case MessageType.DIRECT_OPEN -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleDirectOpen(state, id, payload));
                }
                case MessageType.USER_SEARCH -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleUserSearch(id, payload));
                }
                case MessageType.MESSAGE_SEND -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleMessageSend(state, id, payload));
                }
                case MessageType.MESSAGE_HISTORY -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleMessageHistory(state, id, payload));
                }
                case MessageType.MESSAGE_READ -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleMessageRead(state, id, payload));
                }
                case MessageType.FEED_LIST -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFeedList(state, id, payload));
                }
                case MessageType.FEED_PUBLISH -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFeedPublish(state, id, payload));
                }
                case MessageType.FEED_DELETE -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFeedDelete(state, id, payload));
                }
                case MessageType.FEED_ACK -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFeedAck(state, id, payload));
                }
                case MessageType.FILE_UPLOAD_INIT -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFileUploadInit(state, id, payload));
                }
                case MessageType.FILE_UPLOAD_STATUS -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFileUploadStatus(state, id, payload));
                }
                case MessageType.FILE_UPLOAD_END -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleFileUploadEnd(state, id, payload));
                }
                case MessageType.FILE_DOWNLOAD_INIT -> {
                    requireAuth(state);
                    yield handleFileDownloadInit(conn, id, payload);
                }
                case MessageType.SYNC -> {
                    requireAuth(state);
                    yield DispatchResult.of(handleSync(state, id, payload));
                }
                default -> throw new ServerException(ErrorCode.BAD_REQUEST, "Type de message inconnu : " + type);
            };
        } catch (ServerException se) {
            return DispatchResult.of(ResponseEnvelope.error(type, id, se.getCode(), se.getMessage()));
        } catch (ProtocolException pe) {
            return DispatchResult.of(ResponseEnvelope.error(type, id, ErrorCode.BAD_REQUEST, pe.getMessage()));
        } catch (Exception e) {
            ServerLogger.error("DISPATCH", "Erreur interne sur " + type, e);
            return DispatchResult.of(
                    ResponseEnvelope.error(type, id, ErrorCode.INTERNAL, "Erreur interne du serveur."));
        }
    }

    private ResponseEnvelope handleHello(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException {
        AuthPayloads.HelloRequest req = ProtocolJson.fromJsonElement(payload, AuthPayloads.HelloRequest.class);
        if (req == null || req.protocol != ProtocolConstants.PROTOCOL_VERSION) {
            throw new ServerException(ErrorCode.PROTOCOL_UNSUPPORTED, "Version du protocole non prise en charge.");
        }
        state.helloDone = true;
        state.deviceId = req.deviceId;
        return ResponseEnvelope.ok(
                MessageType.HELLO,
                id,
                new AuthPayloads.HelloResponse(
                        config.getServerVersion(),
                        config.getChunkSize(),
                        config.getMaxFileSize(),
                        System.currentTimeMillis()));
    }

    /** Recherche publique et limitée d'un matricule (pas de mot de passe, pas de jeton). */
    private ResponseEnvelope handleUserLookup(String id, JsonObject payload)
            throws ProtocolException, SQLException, ServerException {
        AuthPayloads.LookupRequest req = ProtocolJson.fromJsonElement(
                payload, AuthPayloads.LookupRequest.class);
        if (req == null || isBlank(req.matricule)) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Matricule requis.");
        }
        AuthRepository.LookupResult found = authRepo.lookupPublic(req.matricule.trim());
        AuthPayloads.LookupResponse response = new AuthPayloads.LookupResponse();
        response.found = found.found;
        response.matricule = found.matricule;
        response.nom = found.nom;
        response.prenom = found.prenom;
        response.filiere = found.filiere;
        response.niveau = found.niveau;
        response.salle = found.salle;
        response.activated = found.activated;
        return ResponseEnvelope.ok(MessageType.USER_LOOKUP, id, response);
    }

    private ResponseEnvelope handleLogin(
            ClientConnection conn,
            ClientConnection.SessionState state,
            String id,
            JsonObject payload) throws ProtocolException, ServerException, SQLException {
        AuthPayloads.LoginRequest req = ProtocolJson.fromJsonElement(payload, AuthPayloads.LoginRequest.class);
        if (req == null || isBlank(req.matricule) || isBlank(req.password)) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Matricule et mot de passe requis.");
        }
        String matricule = req.matricule.trim();
        String rateKey = state.remoteIp + ":" + matricule;
        if (rateLimiter.isBlocked(rateKey)) {
            throw new ServerException(ErrorCode.TOO_MANY_ATTEMPTS, "Trop de tentatives, réessayez plus tard.");
        }

        AuthRepository.UserRecord record = authRepo.findByMatricule(matricule);
        if (record == null) {
            rateLimiter.recordFailure(rateKey);
            throw new ServerException(ErrorCode.UNKNOWN_MATRICULE, "Matricule inconnu.");
        }
        if (!record.activated) {
            throw new ServerException(ErrorCode.ACTIVATION_REQUIRED, "Compte non activé.");
        }
        if (!authRepo.verifyPassword(record, req.password)) {
            rateLimiter.recordFailure(rateKey);
            throw new ServerException(ErrorCode.INVALID_CREDENTIALS, "Identifiants invalides.");
        }

        rateLimiter.recordSuccess(rateKey);
        return completeAuth(conn, state, id, MessageType.AUTH_LOGIN, record);
    }

    private ResponseEnvelope handleActivate(
            ClientConnection conn,
            ClientConnection.SessionState state,
            String id,
            JsonObject payload) throws ProtocolException, ServerException, SQLException {
        AuthPayloads.ActivateRequest req = ProtocolJson.fromJsonElement(payload, AuthPayloads.ActivateRequest.class);
        if (req == null || isBlank(req.matricule) || isBlank(req.newPassword)) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Matricule et nouveau mot de passe requis.");
        }
        if (req.newPassword.length() < 4) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Le mot de passe doit contenir au moins 4 caractères.");
        }
        String matricule = req.matricule.trim();
        AuthRepository.UserRecord record = authRepo.findByMatricule(matricule);
        if (record == null) {
            throw new ServerException(ErrorCode.UNKNOWN_MATRICULE, "Matricule inconnu.");
        }
        if (record.activated) {
            throw new ServerException(ErrorCode.FORBIDDEN, "Ce compte est déjà activé.");
        }
        authRepo.activateAccount(record.user.getId(), req.newPassword);
        auditRepo.log(record.user.getId(), "AUTH_ACTIVATE", "matricule=" + matricule);
        AuthRepository.UserRecord updated = authRepo.findById(record.user.getId());
        return completeAuth(conn, state, id, MessageType.AUTH_ACTIVATE, updated);
    }

    private ResponseEnvelope completeAuth(
            ClientConnection conn,
            ClientConnection.SessionState state,
            String id,
            String type,
            AuthRepository.UserRecord record) throws SQLException {
        String token = authRepo.createSession(record.user.getId(), state.deviceId);
        state.user = record.user;
        state.filiereId = record.filiereId;
        state.token = token;
        sessionManager.register(record.user.getId(), conn);
        long lastSeq = eventRepo.getLastSeq(record.user.getId());
        ServerLogger.info("AUTH", "Connexion utilisateur id=" + record.user.getId()
                + " matricule=" + record.user.getMatricule());
        return ResponseEnvelope.ok(type, id, new AuthPayloads.AuthResponse(record.user, token, lastSeq));
    }

    private ResponseEnvelope handleResume(
            ClientConnection conn,
            ClientConnection.SessionState state,
            String id,
            JsonObject payload) throws ProtocolException, ServerException, SQLException {
        AuthPayloads.ResumeRequest req = ProtocolJson.fromJsonElement(payload, AuthPayloads.ResumeRequest.class);
        if (req == null || isBlank(req.token)) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Jeton requis.");
        }
        AuthRepository.UserRecord record = authRepo.findByToken(req.token);
        if (record == null) {
            throw new ServerException(ErrorCode.TOKEN_INVALID, "Jeton expiré ou invalide.");
        }
        state.user = record.user;
        state.filiereId = record.filiereId;
        state.token = req.token;
        sessionManager.register(record.user.getId(), conn);
        EventRepository.SyncResult missed = eventRepo.listEventsSince(
                record.user.getId(), req.lastSeq, config.getSyncMaxEvents());
        return ResponseEnvelope.ok(
                MessageType.AUTH_RESUME,
                id,
                new AuthPayloads.ResumeResponse(record.user, missed.events));
    }

    private ResponseEnvelope handleLogout(
            ClientConnection conn,
            ClientConnection.SessionState state,
            String id) throws SQLException {
        long userId = state.user.getId();
        authRepo.deleteSession(state.token);
        sessionManager.unregister(userId, conn);
        state.user = null;
        state.filiereId = null;
        state.token = null;
        return ResponseEnvelope.ok(MessageType.AUTH_LOGOUT, id, new JsonObject());
    }

    private ResponseEnvelope handleGroupList(ClientConnection.SessionState state, String id) throws SQLException {
        List<Group> groups = groupRepo.listGroupsForUser(state.user.getId());
        return ResponseEnvelope.ok(MessageType.GROUP_LIST, id, new GroupPayloads.GroupListResponse(groups));
    }

    private ResponseEnvelope handleGroupCreate(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        GroupPayloads.GroupCreateRequest req = ProtocolJson.fromJsonElement(
                payload, GroupPayloads.GroupCreateRequest.class);
        if (req == null || isBlank(req.name)) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Nom du groupe requis.");
        }
        Group group;
        try {
            group = groupRepo.createUserGroup(req.name.trim(), state.user.getId(), req.memberIds);
        } catch (IllegalArgumentException e) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Un des membres spécifiés est introuvable.");
        }
        List<Long> members = groupRepo.listMemberIds(group.getId());
        List<Long> others = withoutUser(members, state.user.getId());
        sessionManager.pushEventToUsers(others, MessageType.EVT_GROUP_ADDED, new EventPayloads.GroupEvent(group));
        return ResponseEnvelope.ok(MessageType.GROUP_CREATE, id, new GroupPayloads.GroupResponse(group));
    }

    private ResponseEnvelope handleGroupMembers(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        GroupPayloads.GroupIdRequest req = ProtocolJson.fromJsonElement(payload, GroupPayloads.GroupIdRequest.class);
        if (req == null || req.groupId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "groupId invalide.");
        }
        requireGroupAndMembership(req.groupId, state.user.getId());
        List<User> members = groupRepo.listMembers(req.groupId);
        return ResponseEnvelope.ok(MessageType.GROUP_MEMBERS, id, new GroupPayloads.GroupMembersResponse(members));
    }

    private ResponseEnvelope handleGroupAddMember(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        GroupPayloads.GroupAddMemberRequest req = ProtocolJson.fromJsonElement(
                payload, GroupPayloads.GroupAddMemberRequest.class);
        if (req == null || req.groupId <= 0 || req.userId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "groupId et userId requis.");
        }
        Group group = requireGroupAndMembership(req.groupId, state.user.getId());
        if (group.getKind() == GroupKind.ROOM || group.getKind() == GroupKind.DIRECT) {
            throw new ServerException(ErrorCode.FORBIDDEN, "Impossible d'ajouter un membre à ce type de groupe.");
        }
        if (authRepo.findById(req.userId) == null) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Utilisateur introuvable.");
        }
        boolean alreadyMember = groupRepo.isMember(req.groupId, req.userId);
        Group updated = groupRepo.addMember(req.groupId, req.userId);
        if (!alreadyMember) {
            sessionManager.pushEventToUser(
                    req.userId, MessageType.EVT_GROUP_ADDED, new EventPayloads.GroupEvent(updated));
            List<Long> others = withoutUser(groupRepo.listMemberIds(req.groupId), req.userId);
            sessionManager.pushEventToUsers(
                    others, MessageType.EVT_GROUP_UPDATED, new EventPayloads.GroupEvent(updated));
        }
        return ResponseEnvelope.ok(MessageType.GROUP_ADD_MEMBER, id, new JsonObject());
    }

    private ResponseEnvelope handleGroupLeave(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        GroupPayloads.GroupIdRequest req = ProtocolJson.fromJsonElement(payload, GroupPayloads.GroupIdRequest.class);
        if (req == null || req.groupId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "groupId invalide.");
        }
        Group group = requireGroupAndMembership(req.groupId, state.user.getId());
        if (group.getKind() == GroupKind.ROOM) {
            throw new ServerException(ErrorCode.FORBIDDEN, "Impossible de quitter un groupe de salle.");
        }
        Group updated = groupRepo.removeMember(req.groupId, state.user.getId());
        sessionManager.pushEventToUser(
                state.user.getId(),
                MessageType.EVT_GROUP_REMOVED,
                new EventPayloads.GroupRemovedEvent(req.groupId));
        sessionManager.pushEventToUsers(
                groupRepo.listMemberIds(req.groupId),
                MessageType.EVT_GROUP_UPDATED,
                new EventPayloads.GroupEvent(updated));
        return ResponseEnvelope.ok(MessageType.GROUP_LEAVE, id, new JsonObject());
    }

    private ResponseEnvelope handleDirectOpen(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        GroupPayloads.DirectOpenRequest req = ProtocolJson.fromJsonElement(
                payload, GroupPayloads.DirectOpenRequest.class);
        if (req == null || req.userId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "userId invalide.");
        }
        GroupRepository.DirectOpenResult result = groupRepo.openDirect(state.user.getId(), req.userId);
        if (result == null) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Utilisateur introuvable.");
        }
        if (result.created && req.userId != state.user.getId()) {
            sessionManager.pushEventToUser(
                    req.userId, MessageType.EVT_GROUP_ADDED, new EventPayloads.GroupEvent(result.group));
        }
        return ResponseEnvelope.ok(MessageType.DIRECT_OPEN, id, new GroupPayloads.GroupResponse(result.group));
    }

    private ResponseEnvelope handleUserSearch(String id, JsonObject payload)
            throws ProtocolException, SQLException {
        GroupPayloads.UserSearchRequest req = ProtocolJson.fromJsonElement(
                payload, GroupPayloads.UserSearchRequest.class);
        String query = req != null && req.query != null ? req.query : "";
        List<User> users = authRepo.searchUsers(query, 30);
        return ResponseEnvelope.ok(MessageType.USER_SEARCH, id, new GroupPayloads.UserSearchResponse(users));
    }

    private ResponseEnvelope handleMessageSend(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        MessagePayloads.SendMessageRequest req = ProtocolJson.fromJsonElement(
                payload, MessagePayloads.SendMessageRequest.class);
        if (req == null || isBlank(req.clientId) || req.groupId <= 0 || req.kind == null) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "clientId, groupId et kind sont requis.");
        }
        if (req.kind == MessageKind.TEXT && isBlank(req.body)
                && (req.attachmentIds == null || req.attachmentIds.isEmpty())) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Le corps du message est vide.");
        }
        requireGroupAndMembership(req.groupId, state.user.getId());

        MessageRepository.SendResult res;
        try {
            res = messageRepo.createMessageIdempotent(
                    state.user.getId(),
                    req.clientId.trim(),
                    req.groupId,
                    req.kind,
                    req.body != null ? req.body : "",
                    req.attachmentIds);
        } catch (IllegalArgumentException e) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Pièce jointe introuvable.");
        }

        if (res.created) {
            List<Long> recipients = withoutUser(groupRepo.listMemberIds(req.groupId), state.user.getId());
            sessionManager.pushEventToUsers(
                    recipients, MessageType.EVT_MESSAGE, new EventPayloads.MessageEvent(res.message));
        }
        return ResponseEnvelope.ok(
                MessageType.MESSAGE_SEND, id, new MessagePayloads.SendMessageResponse(res.message));
    }

    private ResponseEnvelope handleMessageHistory(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        MessagePayloads.HistoryRequest req = ProtocolJson.fromJsonElement(
                payload, MessagePayloads.HistoryRequest.class);
        if (req == null || req.groupId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "groupId invalide.");
        }
        requireGroupAndMembership(req.groupId, state.user.getId());
        int limit = clampLimit(req.limit, 50, 100);
        MessageRepository.HistoryPage page = messageRepo.listHistory(req.groupId, req.beforeId, limit);
        return ResponseEnvelope.ok(
                MessageType.MESSAGE_HISTORY, id, new MessagePayloads.HistoryResponse(page.messages, page.hasMore));
    }

    private ResponseEnvelope handleMessageRead(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        MessagePayloads.ReadRequest req = ProtocolJson.fromJsonElement(payload, MessagePayloads.ReadRequest.class);
        if (req == null || req.groupId <= 0 || req.upToId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "groupId et upToId requis.");
        }
        requireGroupAndMembership(req.groupId, state.user.getId());
        messageRepo.markRead(req.groupId, state.user.getId(), req.upToId);
        List<Long> others = withoutUser(groupRepo.listMemberIds(req.groupId), state.user.getId());
        sessionManager.pushEventToUsers(
                others,
                MessageType.EVT_READ,
                new EventPayloads.ReadEvent(req.groupId, state.user.getId(), req.upToId));
        return ResponseEnvelope.ok(MessageType.MESSAGE_READ, id, new JsonObject());
    }

    private ResponseEnvelope handleFeedList(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, SQLException {
        FeedPayloads.FeedListRequest req = ProtocolJson.fromJsonElement(
                payload, FeedPayloads.FeedListRequest.class);
        Long beforeId = req != null ? req.beforeId : null;
        int limit = clampLimit(req != null ? req.limit : null, 20, 100);
        String source = req != null && !isBlank(req.source) ? req.source.trim() : "ALL";
        boolean privileged = state.user.getRole().canPublishFeed();
        FeedRepository.FeedPage page = feedRepo.listPosts(
                state.filiereId, state.user.getSalleId(), privileged, beforeId, limit, source);
        return ResponseEnvelope.ok(
                MessageType.FEED_LIST, id, new FeedPayloads.FeedListResponse(page.posts, page.hasMore));
    }

    private ResponseEnvelope handleFeedPublish(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        if (!state.user.getRole().canPublishFeed()) {
            throw new ServerException(ErrorCode.FORBIDDEN, "Rôle insuffisant pour publier une annonce.");
        }
        FeedPayloads.FeedPublishRequest req = ProtocolJson.fromJsonElement(
                payload, FeedPayloads.FeedPublishRequest.class);
        if (req == null || isBlank(req.title) || isBlank(req.body)) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Titre et contenu requis.");
        }
        FeedTarget target = req.target != null && req.target.getScope() != null ? req.target : FeedTarget.all();
        if ((target.getScope() == TargetScope.FILIERE || target.getScope() == TargetScope.SALLE)
                && target.getId() == null) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "target.id requis pour cette portée.");
        }
        String authorLabel = state.user.getPrenom() + " " + state.user.getNom();
        FeedPost post;
        try {
            post = feedRepo.publishInternal(
                    state.user.getId(),
                    authorLabel,
                    req.title.trim(),
                    req.body.trim(),
                    target,
                    req.pinned,
                    req.urgent,
                    req.attachmentIds);
        } catch (IllegalArgumentException e) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Pièce jointe introuvable.");
        }

        List<Long> targetUsers = authRepo.findAllUserIdsByScope(target.getScope().name(), target.getId());
        sessionManager.pushEventToUsers(
                targetUsers, MessageType.EVT_FEED_POST, new EventPayloads.FeedPostEvent(post));
        auditRepo.log(state.user.getId(), "FEED_PUBLISH", "postId=" + post.getId());
        return ResponseEnvelope.ok(MessageType.FEED_PUBLISH, id, new FeedPayloads.FeedPostResponse(post));
    }

    private ResponseEnvelope handleFeedDelete(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        if (!state.user.getRole().canPublishFeed()) {
            throw new ServerException(ErrorCode.FORBIDDEN, "Rôle insuffisant pour supprimer une annonce.");
        }
        FeedPayloads.FeedPostIdRequest req = ProtocolJson.fromJsonElement(
                payload, FeedPayloads.FeedPostIdRequest.class);
        if (req == null || req.postId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "postId invalide.");
        }
        if (!feedRepo.softDelete(req.postId)) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Annonce introuvable.");
        }
        List<Long> allUsers = authRepo.findAllUserIdsByScope("ALL", null);
        sessionManager.pushEventToUsers(
                allUsers, MessageType.EVT_FEED_DELETED, new EventPayloads.FeedDeletedEvent(req.postId));
        auditRepo.log(state.user.getId(), "FEED_DELETE", "postId=" + req.postId);
        return ResponseEnvelope.ok(MessageType.FEED_DELETE, id, new JsonObject());
    }

    private ResponseEnvelope handleFeedAck(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, SQLException {
        FeedPayloads.FeedPostIdRequest req = ProtocolJson.fromJsonElement(
                payload, FeedPayloads.FeedPostIdRequest.class);
        if (req == null || req.postId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "postId invalide.");
        }
        if (!feedRepo.ackPost(req.postId, state.user.getId())) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Annonce introuvable.");
        }
        return ResponseEnvelope.ok(MessageType.FEED_ACK, id, new JsonObject());
    }

    private ResponseEnvelope handleFileUploadInit(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, IOException {
        FilePayloads.UploadInitRequest req = ProtocolJson.fromJsonElement(
                payload, FilePayloads.UploadInitRequest.class);
        if (req == null) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "Payload manquant.");
        }
        int transferId = fileManager.initUpload(
                state.user.getId(), req.name, req.mime, req.size, req.durationMs);
        return ResponseEnvelope.ok(
                MessageType.FILE_UPLOAD_INIT,
                id,
                new FilePayloads.UploadInitResponse(transferId, config.getChunkSize()));
    }

    private ResponseEnvelope handleFileUploadStatus(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException {
        FilePayloads.UploadStatusRequest req = ProtocolJson.fromJsonElement(
                payload, FilePayloads.UploadStatusRequest.class);
        if (req == null || req.transferId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "transferId invalide.");
        }
        int nextIndex = fileManager.getUploadNextIndex(state.user.getId(), req.transferId);
        return ResponseEnvelope.ok(
                MessageType.FILE_UPLOAD_STATUS,
                id,
                new FilePayloads.UploadStatusResponse(nextIndex));
    }

    private ResponseEnvelope handleFileUploadEnd(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, ServerException, IOException, SQLException {
        FilePayloads.UploadEndRequest req = ProtocolJson.fromJsonElement(
                payload, FilePayloads.UploadEndRequest.class);
        if (req == null || req.transferId <= 0 || req.chunkCount <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "transferId et chunkCount invalides.");
        }
        long fileId = fileManager.finishUpload(state.user.getId(), req.transferId, req.chunkCount);
        return ResponseEnvelope.ok(
                MessageType.FILE_UPLOAD_END,
                id,
                new FilePayloads.UploadEndResponse(fileId));
    }

    private DispatchResult handleFileDownloadInit(ClientConnection conn, String id, JsonObject payload)
            throws ProtocolException, ServerException {
        FilePayloads.DownloadInitRequest req = ProtocolJson.fromJsonElement(
                payload, FilePayloads.DownloadInitRequest.class);
        if (req == null || req.fileId <= 0) {
            throw new ServerException(ErrorCode.BAD_REQUEST, "fileId invalide.");
        }
        FileTransferManager.DownloadPlan plan = fileManager.initDownload(req.fileId, req.fromIndex);
        ResponseEnvelope resp = ResponseEnvelope.ok(
                MessageType.FILE_DOWNLOAD_INIT,
                id,
                new FilePayloads.DownloadInitResponse(plan.transferId, plan.size, plan.chunkCount));
        EventEnvelope doneEvent = EventEnvelope.of(
                MessageType.EVT_FILE_DONE, 0L, new EventPayloads.FileDoneEvent(plan.transferId));
        return new DispatchResult(resp, () -> conn.streamDownload(plan, doneEvent));
    }

    private ResponseEnvelope handleSync(ClientConnection.SessionState state, String id, JsonObject payload)
            throws ProtocolException, SQLException {
        SyncPayloads.SyncRequest req = ProtocolJson.fromJsonElement(payload, SyncPayloads.SyncRequest.class);
        long lastSeq = req != null ? req.lastSeq : 0L;
        EventRepository.SyncResult res = eventRepo.listEventsSince(
                state.user.getId(), lastSeq, config.getSyncMaxEvents());
        return ResponseEnvelope.ok(MessageType.SYNC, id, new SyncPayloads.SyncResponse(res.events, res.complete));
    }

    private Group requireGroupAndMembership(long groupId, long userId) throws ServerException, SQLException {
        Group group = groupRepo.findById(groupId);
        if (group == null) {
            throw new ServerException(ErrorCode.NOT_FOUND, "Groupe introuvable.");
        }
        if (!groupRepo.isMember(groupId, userId)) {
            throw new ServerException(ErrorCode.NOT_A_MEMBER, "Vous n'appartenez pas à ce groupe.");
        }
        return group;
    }

    private static void requireAuth(ClientConnection.SessionState state) throws ServerException {
        if (state.user == null) {
            throw new ServerException(ErrorCode.AUTH_REQUIRED, "Authentification requise.");
        }
    }

    private static List<Long> withoutUser(List<Long> ids, long excludedUserId) {
        List<Long> out = new ArrayList<>(ids.size());
        for (Long id : ids) {
            if (id != null && id != excludedUserId) {
                out.add(id);
            }
        }
        return out;
    }

    private static int clampLimit(Integer requested, int defaultVal, int maxVal) {
        if (requested == null || requested <= 0) {
            return defaultVal;
        }
        return Math.min(requested, maxVal);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
