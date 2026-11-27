package com.inkgrid.ui;

import com.inkgrid.model.ToolType;

import javax.swing.ImageIcon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates crisp anti-aliased vector icons for the InkGrid application logo,
 * window/taskbar icon sizes, and whiteboard toolbar actions.
 */
public final class IconFactory {

    private IconFactory() {
    }

    /**
     * Renders the custom InkGrid logo at the requested square pixel dimension.
     */
    public static BufferedImage createAppIcon(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        float s = size;
        float pad = s * 0.06f;
        float arc = s * 0.24f;

        // Cobalt-to-indigo gradient badge
        GradientPaint bgGrad = new GradientPaint(
                0, 0, new Color(37, 99, 235),
                s, s, new Color(79, 70, 229));
        g2.setPaint(bgGrad);
        g2.fill(new RoundRectangle2D.Float(pad, pad, s - 2 * pad, s - 2 * pad, arc, arc));

        // Subtle inner border highlight
        g2.setColor(new Color(255, 255, 255, 55));
        g2.setStroke(new BasicStroke(Math.max(1f, s * 0.03f)));
        g2.draw(new RoundRectangle2D.Float(pad, pad, s - 2 * pad, s - 2 * pad, arc, arc));

        // Subtle 2x2 internal grid representing collaborative canvas grid
        g2.setColor(new Color(255, 255, 255, 42));
        g2.setStroke(new BasicStroke(Math.max(1f, s * 0.025f)));
        float innerStart = s * 0.22f;
        float innerEnd = s * 0.78f;
        g2.drawLine(Math.round(s * 0.40f), Math.round(innerStart), Math.round(s * 0.40f), Math.round(innerEnd));
        g2.drawLine(Math.round(s * 0.60f), Math.round(innerStart), Math.round(s * 0.60f), Math.round(innerEnd));
        g2.drawLine(Math.round(innerStart), Math.round(s * 0.40f), Math.round(innerEnd), Math.round(s * 0.40f));
        g2.drawLine(Math.round(innerStart), Math.round(s * 0.60f), Math.round(innerEnd), Math.round(s * 0.60f));

        // Flowing amber ink wave across bottom
        g2.setColor(new Color(251, 191, 36));
        g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.075f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D wave = new Path2D.Float();
        wave.moveTo(s * 0.22f, s * 0.72f);
        wave.curveTo(s * 0.36f, s * 0.56f, s * 0.48f, s * 0.80f, s * 0.66f, s * 0.65f);
        g2.draw(wave);

        // Crisp white angled stylus pen
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.09f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D penBody = new Path2D.Float();
        penBody.moveTo(s * 0.34f, s * 0.58f);
        penBody.lineTo(s * 0.72f, s * 0.22f);
        g2.draw(penBody);

        // Pen nib tip pointing to wave start
        Path2D nib = new Path2D.Float();
        nib.moveTo(s * 0.23f, s * 0.69f);
        nib.lineTo(s * 0.31f, s * 0.53f);
        nib.lineTo(s * 0.39f, s * 0.61f);
        nib.closePath();
        g2.fill(nib);

        g2.dispose();
        return img;
    }

    /**
     * Provides multiple icon resolutions so Windows selects the sharpest size
     * for title bars, Alt+Tab, and the taskbar.
     */
    public static List<Image> getAppIconImages() {
        int[] sizes = {16, 24, 32, 48, 64, 128};
        List<Image> icons = new ArrayList<>(sizes.length);
        for (int size : sizes) {
            icons.add(createAppIcon(size));
        }
        return icons;
    }

    public static ImageIcon createToolIcon(ToolType tool, Color color, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        int m = Math.max(3, size / 6);
        int end = size - m;

        switch (tool) {
            case PENCIL:
                g2.drawLine(m + 1, end - 1, end - 2, m + 2);
                g2.drawLine(end - 5, m + 1, end - 1, m + 5);
                Path2D tip = new Path2D.Float();
                tip.moveTo(m, end);
                tip.lineTo(m + 2, end - 5);
                tip.lineTo(m + 5, end - 2);
                tip.closePath();
                g2.fill(tip);
                break;
            case LINE:
                g2.drawLine(m, end, end, m);
                g2.fillOval(m - 2, end - 2, 4, 4);
                g2.fillOval(end - 2, m - 2, 4, 4);
                break;
            case RECTANGLE:
                g2.drawRoundRect(m, m + 2, size - 2 * m, size - 2 * m - 4, 3, 3);
                break;
            case OVAL:
                g2.drawOval(m, m + 1, size - 2 * m, size - 2 * m - 2);
                break;
            case ERASER:
                g2.drawRoundRect(m + 1, m + 3, size - 2 * m - 2, size - 2 * m - 6, 4, 4);
                g2.drawLine(size / 2, m + 3, size / 2, end - 3);
                break;
        }

        g2.dispose();
        return new ImageIcon(img);
    }

    public static ImageIcon createActionIcon(String kind, Color color, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        int m = 3;
        int w = size - 2 * m;

        if ("clear".equals(kind)) {
            g2.drawLine(m + 1, m + 3, size - m - 1, m + 3);
            g2.drawLine(size / 2 - 2, m + 1, size / 2 + 2, m + 1);
            g2.drawRect(m + 3, m + 3, w - 6, w - 4);
            g2.drawLine(size / 2 - 2, m + 6, size / 2 - 2, size - m - 3);
            g2.drawLine(size / 2 + 2, m + 6, size / 2 + 2, size - m - 3);
        } else if ("save".equals(kind)) {
            g2.drawRoundRect(m, m, w, w, 3, 3);
            g2.drawRect(m + 3, m, w - 6, 5);
            g2.drawRect(m + 3, size - m - 6, w - 6, 6);
        } else if ("palette".equals(kind)) {
            g2.drawOval(m, m, w, w);
            g2.fillOval(m + 3, m + 4, 3, 3);
            g2.fillOval(size / 2, m + 3, 3, 3);
            g2.fillOval(size - m - 6, size / 2 - 1, 3, 3);
        } else if ("users".equals(kind)) {
            g2.drawOval(size / 2 - 3, m + 1, 6, 6);
            g2.drawArc(m + 2, m + 8, w - 4, 7, 0, 180);
        }

        g2.dispose();
        return new ImageIcon(img);
    }
}
