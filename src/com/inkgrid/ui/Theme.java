package com.inkgrid.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Centralized "Slate & Cobalt Studio" visual theme and UI component helpers for InkGrid.
 */
public final class Theme {

    public static final String APP_NAME = "InkGrid";
    public static final String APP_TAGLINE = "LAN Collaborative Whiteboard";

    // Dark Slate & Cobalt palette
    public static final Color DARK_BG = new Color(22, 27, 38);
    public static final Color SIDEBAR_BG = new Color(31, 38, 52);
    public static final Color CARD_BG = new Color(41, 50, 68);
    public static final Color HOVER_BG = new Color(54, 65, 88);
    public static final Color BORDER_COLOR = new Color(64, 76, 102);

    public static final Color ACCENT = new Color(59, 130, 246);
    public static final Color ACCENT_HOVER = new Color(37, 99, 235);
    public static final Color ACCENT_SOFT = new Color(59, 130, 246, 45);
    public static final Color AMBER = new Color(245, 158, 11);
    public static final Color SUCCESS = new Color(34, 197, 94);
    public static final Color DANGER = new Color(239, 68, 68);
    public static final Color DANGER_HOVER = new Color(220, 38, 38);

    public static final Color TEXT_PRIMARY = new Color(241, 245, 249);
    public static final Color TEXT_SECONDARY = new Color(168, 180, 198);
    public static final Color TEXT_MUTED = new Color(118, 132, 154);

    public static final Color WORKSPACE_BG = new Color(224, 230, 238);
    public static final Color CANVAS_BG = Color.WHITE;
    public static final Color CANVAS_BORDER = new Color(180, 190, 206);

    // Fonts
    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 18);
    public static final Font FONT_HEADING = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FONT_MONO = new Font("Consolas", Font.BOLD, 13);

    public static final Color[] PALETTE_COLORS = {
            new Color(15, 23, 42),     // Ink Black
            new Color(100, 116, 139),  // Cool Slate
            new Color(239, 68, 68),    // Crimson Red
            new Color(249, 115, 22),   // Vivid Orange
            new Color(234, 179, 8),    // Golden Yellow
            new Color(34, 197, 94),    // Emerald Green
            new Color(20, 184, 166),   // Teal
            new Color(59, 130, 246),   // Cobalt Blue
            new Color(99, 102, 241),   // Indigo
            new Color(168, 85, 247),   // Violet
            new Color(236, 72, 153),   // Magenta Pink
            new Color(120, 53, 15)     // Espresso Brown
    };

    private Theme() {
    }

    public static void installLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
    }

    public static JButton createRoundedButton(String text, Color normalBg, Color hoverBg, Color fg) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = getModel().isPressed() ? hoverBg.darker()
                        : (getModel().isRollover() ? hoverBg : normalBg);
                if (!isEnabled()) {
                    fill = CARD_BG;
                }
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(FONT_BODY_BOLD);
        btn.setForeground(fg);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        return btn;
    }

    public static JTextField createStyledTextField(String initialText) {
        JTextField field = new JTextField(initialText);
        field.setFont(FONT_BODY);
        field.setBackground(DARK_BG);
        field.setForeground(TEXT_PRIMARY);
        field.setCaretColor(ACCENT);
        Border line = BorderFactory.createLineBorder(BORDER_COLOR, 1, true);
        Border pad = BorderFactory.createEmptyBorder(7, 10, 7, 10);
        field.setBorder(BorderFactory.createCompoundBorder(line, pad));
        return field;
    }
}
