package com.example.hive.server.net;

import com.example.hive.protocol.ErrorCode;
import com.example.hive.protocol.Frame;
import com.example.hive.protocol.FrameCodec;
import com.example.hive.protocol.FrameType;
import com.example.hive.protocol.ProtocolConstants;
import com.example.hive.protocol.ProtocolException;
import com.example.hive.protocol.ProtocolJson;
import com.example.hive.protocol.envelope.EventEnvelope;
import com.example.hive.protocol.envelope.RequestEnvelope;
import com.example.hive.protocol.envelope.ResponseEnvelope;
import com.example.hive.protocol.model.User;
import com.example.hive.server.file.FileTransferManager;
import com.example.hive.server.handler.RequestDispatcher;
import com.example.hive.server.handler.ServerException;
import com.example.hive.server.util.ServerLogger;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gère une connexion TCP persistante avec file d'envoi asynchrone et keepalive PING/PONG.
 */
public class ClientConnection implements Runnable {

    private static final int OUTBOUND_QUEUE_CAPACITY = 1024;
    private static final int SOCKET_READ_TIMEOUT_MS = 5_000;

    public static final class SessionState {
        public boolean helloDone;
        public String deviceId;
        public User user;
        public Long filiereId;
        public String token;
        public final String remoteIp;

        SessionState(String remoteIp) {
            this.remoteIp = remoteIp;
        }
    }

    private final Socket socket;
    private final RequestDispatcher dispatcher;
    private final SessionManager sessionManager;
    private final FileTransferManager fileTransferManager;
    private final ExecutorService downloadExecutor;
    private final BlockingQueue<Frame> outboundQueue = new LinkedBlockingQueue<>(OUTBOUND_QUEUE_CAPACITY);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final SessionState sessionState;

    private Thread writerThread;

    public ClientConnection(
            Socket socket,
            RequestDispatcher dispatcher,
            SessionManager sessionManager,
            FileTransferManager fileTransferManager,
            ExecutorService downloadExecutor) {
        this.socket = socket;
        this.dispatcher = dispatcher;
        this.sessionManager = sessionManager;
        this.fileTransferManager = fileTransferManager;
        this.downloadExecutor = downloadExecutor;
        this.sessionState = new SessionState(
                socket.getInetAddress() != null ? socket.getInetAddress().getHostAddress() : "unknown");
    }

    @Override
    public void run() {
        try {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(SOCKET_READ_TIMEOUT_MS);
            InputStream in = new BufferedInputStream(socket.getInputStream());
            OutputStream out = new BufferedOutputStream(socket.getOutputStream());

            writerThread = new Thread(() -> writeLoop(out), "hive-writer-" + socket.getPort());
            writerThread.setDaemon(true);
            writerThread.start();

            readLoop(in);
        } catch (IOException e) {
            if (!closed.get()) {
                ServerLogger.warn("TCP", "Erreur connexion " + sessionState.remoteIp + " : " + e.getMessage());
            }
        } finally {
            close();
        }
    }

    private void readLoop(InputStream in) throws IOException {
        long lastActivityMs = System.currentTimeMillis();
        long awaitingPongSinceMs = 0L;

        while (!closed.get()) {
            try {
                Frame frame = FrameCodec.readFrame(in);
                if (frame == null) {
                    break;
                }
                lastActivityMs = System.currentTimeMillis();
                awaitingPongSinceMs = 0L;
                handleFrame(frame);
            } catch (SocketTimeoutException timeout) {
                long now = System.currentTimeMillis();
                if (awaitingPongSinceMs > 0) {
                    if (now - awaitingPongSinceMs >= ProtocolConstants.KEEPALIVE_TIMEOUT_MS) {
                        ServerLogger.warn("TCP", "Timeout PONG pour " + sessionState.remoteIp + ", fermeture.");
                        break;
                    }
                } else if (now - lastActivityMs >= ProtocolConstants.KEEPALIVE_IDLE_MS) {
                    enqueue(Frame.ping());
                    awaitingPongSinceMs = now;
                }
            } catch (ProtocolException pe) {
                ServerLogger.warn("TCP", "Trame invalide reçue de " + sessionState.remoteIp + " : " + pe.getMessage());
                enqueueJsonResponse(ResponseEnvelope.error("UNKNOWN", null, ErrorCode.BAD_REQUEST, pe.getMessage()));
                break;
            }
        }
    }

    private void handleFrame(Frame frame) {
        FrameType type = frame.getType();
        switch (type) {
            case PING:
                enqueue(Frame.pong());
                break;
            case PONG:
                break;
            case JSON:
                handleJsonFrame(frame.getJsonText());
                break;
            case FILE_CHUNK:
                handleFileChunk(frame);
                break;
            default:
                break;
        }
    }

    private void handleJsonFrame(String jsonText) {
        RequestEnvelope request;
        try {
            request = ProtocolJson.fromJson(jsonText, RequestEnvelope.class);
        } catch (ProtocolException e) {
            enqueueJsonResponse(ResponseEnvelope.error("UNKNOWN", null, ErrorCode.BAD_REQUEST, e.getMessage()));
            return;
        }
        if (request == null || request.getType() == null || request.getType().isBlank()) {
            enqueueJsonResponse(ResponseEnvelope.error("UNKNOWN", null, ErrorCode.BAD_REQUEST, "Champ 'type' manquant."));
            return;
        }
        if (request.getV() != ProtocolConstants.PROTOCOL_VERSION) {
            enqueueJsonResponse(ResponseEnvelope.error(
                    request.getType(),
                    request.getId(),
                    ErrorCode.PROTOCOL_UNSUPPORTED,
                    "Version de protocole non prise en charge : " + request.getV()));
            return;
        }

        RequestDispatcher.DispatchResult result = dispatcher.dispatch(this, sessionState, request);
        enqueueJsonResponse(result.response);
        if (result.postSendAction != null) {
            result.postSendAction.run();
        }
    }

    private void handleFileChunk(Frame frame) {
        if (sessionState.user == null) {
            enqueueJsonResponse(ResponseEnvelope.error(
                    "FILE_CHUNK", null, ErrorCode.AUTH_REQUIRED, "Authentification requise."));
            return;
        }
        try {
            fileTransferManager.acceptChunk(
                    sessionState.user.getId(),
                    frame.getTransferId(),
                    frame.getChunkIndex(),
                    frame.getPayload());
        } catch (ServerException se) {
            enqueueJsonResponse(ResponseEnvelope.error("FILE_CHUNK", null, se.getCode(), se.getMessage()));
        } catch (IOException ioe) {
            ServerLogger.error("FILE", "Erreur écriture morceau", ioe);
            enqueueJsonResponse(ResponseEnvelope.error(
                    "FILE_CHUNK", null, ErrorCode.INTERNAL, "Erreur d'écriture du fichier."));
        }
    }

    private void writeLoop(OutputStream out) {
        try {
            while (true) {
                Frame frame = outboundQueue.take();
                if (frame == PoisonFrame.INSTANCE) {
                    break;
                }
                FrameCodec.writeFrame(out, frame);
            }
            // Vide le tampon avant de fermer (ex. EVT_FORCE_LOGOUT).
            out.flush();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // Socket déjà fermé ou pair déconnecté : rien de plus à faire.
        } finally {
            close();
        }
    }

    public void enqueueJsonResponse(ResponseEnvelope response) {
        try {
            enqueue(Frame.json(ProtocolJson.toJson(response)));
        } catch (ProtocolException e) {
            ServerLogger.error("TCP", "Réponse JSON trop grande", e);
        }
    }

    public void sendEvent(EventEnvelope event) {
        try {
            enqueue(Frame.json(ProtocolJson.toJson(event)));
        } catch (ProtocolException e) {
            ServerLogger.error("TCP", "Événement JSON trop grand", e);
        }
    }

    public void sendEventAndClose(EventEnvelope event) {
        sendEvent(event);
        // Le writer vide la file puis ferme la connexion : l'événement est bien délivré.
        outboundQueue.offer(PoisonFrame.INSTANCE);
    }

    public void streamDownload(FileTransferManager.DownloadPlan plan, EventEnvelope doneEvent) {
        downloadExecutor.execute(() -> {
            try {
                for (int idx = plan.fromIndex; idx < plan.chunkCount && !closed.get(); idx++) {
                    byte[] data = fileTransferManager.readChunk(plan.filePath, idx, plan.chunkSize);
                    enqueueBlocking(Frame.fileChunk(plan.transferId, idx, data));
                }
                if (!closed.get()) {
                    enqueueBlocking(Frame.json(ProtocolJson.toJson(doneEvent)));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                ServerLogger.error("FILE", "Erreur lors de l'envoi du fichier transferId=" + plan.transferId, e);
            }
        });
    }

    private void enqueue(Frame frame) {
        if (closed.get()) {
            return;
        }
        if (!outboundQueue.offer(frame)) {
            ServerLogger.warn("TCP", "File d'envoi saturée pour " + sessionState.remoteIp + ", déconnexion.");
            close();
        }
    }

    private void enqueueBlocking(Frame frame) throws InterruptedException {
        if (!closed.get()) {
            outboundQueue.put(frame);
        }
    }

    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        if (sessionState.user != null) {
            sessionManager.unregister(sessionState.user.getId(), this);
        }
        outboundQueue.offer(PoisonFrame.INSTANCE);
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private static final class PoisonFrame {
        static final Frame INSTANCE = Frame.ping();
    }
}
