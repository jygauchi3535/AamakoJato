package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.JatoRegistry;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;

public final class JatoTwinApp {
    public static void main(String[] args)throws Exception{
        if(args.length!=1&&args.length!=2)throw new IllegalArgumentException("Pass simulation properties [demo registry properties]. Live devices are unsupported.");
        Path path=Path.of(args[0]);
        var config=SimulationConfig.load(path);
        var registry=JatoRegistry.load(args.length==2?Path.of(args[1]):path.resolveSibling("fleet-demo.properties"));
        if(GraphicsEnvironment.isHeadless())throw new IllegalStateException("A desktop display is required. Headless verification is available.");
        SwingUtilities.invokeLater(()->{
            JFrame window=new JFrame("Aamako Jato v2.0 | Global JatoTwin Console");
            FleetConsole console=new FleetConsole(registry,config,true);
            window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            window.addWindowListener(new WindowAdapter(){@Override public void windowClosed(WindowEvent e){console.close();}});
            window.setContentPane(console);window.setMinimumSize(new Dimension(950,620));
            Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setSize(Math.min(1370,bounds.width),Math.min(900,bounds.height));
            window.setLocationRelativeTo(null);window.setVisible(true);
        });
    }
}
