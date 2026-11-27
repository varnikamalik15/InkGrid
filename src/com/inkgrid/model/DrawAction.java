package com.inkgrid.model;

import java.awt.Color;
import java.io.Serializable;

/**
 * Immutable serializable model representing a single drawing stroke or shape
 * synchronized between the whiteboard server and all connected clients.
 */
public class DrawAction implements Serializable {

    private static final long serialVersionUID = 1L;

    private final ToolType toolType;
    private final int x1;
    private final int y1;
    private final int x2;
    private final int y2;
    private final int colorRgb;
    private final float strokeWidth;
    private final String author;

    public DrawAction(
            ToolType toolType,
            int x1,
            int y1,
            int x2,
            int y2,
            int colorRgb,
            float strokeWidth,
            String author) {
        this.toolType = toolType;
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.colorRgb = colorRgb;
        this.strokeWidth = strokeWidth;
        this.author = author;
    }

    public ToolType getToolType() {
        return toolType;
    }

    public int getX1() {
        return x1;
    }

    public int getY1() {
        return y1;
    }

    public int getX2() {
        return x2;
    }

    public int getY2() {
        return y2;
    }

    public int getColorRgb() {
        return colorRgb;
    }

    public Color getColor() {
        return new Color(colorRgb, true);
    }

    public float getStrokeWidth() {
        return strokeWidth;
    }

    public String getAuthor() {
        return author;
    }
}
