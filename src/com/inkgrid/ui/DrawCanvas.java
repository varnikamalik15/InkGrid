package com.inkgrid.ui;

import com.inkgrid.model.DrawAction;
import com.inkgrid.model.ToolType;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Interactive double-buffered drawing canvas backed by a persistent BufferedImage.
 * Renders local strokes with zero latency, shows live shape previews while dragging,
 * replays board history for new clients, and supports PNG export.
 */
public class DrawCanvas extends JPanel {

    public interface DrawListener {
        void onDrawActionCreated(DrawAction action);

        void onCursorMoved(int x, int y);
    }

    public static final int CANVAS_WIDTH = 1440;
    public static final int CANVAS_HEIGHT = 900;

    private final BufferedImage canvasImage;
    private final String username;
    private DrawListener drawListener;

    private ToolType currentTool = ToolType.PENCIL;
    private Color currentColor = Theme.PALETTE_COLORS[0];
    private float strokeWidth = 4f;

    private Point startPoint;
    private Point lastPoint;
    private Point currentPoint;
    private boolean dragging;
    private boolean shiftHeld;

    public DrawCanvas(String username) {
        this.username = username;
        this.canvasImage = new BufferedImage(CANVAS_WIDTH, CANVAS_HEIGHT, BufferedImage.TYPE_INT_ARGB);

        setPreferredSize(new Dimension(CANVAS_WIDTH, CANVAS_HEIGHT));
        setMinimumSize(new Dimension(CANVAS_WIDTH, CANVAS_HEIGHT));
        setBackground(Theme.CANVAS_BG);
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

        fillWhite();
        installMouseHandlers();
    }

    private void fillWhite() {
        Graphics2D g2 = canvasImage.createGraphics();
        g2.setColor(Theme.CANVAS_BG);
        g2.fillRect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT);
        g2.dispose();
    }

    private void installMouseHandlers() {
        MouseAdapter adapter = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                startPoint = clampPoint(e.getPoint());
                lastPoint = startPoint;
                currentPoint = startPoint;
                dragging = true;
                shiftHeld = e.isShiftDown();

                if (currentTool == ToolType.PENCIL || currentTool == ToolType.ERASER) {
                    DrawAction dot = createAction(startPoint.x, startPoint.y, startPoint.x, startPoint.y);
                    commitLocalAction(dot);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Point pt = clampPoint(e.getPoint());
                notifyCursor(pt.x, pt.y);
                if (!dragging) {
                    return;
                }
                shiftHeld = e.isShiftDown();
                currentPoint = pt;

                if (currentTool == ToolType.PENCIL || currentTool == ToolType.ERASER) {
                    DrawAction segment = createAction(lastPoint.x, lastPoint.y, pt.x, pt.y);
                    commitLocalAction(segment);
                    lastPoint = pt;
                } else {
                    // Live shape preview is drawn in paintComponent without modifying canvasImage yet
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!dragging || e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                Point pt = clampPoint(e.getPoint());
                shiftHeld = e.isShiftDown();

                if (currentTool == ToolType.LINE
                        || currentTool == ToolType.RECTANGLE
                        || currentTool == ToolType.OVAL) {
                    Point adjusted = adjustForShift(startPoint, pt, currentTool, shiftHeld);
                    DrawAction shape = createAction(startPoint.x, startPoint.y, adjusted.x, adjusted.y);
                    commitLocalAction(shape);
                }
                dragging = false;
                startPoint = null;
                lastPoint = null;
                currentPoint = null;
                repaint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                Point pt = clampPoint(e.getPoint());
                notifyCursor(pt.x, pt.y);
            }
        };

        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    private Point clampPoint(Point p) {
        int x = Math.max(0, Math.min(CANVAS_WIDTH - 1, p.x));
        int y = Math.max(0, Math.min(CANVAS_HEIGHT - 1, p.y));
        return new Point(x, y);
    }

    private Point adjustForShift(Point start, Point end, ToolType tool, boolean shift) {
        if (!shift) {
            return end;
        }
        int dx = end.x - start.x;
        int dy = end.y - start.y;
        if (tool == ToolType.RECTANGLE || tool == ToolType.OVAL) {
            int size = Math.max(Math.abs(dx), Math.abs(dy));
            int sx = dx >= 0 ? start.x + size : start.x - size;
            int sy = dy >= 0 ? start.y + size : start.y - size;
            return clampPoint(new Point(sx, sy));
        }
        if (tool == ToolType.LINE) {
            if (Math.abs(dx) > Math.abs(dy) * 2) {
                return new Point(end.x, start.y);
            }
            if (Math.abs(dy) > Math.abs(dx) * 2) {
                return new Point(start.x, end.y);
            }
            int size = Math.max(Math.abs(dx), Math.abs(dy));
            return clampPoint(new Point(
                    dx >= 0 ? start.x + size : start.x - size,
                    dy >= 0 ? start.y + size : start.y - size));
        }
        return end;
    }

    private DrawAction createAction(int x1, int y1, int x2, int y2) {
        int rgb = currentTool == ToolType.ERASER ? Theme.CANVAS_BG.getRGB() : currentColor.getRGB();
        return new DrawAction(currentTool, x1, y1, x2, y2, rgb, strokeWidth, username);
    }

    private void commitLocalAction(DrawAction action) {
        renderActionToBuffer(action);
        repaint();
        if (drawListener != null) {
            drawListener.onDrawActionCreated(action);
        }
    }

    public void applyRemoteAction(DrawAction action) {
        renderActionToBuffer(action);
        repaint();
    }

    public void replayHistory(List<DrawAction> history) {
        fillWhite();
        Graphics2D g2 = canvasImage.createGraphics();
        try {
            for (DrawAction action : history) {
                renderAction(g2, action);
            }
        } finally {
            g2.dispose();
        }
        repaint();
    }

    public void clearLocal() {
        fillWhite();
        repaint();
    }

    private void renderActionToBuffer(DrawAction action) {
        Graphics2D g2 = canvasImage.createGraphics();
        try {
            renderAction(g2, action);
        } finally {
            g2.dispose();
        }
    }

    private void renderAction(Graphics2D g2, DrawAction action) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        Color drawColor = action.getToolType() == ToolType.ERASER ? Theme.CANVAS_BG : action.getColor();
        g2.setColor(drawColor);
        g2.setStroke(new BasicStroke(
                action.getStrokeWidth(),
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));

        int x1 = action.getX1();
        int y1 = action.getY1();
        int x2 = action.getX2();
        int y2 = action.getY2();

        switch (action.getToolType()) {
            case PENCIL:
            case ERASER:
            case LINE:
                g2.drawLine(x1, y1, x2, y2);
                break;
            case RECTANGLE:
                g2.drawRect(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1));
                break;
            case OVAL:
                g2.drawOval(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1));
                break;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.drawImage(canvasImage, 0, 0, null);

        if (dragging && startPoint != null && currentPoint != null
                && (currentTool == ToolType.LINE
                || currentTool == ToolType.RECTANGLE
                || currentTool == ToolType.OVAL)) {
            Graphics2D g2 = (Graphics2D) g.create();
            Point adjusted = adjustForShift(startPoint, currentPoint, currentTool, shiftHeld);
            DrawAction preview = createAction(startPoint.x, startPoint.y, adjusted.x, adjusted.y);
            renderAction(g2, preview);
            g2.dispose();
        }
    }

    /**
     * Exports the current whiteboard image as a clean RGB PNG file.
     */
    public void saveAsPng(File file) throws IOException {
        BufferedImage rgbCopy = new BufferedImage(CANVAS_WIDTH, CANVAS_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = rgbCopy.createGraphics();
        g2.setColor(Theme.CANVAS_BG);
        g2.fillRect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT);
        g2.drawImage(canvasImage, 0, 0, null);
        g2.dispose();

        if (!ImageIO.write(rgbCopy, "png", file)) {
            throw new IOException("PNG image writer is unavailable.");
        }
    }

    private void notifyCursor(int x, int y) {
        if (drawListener != null) {
            drawListener.onCursorMoved(x, y);
        }
    }

    public void setDrawListener(DrawListener drawListener) {
        this.drawListener = drawListener;
    }

    public ToolType getCurrentTool() {
        return currentTool;
    }

    public void setCurrentTool(ToolType currentTool) {
        this.currentTool = currentTool;
    }

    public Color getCurrentColor() {
        return currentColor;
    }

    public void setCurrentColor(Color currentColor) {
        this.currentColor = currentColor;
    }

    public float getStrokeWidth() {
        return strokeWidth;
    }

    public void setStrokeWidth(float strokeWidth) {
        this.strokeWidth = strokeWidth;
    }
}
