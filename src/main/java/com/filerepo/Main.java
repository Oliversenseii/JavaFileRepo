package com.filerepo;

import com.filerepo.controller.RepositoryController;
import com.filerepo.view.MainWindow;

import javax.swing.*;

/**
 * Entry point.
 *
 * Boots the MVC triad:
 *   1. Controller (owns Model, loads saved state)
 *   2. View       (MainWindow, wired to Controller)
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}

            RepositoryController controller = new RepositoryController();
            new MainWindow(controller).setVisible(true);
        });
    }
}
