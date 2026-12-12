package com.example.hive.data.contract;

import android.os.Handler;
import android.os.Looper;

import com.example.hive.protocol.Frame;
import com.example.hive.protocol.FrameCodec;
import com.example.hive.protocol.MessageType;
import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolJson;
import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.envelope.RequestEnvelope;
import com.example.hive.protocol.envelope.ResponseEnvelope;
import com.example.hive.protocol.payload.AuthPayloads;
import com.example.hive.protocol.payload.FeedPayloads;
import com.example.hive.protocol.payload.FilePayloads;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Client TCP conforme à protocol.md, utilisant les classes du module protocol. */
public final class TcpHiveClient implements HiveClient {

    private static final String DISCOVER_QUERY = "HIVE_DISCOVER";
    private static final String DISCOVER_PREFIX = "HIVE_SERVER:";

    private final String address;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Map<Integer, DownloadSession> downloads = new ConcurrentHashMap<>();
    private final Map<Integer, List<byte[]>> earlyChunks = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();

    private Socket socket;
    private DataInputStream in;
    private DataOutputStream out;
    private volatile boolean connected;
    private volatile boolean closed;
    private volatile String sessionToken;
    private volatile long lastSeq;
    private volatile Runnable sessionExpiredListener;

    /** Client sans adresse : sert uniquement à la decouverte UDP. */
    public TcpHiveClient() {
        this(null);
    }

    /** Client connecte à "hôte:port". */
    public TcpHiveClient(String address) {
        this.address = address;
    }

    /** Jeton de session rejoue automatiquement sur chaque nouvelle connexion TCP. */
    public void setSession(String token, long lastSeq) {
        this.sessionToken = token;
        this.lastSeq = lastSeq;
    }

    /** Notifie sur le thread principal quand le jeton stocke n'est plus valide. */
    public void setSessionExpiredListener(Runnable listener) {
        this.sessionExpiredListener = listener;
    }

    /** Telecharge un fichier du serveur (image d'article) via FILE_DOWNLOAD_INIT + FILE_CHUNK. */
    public void downloadFile(long fileId, File target, ResultCallback<File> callback) {
        executor.execute(() -> {
            try {
                ensureConnected();
                FilePayloads.DownloadInitResponse init = awaitRequest(
                        MessageType.FILE_DOWNLOAD_INIT,
                        new FilePayloads.DownloadInitRequest(fileId, 0),
                        FilePayloads.DownloadInitResponse.class);
                DownloadSession session = new DownloadSession(init.chunkCount, target, callback);
                synchronized (downloads) {
                    downloads.put(init.transferId, session);
                    List<byte[]> buffered = earlyChunks.remove(init.transferId);
                    if (buffered != null) {
                        for (byte[] chunk : buffered) {
                            acceptChunk(session, chunk);
                        }
                    }
                }
            } catch (Exception e) {
                fail(callback, e);
            }
        });
    }

    private static final class DownloadSession {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final int chunkCount;
        final File target;
        final ResultCallback<File> callback;
        int received;

        DownloadSession(int chunkCount, File target, ResultCallback<File> callback) {
            this.chunkCount = chunkCount;
            this.target = target;
            this.callback = callback;
        }
    }

    private void acceptChunk(DownloadSession session, byte[] data) {
        session.bytes.write(data, 0, data.length);
        session.received++;
        if (session.received < session.chunkCount) {
            return;
        }
        try (FileOutputStream out = new FileOutputStream(session.target)) {
            session.bytes.writeTo(out);
            File result = session.target;
            main.post(() -> session.callback.onSuccess(result));
        } catch (IOException e) {
            main.post(() -> session.callback.onError(
                    new ErrorPayload("INTERNAL", e.getMessage())));
        }
    }

    @Override
    public void discoverServer(ResultCallback<String> callback) {
        executor.execute(() -> {
            try (DatagramSocket udp = new DatagramSocket()) {
                udp.setBroadcast(true);
                udp.setSoTimeout(2000);
                byte[] query = DISCOVER_QUERY.getBytes(StandardCharsets.UTF_8);
                DatagramPacket request = new DatagramPacket(query, query.length,
                        InetAddress.getByName("255.255.255.255"),
                        ProtocolConstants.DEFAULT_DISCOVERY_PORT);
                udp.send(request);
                byte[] buf = new byte[256];
                DatagramPacket reply = new DatagramPacket(buf, buf.length);
                udp.receive(reply);
                String text = new String(reply.getData(), 0, reply.getLength(),
                        StandardCharsets.UTF_8).trim();
                if (!text.startsWith(DISCOVER_PREFIX)) {
                    throw new IOException("Reponse de decouverte invalide : " + text);
                }
                String[] parts = text.split(":");
                String host = reply.getAddress().getHostAddress();
                String found = host + ":" + parts[1];
                main.post(() -> callback.onSuccess(found));
            } catch (Exception e) {
                fail(callback, e);
            }
        });
    }

    @Override
    public void hello(ResultCallback<AuthPayloads.HelloResponse> callback) {
        request(MessageType.HELLO, new AuthPayloads.HelloRequest(
                ProtocolConstants.PROTOCOL_VERSION, "0.1.0", "android"),
                AuthPayloads.HelloResponse.class, callback);
    }

    @Override
    public void lookup(String matricule,
                       ResultCallback<AuthPayloads.LookupResponse> callback) {
        request(MessageType.USER_LOOKUP, new AuthPayloads.LookupRequest(matricule),
                AuthPayloads.LookupResponse.class, callback);
    }

    @Override
    public void login(String matricule, String password,
                      ResultCallback<AuthPayloads.AuthResponse> callback) {
        request(MessageType.AUTH_LOGIN, new AuthPayloads.LoginRequest(matricule, password),
                AuthPayloads.AuthResponse.class, callback);
    }

    @Override
    public void activate(String matricule, String newPassword,
                         ResultCallback<AuthPayloads.AuthResponse> callback) {
        request(MessageType.AUTH_ACTIVATE, new AuthPayloads.ActivateRequest(matricule, newPassword),
                AuthPayloads.AuthResponse.class, callback);
    }

    @Override
    public void resume(String token, long lastSeq,
                       ResultCallback<AuthPayloads.ResumeResponse> callback) {
        request(MessageType.AUTH_RESUME, new AuthPayloads.ResumeRequest(token, lastSeq),
                AuthPayloads.ResumeResponse.class, callback);
    }

    @Override
    public void feedList(String source, ResultCallback<FeedPayloads.FeedListResponse> callback) {
        request(MessageType.FEED_LIST,
                new FeedPayloads.FeedListRequest(null, 20, source),
                FeedPayloads.FeedListResponse.class, callback);
    }

    @Override
    public void close() {
        closed = true;
        connected = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        synchronized (downloads) {
            downloads.clear();
            earlyChunks.clear();
        }
        executor.shutdownNow();
    }

    private <T> void request(String type, Object payload, Class<T> clazz,
                             ResultCallback<T> callback) {
        executor.execute(() -> {
            try {
                ensureConnected();
                String id = "c-" + ids.incrementAndGet();
                Pending p = pendingFor(callback, clazz);
                pending.put(id, p);
                send(RequestEnvelope.of(type, id, payload));
            } catch (Exception e) {
                fail(callback, e);
            }
        });
    }

    private synchronized void ensureConnected() throws IOException, InterruptedException,
            com.example.hive.protocol.ProtocolException {
        if (connected && socket != null && !socket.isClosed()) {
            return;
        }
        if (address == null) {
            throw new IOException("Adresse du serveur inconnue.");
        }
        String[] parts = address.split(":");
        String host = parts[0];
        int port = parts.length > 1 ? Integer.parseInt(parts[1]) : ProtocolConstants.DEFAULT_PORT;
        Socket newSocket = new Socket();
        try {
            newSocket.connect(new java.net.InetSocketAddress(host, port), 5000);
            newSocket.setTcpNoDelay(true);
            socket = newSocket;
            in = new DataInputStream(socket.getInputStream());
            out = new DataOutputStream(socket.getOutputStream());
            Thread reader = new Thread(this::readLoop, "hive-reader");
            reader.setDaemon(true);
            reader.start();

            ErrorPayload helloError = awaitAck("c-hello", RequestEnvelope.of(
                    MessageType.HELLO, "c-hello", new AuthPayloads.HelloRequest(
                            ProtocolConstants.PROTOCOL_VERSION, "0.1.0", "android")));
            if (helloError != null) {
                throw new IOException(helloError.getMessage());
            }
            if (sessionToken != null) {
                ErrorPayload resumeError = awaitAck("c-resume", RequestEnvelope.of(
                        MessageType.AUTH_RESUME, "c-resume",
                        new AuthPayloads.ResumeRequest(sessionToken, lastSeq)));
                if (resumeError != null) {
                    if ("TOKEN_INVALID".equals(resumeError.getCode())) {
                        sessionToken = null;
                        Runnable listener = sessionExpiredListener;
                        if (listener != null) {
                            main.post(listener);
                        }
                    }
                    throw new IOException(resumeError.getCode() + " : "
                            + resumeError.getMessage());
                }
            }
            connected = true;
        } catch (IOException | InterruptedException | com.example.hive.protocol.ProtocolException e) {
            connected = false;
            socket = null;
            in = null;
            out = null;
            try {
                newSocket.close();
            } catch (IOException ignored) {
            }
            throw e;
        }
    }

    /** Envoie une requête de handshake et attend son accuse ou son erreur. */
    private ErrorPayload awaitAck(String id, RequestEnvelope envelope)
            throws IOException, InterruptedException, com.example.hive.protocol.ProtocolException {
        CountDownLatch latch = new CountDownLatch(1);
        final ErrorPayload[] error = new ErrorPayload[1];
        pending.put(id, new Pending() {
            @Override public void deliver(ResponseEnvelope env) { latch.countDown(); }
            @Override public void fail(ErrorPayload e) { error[0] = e; latch.countDown(); }
        });
        try {
            send(envelope);
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IOException("Le serveur n'a pas repondu à " + envelope.getType() + ".");
            }
            return error[0];
        } finally {
            pending.remove(id);
        }
    }

    /** Requete synchrone utilisée pour le handshake de telechargement. */
    private <T> T awaitRequest(String type, Object payload, Class<T> clazz)
            throws IOException, InterruptedException, com.example.hive.protocol.ProtocolException {
        String id = "c-" + ids.incrementAndGet();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> value = new AtomicReference<>();
        final ErrorPayload[] error = new ErrorPayload[1];
        pending.put(id, new Pending() {
            @Override public void deliver(ResponseEnvelope env) {
                try {
                    value.set(ProtocolJson.fromJsonElement(env.getPayload(), clazz));
                } catch (Exception e) {
                    error[0] = new ErrorPayload("INTERNAL", e.getMessage());
                }
                latch.countDown();
            }
            @Override public void fail(ErrorPayload e) {
                error[0] = e;
                latch.countDown();
            }
        });
        try {
            send(RequestEnvelope.of(type, id, payload));
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IOException("Le serveur n'a pas repondu à " + type + ".");
            }
            if (error[0] != null) {
                throw new IOException(error[0].getCode() + " : " + error[0].getMessage());
            }
            return value.get();
        } finally {
            pending.remove(id);
        }
    }

    private synchronized void send(RequestEnvelope envelope) throws IOException,
            com.example.hive.protocol.ProtocolException {
        if (out == null) {
            throw new IOException("Connexion non etablie.");
        }
        FrameCodec.writeFrame(out, Frame.json(ProtocolJson.toJson(envelope)));
    }

    private void readLoop() {
        try {
            while (!closed) {
                Frame frame = FrameCodec.readFrame(in);
                if (frame == null) {
                    break;
                }
                if (frame.getType() == com.example.hive.protocol.FrameType.PING) {
                    synchronized (this) {
                        FrameCodec.writeFrame(out, Frame.pong());
                    }
                    continue;
                }
                if (frame.getType() == com.example.hive.protocol.FrameType.FILE_CHUNK) {
                    int transferId = frame.getTransferId();
                    byte[] chunk = frame.getPayload();
                    synchronized (downloads) {
                        DownloadSession session = downloads.get(transferId);
                        if (session == null) {
                            List<byte[]> buffered = earlyChunks.computeIfAbsent(
                                    transferId, key -> new ArrayList<>());
                            if (buffered.size() < 64) {
                                buffered.add(chunk);
                            }
                        } else {
                            acceptChunk(session, chunk);
                        }
                    }
                    continue;
                }
                if (frame.getType() != com.example.hive.protocol.FrameType.JSON) {
                    continue;
                }
                ResponseEnvelope env = ProtocolJson.fromJson(
                        frame.getJsonText(), ResponseEnvelope.class);
                if (env.getReplyTo() == null) {
                    continue; // evenement serveur : ignore pour l'instant
                }
                Pending p = pending.remove(env.getReplyTo());
                if (p != null) {
                    if (env.isOk()) {
                        p.deliver(env);
                    } else {
                        p.fail(env.getError());
                    }
                }
            }
        } catch (Exception e) {
            ErrorPayload error = new ErrorPayload("INTERNAL",
                    "Connexion perdue : " + e.getMessage());
            for (Pending p : pending.values()) {
                p.fail(error);
            }
            pending.clear();
            connected = false;
        }
    }

    private <T> Pending pendingFor(ResultCallback<T> callback, Class<T> clazz) {
        return new Pending() {
            @Override public void deliver(ResponseEnvelope env) {
                try {
                    T value = ProtocolJson.fromJsonElement(env.getPayload(), clazz);
                    main.post(() -> callback.onSuccess(value));
                } catch (Exception e) {
                    main.post(() -> callback.onError(
                            new ErrorPayload("INTERNAL", e.getMessage())));
                }
            }
            @Override public void fail(ErrorPayload error) {
                main.post(() -> callback.onError(error));
            }
        };
    }

    private void fail(ResultCallback<?> callback, Exception e) {
        ErrorPayload error = new ErrorPayload("INTERNAL", e.getMessage());
        main.post(() -> callback.onError(error));
    }

    private interface Pending {
        void deliver(ResponseEnvelope env);
        void fail(ErrorPayload error);
    }
}
