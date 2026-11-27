package com.inkgrid.net;

import com.inkgrid.model.NetworkPacket;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;

/**
 * Handles communication for a single connected client on its own worker thread.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final WhiteboardServer server;
    private final Object sendLock = new Object();

    private ObjectOutputStream out;
    private ObjectInputStream in;
    private volatile boolean connected = true;
    private String username;

    public ClientHandler(Socket socket, WhiteboardServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            // Create and flush ObjectOutputStream BEFORE ObjectInputStream to prevent stream header deadlock
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());

            Object firstObj = in.readObject();
            if (!(firstObj instanceof NetworkPacket)) {
                sendPacket(NetworkPacket.reject("Invalid handshake packet."));
                return;
            }

            NetworkPacket joinPacket = (NetworkPacket) firstObj;
            if (joinPacket.getType() != NetworkPacket.PacketType.JOIN) {
                sendPacket(NetworkPacket.reject("Expected JOIN packet."));
                return;
            }

            if (!server.registerClient(joinPacket.getSender(), this)) {
                return;
            }

            while (connected) {
                Object obj = in.readObject();
                if (!(obj instanceof NetworkPacket)) {
                    continue;
                }
                NetworkPacket packet = (NetworkPacket) obj;
                switch (packet.getType()) {
                    case DRAW:
                        server.handleDrawAction(packet.getDrawAction(), this);
                        break;
                    case CLEAR_BOARD:
                        server.handleClearBoard(username, this);
                        break;
                    default:
                        break;
                }
            }
        } catch (EOFException | SocketException ignored) {
            // Normal disconnect when client closes window or drops connection
        } catch (IOException | ClassNotFoundException ex) {
            if (connected) {
                System.err.println("Client handler error (" + username + "): " + ex.getMessage());
            }
        } finally {
            closeQuietly();
            server.removeClient(this);
        }
    }

    public void sendPacket(NetworkPacket packet) {
        if (!connected || out == null) {
            return;
        }
        synchronized (sendLock) {
            try {
                out.writeObject(packet);
                out.reset(); // Prevent ObjectOutputStream caching stale lists or leaking memory
                out.flush();
            } catch (IOException ex) {
                closeQuietly();
            }
        }
    }

    public void closeQuietly() {
        connected = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}
