package com.inkgrid.ui;

import com.inkgrid.model.DrawAction;
import com.inkgrid.model.ToolType;
import com.inkgrid.net.WhiteboardClient;
import com.inkgrid.net.WhiteboardServer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Main desktop window for InkGrid combining the session header bar, left drawing dock,
 * central synchronized DrawCanvas, bottom status bar, and right Online Users sidebar.
 */
public class WhiteboardFrame extends JFrame implements WhiteboardClient.ClientListener {

    private final WhiteboardServer server; // null when running in Client-only mode
    private final WhiteboardClient client;
    private final String displayIp;
    private final int port;
    private final boolean isHost;

    private final DrawCanvas canvas;
    private final Map<ToolType, JToggleButton> toolButtons = new EnumMap<>(ToolType.class);
    private final DefaultListModel<String> userListModel = new DefaultListModel<>();
    private final JList<String> userList = new JList<>(userListModel);

    private JLabel usersHeaderLabel;
    private JLabel strokeValueLabel;
    private StrokePreviewDot strokePreviewDot;
    private JPanel activeColorBox;
    private JLabel statusToolLabel;
    private JLabel statusCoordsLabel;
    private JLabel statusActivityLabel;

    private boolean disconnectHandled;

    public WhiteboardFrame(WhiteboardServer server, WhiteboardClient client, String displayIp, int port) {
        this.server = server;
        this.client = client;
        this.displayIp = displayIp;
        this.port = port;
        this.isHost = server != null;

        this.canvas = new DrawCanvas(client.getUsername());
        this.canvas.setDrawListener(new DrawCanvas.DrawListener() {
            @Override
            public void onDrawActionCreated(DrawAction action) {
                client.sendDrawAction(action);
            }

            @Override
            public void onCursorMoved(int x, int y) {
                if (statusCoordsLabel != null) {
                    statusCoordsLabel.setText("X: " + x + "  Y: " + y);
                }
            }
        });

        setTitle(Theme.APP_NAME + " — " + Theme.APP_TAGLINE + " (" + client.getUsername() + ")");
        setIconImages(IconFactory.getAppIconImages());
        trySetTaskbarIcon();

        setMinimumSize(new Dimension(980, 660));
        setSize(1280, 820);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmAndExit();
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.DARK_BG);
        root.add(buildTopHeader(), BorderLayout.NORTH);
        root.add(buildLeftToolDock(), BorderLayout.WEST);
        root.add(buildCenterCanvasArea(), BorderLayout.CENTER);
        root.add(buildRightUsersSidebar(), BorderLayout.EAST);
        root.add(buildBottomStatusBar(), BorderLayout.SOUTH);

        setContentPane(root);
        installKeyboardShortcuts();
        selectTool(ToolType.PENCIL);
    }

    private void trySetTaskbarIcon() {
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(IconFactory.createAppIcon(128));
            }
        } catch (UnsupportedOperationException | SecurityException ignored) {
        }
    }

    private JPanel buildTopHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.DARK_BG);
        header.setPreferredSize(new Dimension(0, 56));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(8, 16, 8, 16)));

        // Left: Logo + App Name + Role badge + Connection IP:Port
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);

        JLabel iconLabel = new JLabel(new ImageIcon(IconFactory.createAppIcon(32)));
        JLabel titleLabel = new JLabel(Theme.APP_NAME);
        titleLabel.setFont(Theme.FONT_TITLE);
        titleLabel.setForeground(Theme.TEXT_PRIMARY);

        JLabel roleBadge = new JLabel(isHost ? " HOST " : " CLIENT ");
        roleBadge.setFont(Theme.FONT_SMALL);
        roleBadge.setOpaque(true);
        roleBadge.setBackground(isHost ? new Color(180, 83, 9) : Theme.ACCENT_HOVER);
        roleBadge.setForeground(Color.WHITE);
        roleBadge.setBorder(BorderFactory.createEmptyBorder(3, 7, 3, 7));

        String endpointText = isHost
                ? "LAN IP: " + displayIp + ":" + port
                : "Server: " + displayIp + ":" + port;
        JLabel endpointLabel = new JLabel(endpointText);
        endpointLabel.setFont(Theme.FONT_MONO);
        endpointLabel.setForeground(Theme.AMBER);
        endpointLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));

        left.add(iconLabel);
        left.add(titleLabel);
        left.add(roleBadge);
        left.add(endpointLabel);

        if (isHost) {
            JButton copyIpBtn = Theme.createRoundedButton(
                    "Copy IP", Theme.CARD_BG, Theme.HOVER_BG, Theme.TEXT_PRIMARY);
            copyIpBtn.setFont(Theme.FONT_SMALL);
            copyIpBtn.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            copyIpBtn.addActionListener(e -> {
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(displayIp), null);
                setActivity("Copied LAN IP (" + displayIp + ") to clipboard.");
            });
            left.add(copyIpBtn);
        }

        // Right: Live status dot + Username + quick action buttons
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);

        JLabel userChip = new JLabel("Signed in as " + client.getUsername());
        userChip.setFont(Theme.FONT_BODY_BOLD);
        userChip.setForeground(Theme.TEXT_SECONDARY);

        JLabel liveDot = new JLabel("● Live");
        liveDot.setFont(Theme.FONT_BODY_BOLD);
        liveDot.setForeground(Theme.SUCCESS);

        right.add(liveDot);
        right.add(userChip);

        header.add(left, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildLeftToolDock() {
        JPanel dock = new JPanel();
        dock.setBackground(Theme.SIDEBAR_BG);
        dock.setPreferredSize(new Dimension(214, 0));
        dock.setLayout(new BoxLayout(dock, BoxLayout.Y_AXIS));
        dock.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));

        // 1. Drawing Tools
        dock.add(createSectionLabel("DRAWING TOOLS"));
        dock.add(Box.createVerticalStrut(8));

        ButtonGroup toolGroup = new ButtonGroup();
        for (ToolType tool : ToolType.values()) {
            JToggleButton btn = createToolToggleButton(tool);
            toolGroup.add(btn);
            toolButtons.put(tool, btn);
            dock.add(btn);
            dock.add(Box.createVerticalStrut(6));
        }

        dock.add(Box.createVerticalStrut(10));
        dock.add(createSectionLabel("STROKE SIZE"));
        dock.add(Box.createVerticalStrut(6));

        JPanel strokeHeader = new JPanel(new BorderLayout());
        strokeHeader.setOpaque(false);
        strokeHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        strokeHeader.setAlignmentX(Component.LEFT_ALIGNMENT);

        strokeValueLabel = new JLabel("4 px");
        strokeValueLabel.setFont(Theme.FONT_BODY_BOLD);
        strokeValueLabel.setForeground(Theme.TEXT_PRIMARY);

        strokePreviewDot = new StrokePreviewDot();
        strokePreviewDot.setStrokeDiameter(4);
        strokePreviewDot.setDotColor(canvas.getCurrentColor());

        strokeHeader.add(strokeValueLabel, BorderLayout.WEST);
        strokeHeader.add(strokePreviewDot, BorderLayout.EAST);
        dock.add(strokeHeader);

        JSlider strokeSlider = new JSlider(1, 30, 4);
        strokeSlider.setOpaque(false);
        strokeSlider.setFocusable(false);
        strokeSlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        strokeSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        strokeSlider.addChangeListener(e -> {
            int val = strokeSlider.getValue();
            canvas.setStrokeWidth(val);
            strokeValueLabel.setText(val + " px");
            strokePreviewDot.setStrokeDiameter(val);
            updateStatusBar();
        });
        dock.add(strokeSlider);

        dock.add(Box.createVerticalStrut(12));
        dock.add(createSectionLabel("COLOR PALETTE"));
        dock.add(Box.createVerticalStrut(8));

        JPanel paletteGrid = new JPanel(new GridLayout(2, 6, 6, 6));
        paletteGrid.setOpaque(false);
        paletteGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        paletteGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        for (Color swatchColor : Theme.PALETTE_COLORS) {
            paletteGrid.add(createColorSwatch(swatchColor));
        }
        dock.add(paletteGrid);
        dock.add(Box.createVerticalStrut(8));

        JPanel customColorRow = new JPanel(new BorderLayout(8, 0));
        customColorRow.setOpaque(false);
        customColorRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        customColorRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        activeColorBox = new JPanel();
        activeColorBox.setPreferredSize(new Dimension(32, 32));
        activeColorBox.setBackground(canvas.getCurrentColor());
        activeColorBox.setBorder(BorderFactory.createLineBorder(Color.WHITE, 2, true));

        JButton customColorBtn = Theme.createRoundedButton(
                "Color Picker", Theme.CARD_BG, Theme.HOVER_BG, Theme.TEXT_PRIMARY);
        customColorBtn.setIcon(IconFactory.createActionIcon("palette", Theme.TEXT_PRIMARY, 16));
        customColorBtn.setHorizontalAlignment(SwingConstants.LEFT);
        customColorBtn.addActionListener(e -> openColorChooser());

        customColorRow.add(activeColorBox, BorderLayout.WEST);
        customColorRow.add(customColorBtn, BorderLayout.CENTER);
        dock.add(customColorRow);

        dock.add(Box.createVerticalGlue());
        dock.add(createSectionLabel("BOARD ACTIONS"));
        dock.add(Box.createVerticalStrut(8));

        JButton saveBtn = Theme.createRoundedButton(
                "Save as PNG", Theme.ACCENT, Theme.ACCENT_HOVER, Color.WHITE);
        saveBtn.setIcon(IconFactory.createActionIcon("save", Color.WHITE, 16));
        saveBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        saveBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        saveBtn.addActionListener(e -> saveBoardAsPng());

        JButton clearBtn = Theme.createRoundedButton(
                "Clear Board", Theme.DANGER, Theme.DANGER_HOVER, Color.WHITE);
        clearBtn.setIcon(IconFactory.createActionIcon("clear", Color.WHITE, 16));
        clearBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        clearBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        clearBtn.addActionListener(e -> clearBoardForAll());

        dock.add(saveBtn);
        dock.add(Box.createVerticalStrut(8));
        dock.add(clearBtn);

        return dock;
    }

    private JPanel buildCenterCanvasArea() {
        JPanel backdrop = new JPanel(new GridBagLayout());
        backdrop.setBackground(Theme.WORKSPACE_BG);
        backdrop.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JPanel frameWrapper = new JPanel(new BorderLayout());
        frameWrapper.setBorder(BorderFactory.createLineBorder(Theme.CANVAS_BORDER, 2));
        frameWrapper.add(canvas, BorderLayout.CENTER);
        backdrop.add(frameWrapper);

        JScrollPane scrollPane = new JScrollPane(backdrop);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(16);
        return wrapInPanel(scrollPane);
    }

    private JPanel wrapInPanel(JScrollPane scrollPane) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(scrollPane, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildRightUsersSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 10));
        sidebar.setBackground(Theme.SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(210, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));

        usersHeaderLabel = new JLabel("ONLINE USERS (0)");
        usersHeaderLabel.setFont(Theme.FONT_HEADING);
        usersHeaderLabel.setForeground(Theme.TEXT_SECONDARY);
        usersHeaderLabel.setIcon(IconFactory.createActionIcon("users", Theme.ACCENT, 16));

        userList.setBackground(Theme.SIDEBAR_BG);
        userList.setFixedCellHeight(38);
        userList.setSelectionBackground(Theme.SIDEBAR_BG);
        userList.setCellRenderer(new UserListRenderer(client.getUsername()));

        JScrollPane listScroll = new JScrollPane(userList);
        listScroll.setBorder(BorderFactory.createEmptyBorder());
        listScroll.getViewport().setBackground(Theme.SIDEBAR_BG);

        JPanel tipBox = new JPanel(new BorderLayout());
        tipBox.setBackground(Theme.CARD_BG);
        tipBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));

        JLabel tipLabel = new JLabel("<html><body style='width:145px'>"
                + "<b>Hold Shift</b> while dragging Line, Rectangle, or Circle for straight/square shapes."
                + "</body></html>");
        tipLabel.setFont(Theme.FONT_SMALL);
        tipLabel.setForeground(Theme.TEXT_SECONDARY);
        tipBox.add(tipLabel, BorderLayout.CENTER);

        sidebar.add(usersHeaderLabel, BorderLayout.NORTH);
        sidebar.add(listScroll, BorderLayout.CENTER);
        sidebar.add(tipBox, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel buildBottomStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.DARK_BG);
        bar.setPreferredSize(new Dimension(0, 28));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(4, 14, 4, 14)));

        statusToolLabel = new JLabel("Tool: Pencil  |  Stroke: 4 px");
        statusToolLabel.setFont(Theme.FONT_SMALL);
        statusToolLabel.setForeground(Theme.TEXT_SECONDARY);

        statusActivityLabel = new JLabel("Connected to whiteboard session.");
        statusActivityLabel.setFont(Theme.FONT_SMALL);
        statusActivityLabel.setForeground(Theme.TEXT_MUTED);
        statusActivityLabel.setHorizontalAlignment(SwingConstants.CENTER);

        statusCoordsLabel = new JLabel("X: 0  Y: 0");
        statusCoordsLabel.setFont(Theme.FONT_SMALL);
        statusCoordsLabel.setForeground(Theme.TEXT_SECONDARY);

        bar.add(statusToolLabel, BorderLayout.WEST);
        bar.add(statusActivityLabel, BorderLayout.CENTER);
        bar.add(statusCoordsLabel, BorderLayout.EAST);
        return bar;
    }

    private JLabel createSectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_SMALL);
        label.setForeground(Theme.TEXT_MUTED);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JToggleButton createToolToggleButton(ToolType tool) {
        String labelText = tool.getDisplayName() + "  (" + tool.getShortcutKey() + ")";
        JToggleButton btn = new JToggleButton(labelText) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = isSelected()
                        ? Theme.ACCENT
                        : (getModel().isRollover() ? Theme.HOVER_BG : Theme.CARD_BG);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setIcon(IconFactory.createToolIcon(tool, Color.WHITE, 18));
        btn.setIconTextGap(10);
        btn.setFont(Theme.FONT_BODY_BOLD);
        btn.setForeground(Theme.TEXT_PRIMARY);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btn.addActionListener(e -> selectTool(tool));
        return btn;
    }

    private JButton createColorSwatch(Color swatchColor) {
        JButton swatch = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(swatchColor);
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 6, 6);
                if (canvas.getCurrentColor().equals(swatchColor)
                        && canvas.getCurrentTool() != ToolType.ERASER) {
                    g2.setColor(Color.WHITE);
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 7, 7);
                }
                g2.dispose();
            }
        };
        swatch.setContentAreaFilled(false);
        swatch.setBorderPainted(false);
        swatch.setFocusPainted(false);
        swatch.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        swatch.setToolTipText(String.format("#%06X", swatchColor.getRGB() & 0xFFFFFF));
        swatch.addActionListener(e -> applyColor(swatchColor));
        return swatch;
    }

    private void selectTool(ToolType tool) {
        canvas.setCurrentTool(tool);
        JToggleButton btn = toolButtons.get(tool);
        if (btn != null) {
            btn.setSelected(true);
        }
        repaint();
        updateStatusBar();
    }

    private void applyColor(Color color) {
        canvas.setCurrentColor(color);
        if (canvas.getCurrentTool() == ToolType.ERASER) {
            selectTool(ToolType.PENCIL);
        }
        activeColorBox.setBackground(color);
        strokePreviewDot.setDotColor(color);
        repaint();
    }

    private void openColorChooser() {
        Color chosen = JColorChooser.showDialog(this, "Choose Ink Color", canvas.getCurrentColor());
        if (chosen != null) {
            applyColor(chosen);
        }
    }

    private void clearBoardForAll() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Clear the whiteboard for ALL connected users?",
                "Confirm Clear Board",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            canvas.clearLocal();
            client.sendClearBoard();
            setActivity("You cleared the board.");
        }
    }

    private void saveBoardAsPng() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Whiteboard as PNG");
        chooser.setFileFilter(new FileNameExtensionFilter("PNG Image (*.png)", "png"));
        chooser.setSelectedFile(new File("inkgrid-whiteboard.png"));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".png")) {
            file = new File(file.getParentFile(), file.getName() + ".png");
        }

        try {
            canvas.saveAsPng(file);
            setActivity("Saved image to " + file.getName());
            JOptionPane.showMessageDialog(
                    this,
                    "Whiteboard saved successfully:\n" + file.getAbsolutePath(),
                    "Image Saved",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to save PNG file:\n" + ex.getMessage(),
                    "Save Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void installKeyboardShortcuts() {
        JComponent root = getRootPane();
        bindKey(root, "toolPencil", KeyStroke.getKeyStroke(KeyEvent.VK_P, 0), () -> selectTool(ToolType.PENCIL));
        bindKey(root, "toolLine", KeyStroke.getKeyStroke(KeyEvent.VK_L, 0), () -> selectTool(ToolType.LINE));
        bindKey(root, "toolRect", KeyStroke.getKeyStroke(KeyEvent.VK_R, 0), () -> selectTool(ToolType.RECTANGLE));
        bindKey(root, "toolOval", KeyStroke.getKeyStroke(KeyEvent.VK_O, 0), () -> selectTool(ToolType.OVAL));
        bindKey(root, "toolEraser", KeyStroke.getKeyStroke(KeyEvent.VK_E, 0), () -> selectTool(ToolType.ERASER));

        int shortcutMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        bindKey(root, "savePng", KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcutMask), this::saveBoardAsPng);
    }

    private void bindKey(JComponent comp, String name, KeyStroke ks, Runnable action) {
        comp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        comp.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void updateStatusBar() {
        if (statusToolLabel != null) {
            statusToolLabel.setText(String.format(
                    "Tool: %s  |  Stroke: %d px",
                    canvas.getCurrentTool().getDisplayName(),
                    Math.round(canvas.getStrokeWidth())));
        }
    }

    private void setActivity(String msg) {
        if (statusActivityLabel != null) {
            statusActivityLabel.setText(msg);
        }
    }

    private void confirmAndExit() {
        if (isHost) {
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "You are hosting this whiteboard session.\nClosing will disconnect all connected users. Exit InkGrid?",
                    "End Host Session",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }
        shutdownResources();
        dispose();
        System.exit(0);
    }

    private void shutdownResources() {
        disconnectHandled = true;
        client.disconnect();
        if (server != null) {
            server.stop();
        }
    }

    // ---- WhiteboardClient.ClientListener callbacks (already on Swing EDT) ----

    @Override
    public void onHistoryReceived(List<DrawAction> history) {
        canvas.replayHistory(history);
        setActivity(history.isEmpty()
                ? "Blank board ready."
                : "Synced " + history.size() + " existing drawing action(s) from server.");
    }

    @Override
    public void onRemoteDraw(DrawAction action) {
        canvas.applyRemoteAction(action);
        if (action.getAuthor() != null) {
            setActivity(action.getAuthor() + " is drawing...");
        }
    }

    @Override
    public void onBoardCleared(String clearedBy) {
        canvas.clearLocal();
        setActivity((clearedBy != null ? clearedBy : "Another user") + " cleared the board.");
    }

    @Override
    public void onUserListUpdated(List<String> users) {
        userListModel.clear();
        for (String user : users) {
            userListModel.addElement(user);
        }
        usersHeaderLabel.setText("ONLINE USERS (" + users.size() + ")");
    }

    @Override
    public void onDisconnected(String reason, boolean byServerShutdown) {
        if (disconnectHandled) {
            return;
        }
        disconnectHandled = true;
        if (server != null) {
            server.stop();
        }

        Object[] options = {"Return to Launcher", "Exit"};
        int choice = JOptionPane.showOptionDialog(
                this,
                reason + "\n\nWould you like to return to the launcher?",
                byServerShutdown ? "Session Ended" : "Connection Lost",
                JOptionPane.YES_NO_OPTION,
                byServerShutdown ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.ERROR_MESSAGE,
                null,
                options,
                options[0]);

        dispose();
        if (choice == JOptionPane.YES_OPTION) {
            new StartupDialog().setVisible(true);
        } else {
            System.exit(0);
        }
    }

    private static final class StrokePreviewDot extends JPanel {
        private int diameter = 4;
        private Color dotColor = Color.BLACK;

        StrokePreviewDot() {
            setOpaque(false);
            setPreferredSize(new Dimension(32, 28));
        }

        void setStrokeDiameter(int d) {
            this.diameter = Math.max(2, Math.min(24, d));
            repaint();
        }

        void setDotColor(Color c) {
            this.dotColor = c;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int x = (getWidth() - diameter) / 2;
            int y = (getHeight() - diameter) / 2;
            g2.setColor(dotColor);
            g2.fillOval(x, y, diameter, diameter);
            g2.setColor(Theme.BORDER_COLOR);
            g2.drawOval(x, y, diameter, diameter);
            g2.dispose();
        }
    }

    private static final class UserListRenderer extends DefaultListCellRenderer {
        private final String localUsername;

        UserListRenderer(String localUsername) {
            this.localUsername = localUsername;
        }

        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            String username = String.valueOf(value);
            boolean isSelf = username.equalsIgnoreCase(localUsername);

            JPanel card = new JPanel(new BorderLayout(8, 0));
            card.setBackground(isSelf ? new Color(37, 63, 108) : Theme.CARD_BG);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createEmptyBorder(2, 0, 2, 0),
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(isSelf ? Theme.ACCENT : Theme.BORDER_COLOR, 1, true),
                            BorderFactory.createEmptyBorder(6, 10, 6, 10))));

            JLabel dot = new JLabel("●");
            dot.setFont(Theme.FONT_SMALL);
            dot.setForeground(Theme.SUCCESS);

            JLabel nameLabel = new JLabel(isSelf ? username + " (You)" : username);
            nameLabel.setFont(isSelf ? Theme.FONT_BODY_BOLD : Theme.FONT_BODY);
            nameLabel.setForeground(Theme.TEXT_PRIMARY);

            card.add(dot, BorderLayout.WEST);
            card.add(nameLabel, BorderLayout.CENTER);
            return card;
        }
    }
}
