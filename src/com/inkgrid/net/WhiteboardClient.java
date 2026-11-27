package com.inkgrid.net;

import com.inkgrid.model.DrawAction;
import com.inkgrid.model.NetworkPacket;

import javax.swing.SwingUtilities;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;

/**
 * Client-side TCP socket manager that connects to a WhiteboardServer,
 * transmits local DrawActions, and dispatches incoming updates onto the Swing EDT.
 */
public class WhiteboardClient {

    public interface ClientListener {
        void onHistoryReceived(List<DrawAction> history);

        void onRemoteDraw(DrawAction action);

        void onBoardCleared(String clearedBy);

        void onUserListUpdated(List<String> users);

        void onDisconnected(String reason, boolean byServerShutdown);
    }

    private static final int CONNECT_TIMEOUT_MS = 5000;

    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private final Object sendLock = new Object();

    private volatile boolean connected;
    private volatile boolean intentionalDisconnect;
    private volatile ClientListener listener;
    private List<DrawAction> pendingHistory;
    private List<String> pendingUsers;

    private String username;
    private String serverHost;
    private int serverPort;

    public synchronized void setListener(ClientListener listener) {
        this.listener = listener;
        if (listener != null) {
            if (pendingHistory != null) {
                List<DrawAction> historyCopy = pendingHistory;
                pendingHistory = null;
                SwingUtilities.invokeLater(() -> listener.onHistoryReceived(historyCopy));
            }
            if (pendingUsers != null) {
                List<String> usersCopy = pendingUsers;
                pendingUsers = null;
                SwingUtilities.invokeLater(() -> listener.onUserListUpdated(usersCopy));
            }
        }
    }

    /**
     * Connects to the server, performs the JOIN handshake, and blocks briefly until
     * the server either accepts (JOIN_ACK) or rejects (REJECT) the username.
     */
    public void connect(String host, int port, String desiredUsername) throws IOException {
        this.serverHost = host;
        this.serverPort = port;

        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        socket.setTcpNoDelay(true);
        socket.setSoTimeout(CONNECT_TIMEOUT_MS);

        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());

        sendRaw(NetworkPacket.join(desiredUsername));

        try {
            Object response = in.readObject();
            if (!(response instanceof NetworkPacket)) {
                disconnect();
                throw new IOException("Unexpected response from server.");
            }
            NetworkPacket packet = (NetworkPacket) response;
            if (packet.getType() == NetworkPacket.PacketType.REJECT) {
                disconnect();
                throw new IOException(packet.getMessage());
            }
            if (packet.getType() != NetworkPacket.PacketType.JOIN_ACK) {
                disconnect();
                throw new IOException("Handshake failed with server.");
            }
            this.username = packet.getMessage();
        } catch (ClassNotFoundException ex) {
            disconnect();
            throw new IOException("Incompatible protocol from server.", ex);
        }

        // Disable read timeout for long-lived idle listening
        socket.setSoTimeout(0);
        connected = true;
        intentionalDisconnect = false;

        Thread listenerThread = new Thread(this::listenLoop, "InkGrid-ClientListener");
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void listenLoop() {
        boolean serverShutdown = false;
        String disconnectReason = "Connection to the server was lost.";

        try {
            while (connected) {
                Object obj = in.readObject();
                if (!(obj instanceof NetworkPacket)) {
                    continue;
                }
                NetworkPacket packet = (NetworkPacket) obj;
                ClientListener currentListener = this.listener;

                switch (packet.getType()) {
                    case SYNC_HISTORY: {
                        List<DrawAction> history = packet.getHistory();
                        synchronized (this) {
                            if (this.listener != null) {
                                ClientListener target = this.listener;
                                SwingUtilities.invokeLater(() -> target.onHistoryReceived(history));
                            } else {
                                this.pendingHistory = history;
                            }
                        }
                        break;
                    }
                    case DRAW:
                        if (currentListener != null && packet.getDrawAction() != null) {
                            DrawAction action = packet.getDrawAction();
                            SwingUtilities.invokeLater(() -> currentListener.onRemoteDraw(action));
                        }
                        break;
                    case CLEAR_BOARD:
                        if (currentListener != null) {
                            String clearedBy = packet.getSender();
                            SwingUtilities.invokeLater(() -> currentListener.onBoardCleared(clearedBy));
                        }
                        break;
                    case USER_LIST: {
                        List<String> users = packet.getUsers();
                        synchronized (this) {
                            if (this.listener != null) {
                                ClientListener target = this.listener;
                                SwingUtilities.invokeLater(() -> target.onUserListUpdated(users));
                            } else {
                                this.pendingUsers = users;
                            }
                        }
                        break;
                    }
                    case SERVER_SHUTDOWN:
                        serverShutdown = true;
                        disconnectReason = packet.getMessage() != null
                                ? packet.getMessage()
                                : "The host ended the session.";
                        connected = false;
                        break;
                    default:
                        break;
                }
            }
        } catch (EOFException | SocketException ex) {
            if (!intentionalDisconnect && !serverShutdown) {
                disconnectReason = "Lost connection to server (" + serverHost + ":" + serverPort + ").";
            }
        } catch (IOException | ClassNotFoundException ex) {
            if (!intentionalDisconnect) {
                disconnectReason = "Network error: " + ex.getMessage();
            }
        } finally {
            closeSocketQuietly();
            if (!intentionalDisconnect) {
                ClientListener currentListener = this.listener;
                if (currentListener != null) {
                    final String finalReason = disconnectReason;
                    final boolean finalServerShutdown = serverShutdown;
                    SwingUtilities.invokeLater(
                            () -> currentListener.onDisconnected(finalReason, finalServerShutdown));
                }
            }
        }
    }

    public void sendDrawAction(DrawAction action) {
        sendPacketSafe(NetworkPacket.draw(action));
    }

    public void sendClearBoard() {
        sendPacketSafe(NetworkPacket.clearBoard(username));
    }

    private void sendPacketSafe(NetworkPacket packet) {
        if (!connected) {
            return;
        }
        try {
            sendRaw(packet);
        } catch (IOException ex) {
            if (!intentionalDisconnect) {
                closeSocketQuietly();
                ClientListener currentListener = this.listener;
                if (currentListener != null) {
                    SwingUtilities.invokeLater(() -> currentListener.onDisconnected(
                            "Failed to send update to server: " + ex.getMessage(), false));
                }
            }
        }
    }

    private void sendRaw(NetworkPacket packet) throws IOException {
        synchronized (sendLock) {
            out.writeObject(packet);
            out.reset();
            out.flush();
        }
    }

    public void disconnect() {
        intentionalDisconnect = true;
        connected = false;
        closeSocketQuietly();
    }

    private void closeSocketQuietly() {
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

    public String getServerHost() {
        return serverHost;
    }

    public int getServerPort() {
        return serverPort;
    }
}
