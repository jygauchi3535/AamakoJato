package org.jyaguchi.jato.ui;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;
import org.jyaguchi.jato.core.design.DesignProfile.Theme;

/** Inline playback settings shared across Digital Twins, Commands and Design. */
final class CultureControls extends JPanel{
    private final CultureScenes scenes;
    private final Supplier<Theme> theme;
    private final Runnable refresh;
    private final JLabel status=new JLabel();
    private final JCheckBox auto=new JCheckBox("Auto");
    private final JSpinner seconds=new JSpinner(new SpinnerNumberModel(6,3,180,1));
    private final JButton next=new JButton("Next scene");
    private boolean syncing;
    CultureControls(CultureScenes scenes,Supplier<Theme> theme,Runnable refresh,String name){
        this.scenes=scenes;this.theme=theme;this.refresh=refresh;setOpaque(false);setLayout(new FlowLayout(FlowLayout.RIGHT,6,0));
        status.setFont(status.getFont().deriveFont(Font.BOLD,12f));status.setForeground(new Color(77,104,118));status.setName(name+"SceneStatus");
        auto.setOpaque(false);auto.setName(name+"Auto");auto.setToolTipText("Automatically change cultural scenery, independent of motor state");
        seconds.setName(name+"Seconds");seconds.setPreferredSize(new Dimension(63,28));seconds.setToolTipText("Seconds per cultural scene (3–180)");
        next.setName(name+"Next");next.setIcon(new JatoIcons("Events"));
        add(status);add(auto);add(seconds);add(new JLabel("s"));add(next);
        auto.addActionListener(e->apply());seconds.addChangeListener(e->apply());next.addActionListener(e->{scenes.nextScene();refresh.run();sync();});sync();
    }
    private void apply(){
        if(syncing)return;
        try{scenes.configure(auto.isSelected(),((Number)seconds.getValue()).intValue());refresh.run();sync();}
        catch(Exception e){sync();status.setText("Settings not saved");status.setToolTipText(e.getMessage());}
    }
    void sync(){
        syncing=true;try{
            var p=scenes.presentation();boolean cultural=theme.get()!=Theme.TECHNICAL&&scenes.sceneCount()>1;
            status.setText(scenes.status(theme.get()));auto.setSelected(p.rotate());
            if(((Number)seconds.getValue()).intValue()!=p.seconds())seconds.setValue(p.seconds());
            next.setEnabled(cultural);auto.setEnabled(cultural);seconds.setEnabled(cultural);
        }finally{syncing=false;}
    }
}
