package com.inkgrid.net;

import com.inkgrid.model.DrawAction;
import com.inkgrid.model.NetworkPacket;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Multi-threaded TCP server for InkGrid.
 * Accepts client connections, maintains the authoritative drawing history for late joiners,
 * broadcasts drawing events in real time, and synchronizes the online user list.
 */
public class WhiteboardServer {

    private final int port;
    private ServerSocket serverSocket;
    private volatile boolean running;

    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private final List<DrawAction> boardHistory = Collections.synchronizedList(new ArrayList<>());
    private final ExecutorService clientExecutor = Executors.newCachedThreadPool();

    public WhiteboardServer(int port) {
        this.port = port;
    }

    /**
     * Binds the ServerSocket synchronously so port conflicts fail immediately,
     * then launches the accept loop on a dedicated background thread.
     */
    public void start() throws IOException {
        if (running) {
            return;
        }
        serverSocket = new ServerSocket(port);
        running = true;

        Thread acceptThread = new Thread(this::acceptLoop, "InkGrid-AcceptLoop");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                clientSocket.setTcpNoDelay(true);
                ClientHandler handler = new ClientHandler(clientSocket, this);
                clientExecutor.submit(handler);
            } catch (IOException ex) {
                if (running) {
                    System.err.println("Error accepting client connection: " + ex.getMessage());
                }
            }
        }
    }

    /**
     * Validates and registers a newly joined client, then sends it the current board
     * history and broadcasts the updated online user list to everyone.
     */
    public synchronized boolean registerClient(String requestedName, ClientHandler handler) {
        String cleanName = requestedName == null ? "" : requestedName.trim();
        if (cleanName.isEmpty()) {
            handler.sendPacket(NetworkPacket.reject("Username cannot be empty."));
            return false;
        }

        for (ClientHandler existing : clients) {
            if (existing.getUsername() != null && existing.getUsername().equalsIgnoreCase(cleanName)) {
                handler.sendPacket(NetworkPacket.reject(
                        "Username '" + cleanName + "' is already in use. Please choose another."));
                return false;
            }
        }

        handler.setUsername(cleanName);
        clients.add(handler);

        // Confirm join and send full board state so late joiners see existing drawings
        handler.sendPacket(NetworkPacket.joinAck(cleanName));
        List<DrawAction> snapshot;
        synchronized (boardHistory) {
            snapshot = new ArrayList<>(boardHistory);
        }
        handler.sendPacket(NetworkPacket.syncHistory(snapshot));

        broadcastUserList();
        return true;
    }

    public synchronized void removeClient(ClientHandler handler) {
        boolean removed = clients.remove(handler);
        if (removed && handler.getUsername() != null) {
            broadcastUserList();
        }
    }

    public void handleDrawAction(DrawAction action, ClientHandler sender) {
        if (action == null) {
            return;
        }
        boardHistory.add(action);
        NetworkPacket packet = NetworkPacket.draw(action);
        for (ClientHandler client : clients) {
            if (client != sender) {
                client.sendPacket(packet);
            }
        }
    }

    public void handleClearBoard(String senderName, ClientHandler sender) {
        boardHistory.clear();
        NetworkPacket packet = NetworkPacket.clearBoard(senderName);
        for (ClientHandler client : clients) {
            if (client != sender) {
                client.sendPacket(packet);
            }
        }
    }

    private void broadcastUserList() {
        List<String> usernames = new ArrayList<>();
        for (ClientHandler client : clients) {
            if (client.getUsername() != null) {
                usernames.add(client.getUsername());
            }
        }
        NetworkPacket packet = NetworkPacket.userList(usernames);
        for (ClientHandler client : clients) {
            client.sendPacket(packet);
        }
    }

    public void stop() {
        running = false;
        NetworkPacket shutdown = NetworkPacket.serverShutdown("The host closed the whiteboard session.");
        for (ClientHandler client : clients) {
            client.sendPacket(shutdown);
            client.closeQuietly();
        }
        clients.clear();

        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        clientExecutor.shutdownNow();
    }

    public int getPort() {
        return port;
    }

    /**
     * Finds the best LAN IPv4 address on active non-loopback network interfaces
     * so the host can share an accurate IP with teammates on the same Wi-Fi/Ethernet.
     */
    public static String getLocalLanIpAddress() {
        try {
            String fallbackIpv4 = null;
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) {
                    continue;
                }
                String displayName = iface.getDisplayName().toLowerCase();
                if (displayName.contains("vmware") || displayName.contains("virtualbox")
                        || displayName.contains("hyper-v") || displayName.contains("wsl")) {
                    continue;
                }

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        if (addr.isSiteLocalAddress()) {
                            return addr.getHostAddress();
                        }
                        if (fallbackIpv4 == null) {
                            fallbackIpv4 = addr.getHostAddress();
                        }
                    }
                }
            }
            if (fallbackIpv4 != null) {
                return fallbackIpv4;
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch (SocketException | java.net.UnknownHostException ex) {
            return "127.0.0.1";
        }
    }
}
