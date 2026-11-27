package com.inkgrid.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Serializable network envelope sent over ObjectOutputStream/ObjectInputStream
 * for handshakes, live drawing updates, board clears, and user list sync.
 */
public class NetworkPacket implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum PacketType {
        JOIN,
        JOIN_ACK,
        REJECT,
        SYNC_HISTORY,
        DRAW,
        CLEAR_BOARD,
        USER_LIST,
        SERVER_SHUTDOWN
    }

    private final PacketType type;
    private final String sender;
    private final String message;
    private final DrawAction drawAction;
    private final List<DrawAction> history;
    private final List<String> users;

    private NetworkPacket(
            PacketType type,
            String sender,
            String message,
            DrawAction drawAction,
            List<DrawAction> history,
            List<String> users) {
        this.type = type;
        this.sender = sender;
        this.message = message;
        this.drawAction = drawAction;
        this.history = history != null ? new ArrayList<>(history) : null;
        this.users = users != null ? new ArrayList<>(users) : null;
    }

    public static NetworkPacket join(String username) {
        return new NetworkPacket(PacketType.JOIN, username, null, null, null, null);
    }

    public static NetworkPacket joinAck(String username) {
        return new NetworkPacket(PacketType.JOIN_ACK, "SERVER", username, null, null, null);
    }

    public static NetworkPacket reject(String reason) {
        return new NetworkPacket(PacketType.REJECT, "SERVER", reason, null, null, null);
    }

    public static NetworkPacket syncHistory(List<DrawAction> history) {
        return new NetworkPacket(PacketType.SYNC_HISTORY, "SERVER", null, null, history, null);
    }

    public static NetworkPacket draw(DrawAction action) {
        return new NetworkPacket(PacketType.DRAW, action.getAuthor(), null, action, null, null);
    }

    public static NetworkPacket clearBoard(String sender) {
        return new NetworkPacket(PacketType.CLEAR_BOARD, sender, null, null, null, null);
    }

    public static NetworkPacket userList(List<String> users) {
        return new NetworkPacket(PacketType.USER_LIST, "SERVER", null, null, null, users);
    }

    public static NetworkPacket serverShutdown(String reason) {
        return new NetworkPacket(PacketType.SERVER_SHUTDOWN, "SERVER", reason, null, null, null);
    }

    public PacketType getType() {
        return type;
    }

    public String getSender() {
        return sender;
    }

    public String getMessage() {
        return message;
    }

    public DrawAction getDrawAction() {
        return drawAction;
    }

    public List<DrawAction> getHistory() {
        return history != null ? Collections.unmodifiableList(history) : Collections.emptyList();
    }

    public List<String> getUsers() {
        return users != null ? Collections.unmodifiableList(users) : Collections.emptyList();
    }
}
