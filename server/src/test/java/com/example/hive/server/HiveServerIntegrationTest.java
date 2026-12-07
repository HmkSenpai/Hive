package com.example.hive.server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.hive.protocol.ErrorCode;
import com.example.hive.protocol.Frame;
import com.example.hive.protocol.FrameCodec;
import com.example.hive.protocol.FrameType;
import com.example.hive.protocol.MessageType;
import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolJson;
import com.example.hive.protocol.envelope.EventEnvelope;
import com.example.hive.protocol.envelope.RequestEnvelope;
import com.example.hive.protocol.envelope.ResponseEnvelope;
import com.example.hive.protocol.model.FeedTarget;
import com.example.hive.protocol.model.Group;
import com.example.hive.protocol.model.MessageKind;
import com.example.hive.protocol.model.Role;
import com.example.hive.protocol.model.User;
import com.example.hive.protocol.payload.AuthPayloads;
import com.example.hive.protocol.payload.EventPayloads;
import com.example.hive.protocol.payload.FeedPayloads;
import com.example.hive.protocol.payload.FilePayloads;
import com.example.hive.protocol.payload.GroupPayloads;
import com.example.hive.protocol.payload.MessagePayloads;
import com.example.hive.protocol.payload.SyncPayloads;
import com.example.hive.server.config.ServerConfig;
import com.example.hive.server.db.StudentCsvImporter;
import com.example.hive.server.net.HiveServer;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HiveServerIntegrationTest {

    @TempDir
    Path tempDir;

    private HiveServer server;
    private int port;

    @BeforeEach
    void setUp() throws Exception {
        ServerConfig config = ServerConfig.defaults();
        config.setTcpPort(0);
        config.setDiscoveryPort(0);
        config.setDbPath(tempDir.resolve("hive.db"));
        config.setStorageDir(tempDir.resolve("storage"));
        config.setChunkSize(16);
        config.setMaxFileSize(1024);
        config.setMaxLoginAttempts(3);

        server = new HiveServer(config);
        new StudentCsvImporter(server.getDatabase()).importLines(List.of(
                "matricule,nom,prenom,filiere,niveau,salle",
                "21A001,NGONO,Marie,ITT,L2,ITT2-IR",
                "21A002,KAMGA,Paul,ITT,L2,ITT2-IR"));
        server.getAuthRepo().createStaffUser("ADM001", "ADMIN", "Chef", Role.ADMIN, "secret123");
        server.start();
        port = server.getPort();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close();
        }
    }

    @Test
    void fullAuthMessagingResyncAndGroupWorkflow() throws Exception {
        try (TestClient marie = new TestClient("127.0.0.1", port);
             TestClient paul = new TestClient("127.0.0.1", port)) {

            ResponseEnvelope badFirst = marie.request(
                    MessageType.AUTH_LOGIN, "r1", new AuthPayloads.LoginRequest("21A001", "pass123"));
            assertFalse(badFirst.isOk());
            assertEquals(ErrorCode.BAD_REQUEST, badFirst.getError().getCode());

            ResponseEnvelope hello = marie.hello("dev-marie");
            assertTrue(hello.isOk());
            assertTrue(paul.hello("dev-paul").isOk());

            ResponseEnvelope needAct = marie.request(
                    MessageType.AUTH_LOGIN, "r2", new AuthPayloads.LoginRequest("21A001", "pass123"));
            assertFalse(needAct.isOk());
            assertEquals(ErrorCode.ACTIVATION_REQUIRED, needAct.getError().getCode());

            ResponseEnvelope act = marie.request(
                    MessageType.AUTH_ACTIVATE, "r3", new AuthPayloads.ActivateRequest("21A001", "pass123"));
            assertTrue(act.isOk());
            AuthPayloads.AuthResponse marieAuth = ProtocolJson.fromJsonElement(
                    act.getPayload(), AuthPayloads.AuthResponse.class);
            assertNotNull(marieAuth.token);

            assertTrue(paul.request(
                    MessageType.AUTH_ACTIVATE, "p1", new AuthPayloads.ActivateRequest("21A002", "paul123")).isOk());

            ResponseEnvelope groupsResp = marie.request(MessageType.GROUP_LIST, "r4", new JsonObject());
            assertTrue(groupsResp.isOk());
            GroupPayloads.GroupListResponse gl = ProtocolJson.fromJsonElement(
                    groupsResp.getPayload(), GroupPayloads.GroupListResponse.class);
            assertEquals(1, gl.groups.size());
            Group room = gl.groups.get(0);
            assertEquals("ITT2-IR", room.getName());

            ResponseEnvelope leaveRoom = marie.request(
                    MessageType.GROUP_LEAVE, "r5", new GroupPayloads.GroupIdRequest(room.getId()));
            assertFalse(leaveRoom.isOk());
            assertEquals(ErrorCode.FORBIDDEN, leaveRoom.getError().getCode());

            ResponseEnvelope send1 = marie.request(
                    MessageType.MESSAGE_SEND,
                    "r6",
                    new MessagePayloads.SendMessageRequest(
                            "c-1042", room.getId(), MessageKind.TEXT, "Cours à 10h en B2", null));
            assertTrue(send1.isOk());
            MessagePayloads.SendMessageResponse msgRes1 = ProtocolJson.fromJsonElement(
                    send1.getPayload(), MessagePayloads.SendMessageResponse.class);

            // Idempotence avec le même clientId
            ResponseEnvelope sendDup = marie.request(
                    MessageType.MESSAGE_SEND,
                    "r7",
                    new MessagePayloads.SendMessageRequest(
                            "c-1042", room.getId(), MessageKind.TEXT, "Cours à 10h en B2", null));
            assertTrue(sendDup.isOk());
            MessagePayloads.SendMessageResponse msgRes2 = ProtocolJson.fromJsonElement(
                    sendDup.getPayload(), MessagePayloads.SendMessageResponse.class);
            assertEquals(msgRes1.message.getId(), msgRes2.message.getId());

            // Paul reçoit EVT_MESSAGE en temps réel
            EventEnvelope evt = paul.awaitEvent(MessageType.EVT_MESSAGE);
            EventPayloads.MessageEvent evtPayload = ProtocolJson.fromJsonElement(
                    evt.getPayload(), EventPayloads.MessageEvent.class);
            assertEquals("Cours à 10h en B2", evtPayload.message.getBody());

            // Paul lit le message puis déconnecte ; Marie envoie un second message pendant son absence
            paul.request(MessageType.MESSAGE_READ, "p2",
                    new MessagePayloads.ReadRequest(room.getId(), msgRes1.message.getId()));
            EventEnvelope readEvt = marie.awaitEvent(MessageType.EVT_READ);
            assertNotNull(readEvt);

            long paulSeqBeforeDisconnect = evt.getSeq();
            ResponseEnvelope paulLogin = paul.request(
                    MessageType.AUTH_LOGIN, "p3", new AuthPayloads.LoginRequest("21A002", "paul123"));
            assertTrue(paulLogin.isOk());
            String paulToken = ProtocolJson.fromJsonElement(
                    paulLogin.getPayload(), AuthPayloads.AuthResponse.class).token;
            paul.close();

            marie.request(
                    MessageType.MESSAGE_SEND,
                    "r8",
                    new MessagePayloads.SendMessageRequest(
                            "c-1043", room.getId(), MessageKind.TEXT, "Message hors ligne", null));

            try (TestClient paulReconnected = new TestClient("127.0.0.1", port)) {
                assertTrue(paulReconnected.hello("dev-paul-2").isOk());
                ResponseEnvelope resume = paulReconnected.request(
                        MessageType.AUTH_RESUME,
                        "p4",
                        new AuthPayloads.ResumeRequest(paulToken, paulSeqBeforeDisconnect));
                assertTrue(resume.isOk());
                AuthPayloads.ResumeResponse rr = ProtocolJson.fromJsonElement(
                        resume.getPayload(), AuthPayloads.ResumeResponse.class);
                assertEquals(1, rr.missed.size());
                assertEquals(MessageType.EVT_MESSAGE, rr.missed.get(0).getType());

                ResponseEnvelope sync = paulReconnected.request(
                        MessageType.SYNC, "p5", new SyncPayloads.SyncRequest(paulSeqBeforeDisconnect));
                assertTrue(sync.isOk());
                SyncPayloads.SyncResponse sr = ProtocolJson.fromJsonElement(
                        sync.getPayload(), SyncPayloads.SyncResponse.class);
                assertTrue(sr.complete);
                assertEquals(1, sr.events.size());
            }

            // Reconnexion depuis un autre client expulse la session précédente de Marie
            try (TestClient marie2 = new TestClient("127.0.0.1", port)) {
                assertTrue(marie2.hello("dev-marie-2").isOk());
                assertTrue(marie2.request(
                        MessageType.AUTH_LOGIN, "r9", new AuthPayloads.LoginRequest("21A001", "pass123")).isOk());
                EventEnvelope forced = marie.awaitEvent(MessageType.EVT_FORCE_LOGOUT);
                assertEquals("SESSION_REPLACED", ProtocolJson.fromJsonElement(
                        forced.getPayload(), EventPayloads.ForceLogoutEvent.class).reason);
            }
        }
    }

    @Test
    void feedPermissionsAndFileUploadResumeDownload() throws Exception {
        try (TestClient student = new TestClient("127.0.0.1", port);
             TestClient admin = new TestClient("127.0.0.1", port)) {

            assertTrue(student.hello("s1").isOk());
            assertTrue(student.request(
                    MessageType.AUTH_ACTIVATE, "sa", new AuthPayloads.ActivateRequest("21A001", "pass123")).isOk());

            assertTrue(admin.hello("a1").isOk());
            assertTrue(admin.request(
                    MessageType.AUTH_LOGIN, "al", new AuthPayloads.LoginRequest("ADM001", "secret123")).isOk());

            // Un étudiant ne peut pas publier d'annonce
            FeedPayloads.FeedPublishRequest forbiddenPub = new FeedPayloads.FeedPublishRequest();
            forbiddenPub.title = "Fausse alerte";
            forbiddenPub.body = "Test";
            forbiddenPub.target = FeedTarget.all();
            ResponseEnvelope forbiddenResp = student.request(MessageType.FEED_PUBLISH, "sf1", forbiddenPub);
            assertFalse(forbiddenResp.isOk());
            assertEquals(ErrorCode.FORBIDDEN, forbiddenResp.getError().getCode());

            // L'administration publie une annonce -> reçue par l'étudiant
            FeedPayloads.FeedPublishRequest pub = new FeedPayloads.FeedPublishRequest();
            pub.title = "Rentrée";
            pub.body = "Bienvenue à tous";
            pub.target = FeedTarget.all();
            pub.urgent = true;
            ResponseEnvelope pubResp = admin.request(MessageType.FEED_PUBLISH, "ap1", pub);
            assertTrue(pubResp.isOk());
            EventEnvelope feedEvt = student.awaitEvent(MessageType.EVT_FEED_POST);
            assertNotNull(feedEvt);

            // Sécurité fichiers : .exe refusé et taille > maxFileSize refusée
            ResponseEnvelope badExt = student.request(
                    MessageType.FILE_UPLOAD_INIT,
                    "fu0",
                    new FilePayloads.UploadInitRequest("virus.exe", "application/octet-stream", 100L, null));
            assertFalse(badExt.isOk());
            assertEquals(ErrorCode.FILE_TYPE_REJECTED, badExt.getError().getCode());

            ResponseEnvelope tooLarge = student.request(
                    MessageType.FILE_UPLOAD_INIT,
                    "fu1",
                    new FilePayloads.UploadInitRequest("gros.pdf", "application/pdf", 5000L, null));
            assertFalse(tooLarge.isOk());
            assertEquals(ErrorCode.FILE_TOO_LARGE, tooLarge.getError().getCode());

            // Upload avec reprise après coupure
            byte[] fileBytes = "Contenu de test pour transfert avec reprise TCP!".getBytes(StandardCharsets.UTF_8);
            ResponseEnvelope init = student.request(
                    MessageType.FILE_UPLOAD_INIT,
                    "fu2",
                    new FilePayloads.UploadInitRequest("note.txt", "text/plain", fileBytes.length, null));
            assertTrue(init.isOk());
            FilePayloads.UploadInitResponse initRes = ProtocolJson.fromJsonElement(
                    init.getPayload(), FilePayloads.UploadInitResponse.class);
            int chunkSize = initRes.chunkSize;
            int totalChunks = (fileBytes.length + chunkSize - 1) / chunkSize;

            // Envoi du premier morceau uniquement, puis reconnexion
            student.sendChunk(initRes.transferId, 0, Arrays.copyOfRange(fileBytes, 0, chunkSize));
            ResponseEnvelope status = student.request(
                    MessageType.FILE_UPLOAD_STATUS,
                    "fu3",
                    new FilePayloads.UploadStatusRequest(initRes.transferId));
            assertTrue(status.isOk());
            int nextIndex = ProtocolJson.fromJsonElement(
                    status.getPayload(), FilePayloads.UploadStatusResponse.class).nextIndex;
            assertEquals(1, nextIndex);

            for (int i = nextIndex; i < totalChunks; i++) {
                int start = i * chunkSize;
                int end = Math.min(fileBytes.length, start + chunkSize);
                student.sendChunk(initRes.transferId, i, Arrays.copyOfRange(fileBytes, start, end));
            }
            ResponseEnvelope end = student.request(
                    MessageType.FILE_UPLOAD_END,
                    "fu4",
                    new FilePayloads.UploadEndRequest(initRes.transferId, totalChunks));
            assertTrue(end.isOk());
            long fileId = ProtocolJson.fromJsonElement(
                    end.getPayload(), FilePayloads.UploadEndResponse.class).fileId;

            // Téléchargement du fichier par l'admin
            ResponseEnvelope dlInit = admin.request(
                    MessageType.FILE_DOWNLOAD_INIT,
                    "fd1",
                    new FilePayloads.DownloadInitRequest(fileId, 0));
            assertTrue(dlInit.isOk());
            FilePayloads.DownloadInitResponse dlRes = ProtocolJson.fromJsonElement(
                    dlInit.getPayload(), FilePayloads.DownloadInitResponse.class);

            ByteArrayOutputStream downloaded = new ByteArrayOutputStream();
            for (int i = 0; i < dlRes.chunkCount; i++) {
                Frame chunk = admin.awaitChunk();
                assertEquals(dlRes.transferId, chunk.getTransferId());
                assertEquals(i, chunk.getChunkIndex());
                downloaded.write(chunk.getPayload());
            }
            EventEnvelope doneEvt = admin.awaitEvent(MessageType.EVT_FILE_DONE);
            assertEquals(dlRes.transferId, ProtocolJson.fromJsonElement(
                    doneEvt.getPayload(), EventPayloads.FileDoneEvent.class).transferId);
            assertArrayEquals(fileBytes, downloaded.toByteArray());
        }
    }

    /**
     * Petit client TCP de test utilisant le même codec que l'application.
     */
    private static final class TestClient implements AutoCloseable {
        private final Socket socket;
        private final OutputStream out;
        private final BlockingQueue<ResponseEnvelope> responses = new LinkedBlockingQueue<>();
        private final BlockingQueue<EventEnvelope> events = new LinkedBlockingQueue<>();
        private final BlockingQueue<Frame> chunks = new LinkedBlockingQueue<>();

        TestClient(String host, int port) throws Exception {
            this.socket = new Socket(host, port);
            this.out = socket.getOutputStream();
            InputStream in = socket.getInputStream();
            Thread reader = new Thread(() -> {
                try {
                    while (true) {
                        Frame frame = FrameCodec.readFrame(in);
                        if (frame == null) {
                            break;
                        }
                        if (frame.getType() == FrameType.FILE_CHUNK) {
                            chunks.add(frame);
                        } else if (frame.getType() == FrameType.JSON) {
                            JsonObject obj = ProtocolJson.parseObject(frame.getJsonText());
                            if (obj.has("ok")) {
                                responses.add(ProtocolJson.fromJsonElement(obj, ResponseEnvelope.class));
                            } else if (obj.has("seq")) {
                                events.add(ProtocolJson.fromJsonElement(obj, EventEnvelope.class));
                            }
                        } else if (frame.getType() == FrameType.PING) {
                            FrameCodec.writeFrame(out, Frame.pong());
                        }
                    }
                } catch (Exception ignored) {
                }
            });
            reader.setDaemon(true);
            reader.start();
        }

        ResponseEnvelope hello(String deviceId) throws Exception {
            return request(MessageType.HELLO, "hello",
                    new AuthPayloads.HelloRequest(ProtocolConstants.PROTOCOL_VERSION, "0.1.0", deviceId));
        }

        ResponseEnvelope request(String type, String id, Object payload) throws Exception {
            FrameCodec.writeFrame(out, Frame.json(ProtocolJson.toJson(RequestEnvelope.of(type, id, payload))));
            ResponseEnvelope resp = responses.poll(5, TimeUnit.SECONDS);
            assertNotNull(resp, "Timeout attente réponse pour " + type);
            return resp;
        }

        void sendChunk(int transferId, int index, byte[] data) throws Exception {
            FrameCodec.writeFrame(out, Frame.fileChunk(transferId, index, data));
        }

        EventEnvelope awaitEvent(String expectedType) throws Exception {
            long deadline = System.currentTimeMillis() + 5_000;
            while (System.currentTimeMillis() < deadline) {
                EventEnvelope evt = events.poll(500, TimeUnit.MILLISECONDS);
                if (evt != null && expectedType.equals(evt.getType())) {
                    return evt;
                }
            }
            throw new AssertionError("Événement attendu non reçu : " + expectedType);
        }

        Frame awaitChunk() throws Exception {
            Frame chunk = chunks.poll(5, TimeUnit.SECONDS);
            assertNotNull(chunk, "Timeout attente FILE_CHUNK");
            return chunk;
        }

        @Override
        public void close() throws Exception {
            socket.close();
        }
    }
}
