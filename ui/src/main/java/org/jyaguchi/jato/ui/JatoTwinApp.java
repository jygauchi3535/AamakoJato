package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.twin.JatoSimulator;
import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;

public final class JatoTwinApp {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Pass the simulation properties file. Live devices are unsupported.");
        var config = SimulationConfig.load(Path.of(args[0]));
        if (GraphicsEnvironment.isHeadless()) throw new IllegalStateException("A desktop display is required. Use the headless verification script for tests.");
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("Aamako Jato v2.0 | JatoTwin");
            var dashboard = new TwinDashboard(new JatoSimulator(config), true);
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setContentPane(dashboard);
            window.setMinimumSize(new Dimension(920, 640));
            window.setSize(1220, 820);
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
