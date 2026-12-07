package com.example.hive.server.net;

import com.example.hive.server.util.ServerLogger;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

/**
 * Répondeur UDP permettant aux téléphones sur le réseau local de découvrir le serveur Hive.
 */
public class UdpDiscoveryResponder implements Runnable, AutoCloseable {

    private static final String DISCOVER_QUERY = "HIVE_DISCOVER";

    private final int discoveryPort;
    private final int tcpPort;
    private final String serverVersion;
    private volatile boolean running = true;
    private DatagramSocket socket;

    public UdpDiscoveryResponder(int discoveryPort, int tcpPort, String serverVersion) {
        this.discoveryPort = discoveryPort;
        this.tcpPort = tcpPort;
        this.serverVersion = serverVersion;
    }

    @Override
    public void run() {
        try (DatagramSocket sock = new DatagramSocket(discoveryPort)) {
            this.socket = sock;
            ServerLogger.info("UDP", "Découverte locale active sur le port UDP " + discoveryPort);
            byte[] buf = new byte[256];
            while (running) {
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                sock.receive(packet);
                String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                if (DISCOVER_QUERY.equals(msg)) {
                    byte[] reply = ("HIVE_SERVER:" + tcpPort + ":" + serverVersion)
                            .getBytes(StandardCharsets.UTF_8);
                    DatagramPacket out = new DatagramPacket(
                            reply, reply.length, packet.getAddress(), packet.getPort());
                    sock.send(out);
                }
            }
        } catch (SocketException e) {
            if (running) {
                ServerLogger.warn("UDP", "Socket de découverte arrêté : " + e.getMessage());
            }
        } catch (IOException e) {
            if (running) {
                ServerLogger.error("UDP", "Erreur découverte UDP", e);
            }
        }
    }

    @Override
    public void close() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}
