package com.inkgrid.model;

/**
 * Drawing tools supported by the InkGrid collaborative whiteboard.
 */
public enum ToolType {
    PENCIL("Pencil", "P"),
    LINE("Line", "L"),
    RECTANGLE("Rectangle", "R"),
    OVAL("Circle / Oval", "O"),
    ERASER("Eraser", "E");

    private final String displayName;
    private final String shortcutKey;

    ToolType(String displayName, String shortcutKey) {
        this.displayName = displayName;
        this.shortcutKey = shortcutKey;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getShortcutKey() {
        return shortcutKey;
    }
}
