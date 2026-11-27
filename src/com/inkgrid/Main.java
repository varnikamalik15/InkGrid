package com.inkgrid;

import com.inkgrid.ui.StartupDialog;
import com.inkgrid.ui.Theme;

import javax.swing.SwingUtilities;

/**
 * Application entry point for InkGrid — LAN Collaborative Whiteboard.
 */
public class Main {

    public static void main(String[] args) {
        Theme.installLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            StartupDialog launcher = new StartupDialog();
            launcher.setVisible(true);
        });
    }
}
