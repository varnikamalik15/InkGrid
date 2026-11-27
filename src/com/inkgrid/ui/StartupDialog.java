package com.inkgrid.ui;

import com.inkgrid.net.WhiteboardClient;
import com.inkgrid.net.WhiteboardServer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.net.BindException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/**
 * Single-app launcher frame allowing the user to either host a new LAN whiteboard
 * session (Server + Host Client) or join an existing session on the LAN.
 */
public class StartupDialog extends JFrame {

    private static final String CARD_HOST = "HOST";
    private static final String CARD_JOIN = "JOIN";
    private static final int DEFAULT_PORT = 5050;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardPanel = new JPanel(cardLayout);

    private JButton hostTabBtn;
    private JButton joinTabBtn;

    // Host mode fields
    private JTextField hostIpDisplay;
    private JTextField hostPortField;
    private JTextField hostUsernameField;
    private JButton startHostBtn;

    // Join mode fields
    private JTextField joinUsernameField;
    private JTextField joinIpField;
    private JTextField joinPortField;
    private JButton connectClientBtn;

    private JLabel statusLabel;
    private final String detectedLanIp;

    public StartupDialog() {
        this.detectedLanIp = WhiteboardServer.getLocalLanIpAddress();

        setTitle(Theme.APP_NAME + " — Launch Session");
        setIconImages(IconFactory.getAppIconImages());
        trySetTaskbarIcon();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.DARK_BG);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));

        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildCenterContent(), BorderLayout.CENTER);
        root.add(buildFooterStatus(), BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setSize(470, 500);
        setLocationRelativeTo(null);
        switchMode(true);
    }

    private void trySetTaskbarIcon() {
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(IconFactory.createAppIcon(128));
            }
        } catch (UnsupportedOperationException | SecurityException ignored) {
        }
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));

        JLabel logoLabel = new JLabel(new ImageIcon(IconFactory.createAppIcon(52)));

        JPanel textPanel = new JPanel();
        textPanel.setOpaque(false);
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));

        JLabel title = new JLabel(Theme.APP_NAME);
        title.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 24));
        title.setForeground(Theme.TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Real-Time LAN Collaborative Whiteboard");
        subtitle.setFont(Theme.FONT_BODY);
        subtitle.setForeground(Theme.TEXT_SECONDARY);

        textPanel.add(title);
        textPanel.add(Box.createVerticalStrut(2));
        textPanel.add(subtitle);

        header.add(logoLabel, BorderLayout.WEST);
        header.add(textPanel, BorderLayout.CENTER);
        return header;
    }

    private JPanel buildCenterContent() {
        JPanel container = new JPanel(new BorderLayout(0, 14));
        container.setOpaque(false);

        // Mode switcher tabs
        JPanel tabBar = new JPanel(new java.awt.GridLayout(1, 2, 10, 0));
        tabBar.setOpaque(false);

        hostTabBtn = createTabButton("Host a Session");
        joinTabBtn = createTabButton("Join a Session");

        hostTabBtn.addActionListener(e -> switchMode(true));
        joinTabBtn.addActionListener(e -> switchMode(false));

        tabBar.add(hostTabBtn);
        tabBar.add(joinTabBtn);

        cardPanel.setBackground(Theme.SIDEBAR_BG);
        cardPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(18, 18, 18, 18)));
        cardPanel.add(buildHostCard(), CARD_HOST);
        cardPanel.add(buildJoinCard(), CARD_JOIN);

        container.add(tabBar, BorderLayout.NORTH);
        container.add(cardPanel, BorderLayout.CENTER);
        return container;
    }

    private JPanel buildHostCard() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        int row = 0;
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        JLabel info = new JLabel("Start a local server and automatically open your board.");
        info.setFont(Theme.FONT_SMALL);
        info.setForeground(Theme.TEXT_SECONDARY);
        panel.add(info, gbc);

        // Detected Local LAN IP + Copy button
        gbc.gridy = row++;
        gbc.insets = new Insets(2, 0, 4, 0);
        panel.add(createFieldLabel("Your LAN IP Address (share with teammates)"), gbc);

        JPanel ipRow = new JPanel(new BorderLayout(8, 0));
        ipRow.setOpaque(false);
        hostIpDisplay = Theme.createStyledTextField(detectedLanIp);
        hostIpDisplay.setEditable(false);
        hostIpDisplay.setFont(Theme.FONT_MONO);
        hostIpDisplay.setForeground(Theme.AMBER);

        JButton copyBtn = Theme.createRoundedButton("Copy", Theme.CARD_BG, Theme.HOVER_BG, Theme.TEXT_PRIMARY);
        copyBtn.setPreferredSize(new Dimension(74, 34));
        copyBtn.addActionListener(e -> {
            StringSelection sel = new StringSelection(detectedLanIp);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, null);
            statusLabel.setText("Copied LAN IP (" + detectedLanIp + ") to clipboard.");
        });

        ipRow.add(hostIpDisplay, BorderLayout.CENTER);
        ipRow.add(copyBtn, BorderLayout.EAST);

        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(ipRow, gbc);

        // Host Username & Port row
        gbc.gridy = row++;
        gbc.insets = new Insets(2, 0, 4, 0);
        panel.add(createFieldLabel("Your Username"), gbc);

        hostUsernameField = Theme.createStyledTextField("Host");
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(hostUsernameField, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(2, 0, 4, 0);
        panel.add(createFieldLabel("Server Port (1024 - 65535)"), gbc);

        hostPortField = Theme.createStyledTextField(String.valueOf(DEFAULT_PORT));
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 16, 0);
        panel.add(hostPortField, gbc);

        startHostBtn = Theme.createRoundedButton(
                "Start Server & Open Board", Theme.ACCENT, Theme.ACCENT_HOVER, Color.WHITE);
        startHostBtn.setPreferredSize(new Dimension(200, 40));
        startHostBtn.addActionListener(e -> handleHostSession());

        gbc.gridy = row;
        gbc.insets = new Insets(4, 0, 0, 0);
        panel.add(startHostBtn, gbc);

        return panel;
    }

    private JPanel buildJoinCard() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        int row = 0;
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        JLabel info = new JLabel("Enter the host computer's LAN IP address and port to join.");
        info.setFont(Theme.FONT_SMALL);
        info.setForeground(Theme.TEXT_SECONDARY);
        panel.add(info, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(2, 0, 4, 0);
        panel.add(createFieldLabel("Your Username"), gbc);

        joinUsernameField = Theme.createStyledTextField("");
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(joinUsernameField, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(2, 0, 4, 0);
        panel.add(createFieldLabel("Server IP Address"), gbc);

        joinIpField = Theme.createStyledTextField("127.0.0.1");
        joinIpField.setFont(Theme.FONT_MONO);
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        panel.add(joinIpField, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(2, 0, 4, 0);
        panel.add(createFieldLabel("Server Port"), gbc);

        joinPortField = Theme.createStyledTextField(String.valueOf(DEFAULT_PORT));
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 16, 0);
        panel.add(joinPortField, gbc);

        connectClientBtn = Theme.createRoundedButton(
                "Connect to Whiteboard", Theme.ACCENT, Theme.ACCENT_HOVER, Color.WHITE);
        connectClientBtn.setPreferredSize(new Dimension(200, 40));
        connectClientBtn.addActionListener(e -> handleJoinSession());

        gbc.gridy = row;
        gbc.insets = new Insets(4, 0, 0, 0);
        panel.add(connectClientBtn, gbc);

        return panel;
    }

    private JPanel buildFooterStatus() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(12, 2, 0, 2));

        statusLabel = new JLabel("Ready. Choose Host or Join to begin.");
        statusLabel.setFont(Theme.FONT_SMALL);
        statusLabel.setForeground(Theme.TEXT_MUTED);
        footer.add(statusLabel);
        return footer;
    }

    private JLabel createFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_BODY_BOLD);
        label.setForeground(Theme.TEXT_PRIMARY);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private void switchMode(boolean hostMode) {
        if (hostMode) {
            cardLayout.show(cardPanel, CARD_HOST);
            styleTab(hostTabBtn, true);
            styleTab(joinTabBtn, false);
            getRootPane().setDefaultButton(startHostBtn);
        } else {
            cardLayout.show(cardPanel, CARD_JOIN);
            styleTab(hostTabBtn, false);
            styleTab(joinTabBtn, true);
            getRootPane().setDefaultButton(connectClientBtn);
            joinUsernameField.requestFocusInWindow();
        }
    }

    private JButton createTabButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(
                        java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                boolean active = Boolean.TRUE.equals(getClientProperty("active"));
                Color bg = active
                        ? (getModel().isRollover() ? Theme.ACCENT_HOVER : Theme.ACCENT)
                        : (getModel().isRollover() ? Theme.HOVER_BG : Theme.CARD_BG);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(Theme.FONT_BODY_BOLD);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
        return btn;
    }

    private void styleTab(JButton tab, boolean active) {
        tab.putClientProperty("active", active);
        tab.setForeground(active ? Color.WHITE : Theme.TEXT_SECONDARY);
        tab.repaint();
    }

    private void handleHostSession() {
        String username = hostUsernameField.getText().trim();
        if (username.isEmpty()) {
            showValidationError("Please enter a username before hosting.");
            hostUsernameField.requestFocusInWindow();
            return;
        }

        Integer port = parsePort(hostPortField.getText().trim());
        if (port == null) {
            hostPortField.requestFocusInWindow();
            return;
        }

        setBusyState(true, "Starting InkGrid server on port " + port + "...");

        SwingWorker<SessionBundle, Void> worker = new SwingWorker<>() {
            @Override
            protected SessionBundle doInBackground() throws Exception {
                WhiteboardServer server = new WhiteboardServer(port);
                server.start();

                WhiteboardClient client = new WhiteboardClient();
                try {
                    client.connect("127.0.0.1", port, username);
                } catch (IOException ex) {
                    server.stop();
                    throw ex;
                }
                return new SessionBundle(server, client, detectedLanIp, port);
            }

            @Override
            protected void done() {
                setBusyState(false, "Ready.");
                try {
                    SessionBundle bundle = get();
                    openWhiteboard(bundle);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    String msg = buildFriendlyNetworkError(cause, "127.0.0.1", port, true);
                    JOptionPane.showMessageDialog(
                            StartupDialog.this,
                            msg,
                            "Unable to Start Server",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void handleJoinSession() {
        String username = joinUsernameField.getText().trim();
        if (username.isEmpty()) {
            showValidationError("Please enter your username.");
            joinUsernameField.requestFocusInWindow();
            return;
        }

        String ip = joinIpField.getText().trim();
        if (ip.isEmpty()) {
            showValidationError("Please enter the server IP address.");
            joinIpField.requestFocusInWindow();
            return;
        }

        Integer port = parsePort(joinPortField.getText().trim());
        if (port == null) {
            joinPortField.requestFocusInWindow();
            return;
        }

        setBusyState(true, "Connecting to " + ip + ":" + port + "...");

        SwingWorker<SessionBundle, Void> worker = new SwingWorker<>() {
            @Override
            protected SessionBundle doInBackground() throws Exception {
                WhiteboardClient client = new WhiteboardClient();
                client.connect(ip, port, username);
                return new SessionBundle(null, client, ip, port);
            }

            @Override
            protected void done() {
                setBusyState(false, "Ready.");
                try {
                    SessionBundle bundle = get();
                    openWhiteboard(bundle);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    String msg = buildFriendlyNetworkError(cause, ip, port, false);
                    JOptionPane.showMessageDialog(
                            StartupDialog.this,
                            msg,
                            "Connection Failed",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private Integer parsePort(String rawPort) {
        try {
            int port = Integer.parseInt(rawPort);
            if (port < 1024 || port > 65535) {
                showValidationError("Port must be between 1024 and 65535.");
                return null;
            }
            return port;
        } catch (NumberFormatException ex) {
            showValidationError("Invalid port number. Please enter digits between 1024 and 65535.");
            return null;
        }
    }

    private void showValidationError(String message) {
        JOptionPane.showMessageDialog(this, message, "Invalid Input", JOptionPane.WARNING_MESSAGE);
    }

    private String buildFriendlyNetworkError(Throwable cause, String ip, int port, boolean hosting) {
        if (cause instanceof BindException) {
            return "Port " + port + " is already in use by another application or session.\n"
                    + "Please choose a different port (e.g., 5051) and try again.";
        }
        if (cause instanceof UnknownHostException) {
            return "Could not resolve host address: '" + ip + "'.\n"
                    + "Please verify the IPv4 address shown on the host's screen.";
        }
        if (cause instanceof SocketTimeoutException) {
            return "Connection timed out trying to reach " + ip + ":" + port + ".\n"
                    + "Check that both computers are on the same LAN/Wi-Fi and Windows Firewall allows Java.";
        }
        if (cause instanceof ConnectException) {
            return "Connection refused by " + ip + ":" + port + ".\n"
                    + (hosting
                            ? "Local server failed to accept the connection."
                            : "Make sure the host has already started the session on this IP and port.");
        }
        return cause.getMessage() != null ? cause.getMessage() : "Unexpected network error occurred.";
    }

    private void setBusyState(boolean busy, String status) {
        startHostBtn.setEnabled(!busy);
        connectClientBtn.setEnabled(!busy);
        hostTabBtn.setEnabled(!busy);
        joinTabBtn.setEnabled(!busy);
        statusLabel.setText(status);
        setCursor(Cursor.getPredefinedCursor(busy ? Cursor.WAIT_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    private void openWhiteboard(SessionBundle bundle) {
        WhiteboardFrame frame = new WhiteboardFrame(
                bundle.server,
                bundle.client,
                bundle.displayIp,
                bundle.port);
        bundle.client.setListener(frame);
        dispose();
        frame.setVisible(true);
    }

    private static final class SessionBundle {
        final WhiteboardServer server;
        final WhiteboardClient client;
        final String displayIp;
        final int port;

        SessionBundle(WhiteboardServer server, WhiteboardClient client, String displayIp, int port) {
            this.server = server;
            this.client = client;
            this.displayIp = displayIp;
            this.port = port;
        }
    }
}
