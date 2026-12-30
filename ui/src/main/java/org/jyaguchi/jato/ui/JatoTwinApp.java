package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.JatoRegistry;
import org.jyaguchi.jato.core.LocalLabRepository;
import org.jyaguchi.jato.core.design.DesignRepository;
import org.jyaguchi.jato.core.lab.AssemblyRepository;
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
        var designs=new DesignRepository(path.resolveSibling("design-profiles.local.properties"));
        var scenes=new CultureScenes(path.resolveSibling("culture-scenes.png"));
        var lab=new LocalLabRepository(path.resolveSibling("lab-settings.local.properties"));
        var assemblies=new AssemblyRepository(path.resolveSibling("assembly-studio.local.properties"));
        var artwork=new PartArtwork(path.resolveSibling("lab-parts-atlas.png"));
        LocalUI.load(path.toAbsolutePath().getParent());
        if(GraphicsEnvironment.isHeadless())throw new IllegalStateException("A desktop display is required. Headless verification is available.");
        SwingUtilities.invokeLater(()->{
            StudioTheme.install();
            JFrame window=new JFrame("Aamako Jato v2.0.0-dev.27 | AJ-M02-S02L4E | Global JatoTwin Console");
            FleetConsole console=new FleetConsole(registry,config,true,designs,scenes,lab,assemblies,artwork);
            window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            window.addWindowListener(new WindowAdapter(){@Override public void windowClosed(WindowEvent e){console.close();}});
            var menu=LocalUI.menu(console);
            ProfileSettings.install(menu,console,path.toAbsolutePath().getParent());
            window.setJMenuBar(menu);
            window.setContentPane(console);window.setMinimumSize(new Dimension(950,620));
            Rectangle bounds=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setSize(Math.min(1640,bounds.width),Math.min(940,bounds.height));
            window.setLocationRelativeTo(null);window.setVisible(true);
        });
    }
}
