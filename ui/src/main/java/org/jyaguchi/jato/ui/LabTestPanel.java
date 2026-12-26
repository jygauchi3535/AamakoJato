package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.core.lab.*;
import org.jyaguchi.jato.core.lab.AssemblyGraph.*;
import org.jyaguchi.jato.twin.*;
import org.jyaguchi.jato.acoustics.GrainProfile;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Locale;
import java.util.function.Supplier;

/** Test sandbox controls. State and configuration never reach an operational device session. */
final class LabTestPanel extends JPanel {
    private final SimulationConfig config;
    private final Supplier<AssemblyGraph> graph;
    private final Runnable refresh;
    private final java.util.function.Consumer<AssemblySimulationPlan.Result> diagnostics;
    private final JButton start=new JButton("Start test"),stop=new JButton("Stop test"),reset=new JButton("Reset test");
    private final JSpinner rpm,load;
    private final JComboBox<GrainProfile> material=new JComboBox<>(GrainProfile.values());
    private final JComboBox<GrindingFineness> fineness=new JComboBox<>(GrindingFineness.values());
    private final JLabel values=new JLabel(),channels=new JLabel(),message=new JLabel("Check assembly or start a graph-driven test. No physical output.");
    private final JComboBox<JatoSimulator.Preset> preset=new JComboBox<>(JatoSimulator.Preset.values());
    private final JButton view=new JButton("View collection");
    private JatoArtwork art;
    private AssemblyTest test;
    LabTestPanel(SimulationConfig config,Supplier<AssemblyGraph> graph,Runnable refresh,java.util.function.Consumer<AssemblySimulationPlan.Result> diagnostics){
        this.config=config;this.graph=graph;this.refresh=refresh;this.diagnostics=diagnostics;
        setLayout(new BorderLayout(0,2));setBackground(new Color(229,240,245));setBorder(new EmptyBorder(4,10,5,10));setName("labTestPanel");
        var options=new JPanel(new FlowLayout(FlowLayout.LEFT,6,1));options.setOpaque(false);
        JLabel heading=new JLabel("Design simulation");heading.setFont(heading.getFont().deriveFont(Font.BOLD,13f));options.add(heading);
        start.setIcon(new JatoIcons("Commands"));start.setName("labTestStart");stop.setName("labTestStop");reset.setName("labTestReset");
        options.add(start);options.add(stop);options.add(reset);
        rpm=new JSpinner(new SpinnerNumberModel(config.targetRpm(),Math.min(1.0,config.targetRpm()),config.maxTargetRpm(),5.0));
        load=new JSpinner(new SpinnerNumberModel(config.initialGrainKg()>0?config.initialGrainKg():Math.min(.1,config.maxGrainKg()),0.0,config.maxGrainKg(),.1));
        rpm.setName("labTestRPM");load.setName("labTestGrain");material.setName("labTestMaterial");fineness.setName("labTestFineness");
        rpm.setPreferredSize(new Dimension(68,26));load.setPreferredSize(new Dimension(68,26));fineness.setSelectedItem(GrindingFineness.MEDIUM);
        options.add(new JLabel("rpm"));options.add(rpm);options.add(new JLabel("kg"));options.add(load);options.add(material);
        JPanel swatch=new JPanel(){@Override protected void paintComponent(Graphics g){super.paintComponent(g);GrainAppearance.paint((Graphics2D)g,new java.awt.geom.RoundRectangle2D.Double(1,1,getWidth()-2,getHeight()-2,6,6),1,1,getWidth()-2,getHeight()-2,1,(GrainProfile)material.getSelectedItem());}};
        swatch.setName("labMaterialSample");swatch.setPreferredSize(new Dimension(56,25));swatch.setToolTipText("Illustrative grain appearance");material.addActionListener(e->swatch.repaint());options.add(swatch);options.add(fineness);add(options,BorderLayout.NORTH);
        var result=new JPanel(new FlowLayout(FlowLayout.LEFT,14,1));result.setOpaque(false);values.setName("labTestValues");values.setFont(values.getFont().deriveFont(Font.BOLD,13f));result.add(values);channels.setName("labTestChannels");result.add(channels);add(result,BorderLayout.CENTER);
        message.setName("labTestMessage");message.setForeground(new Color(55,89,108));var bottom=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));bottom.setOpaque(false);
        preset.removeItem(JatoSimulator.Preset.TRADITIONAL);
        LocalUI.combo(preset);LocalUI.combo(material);LocalUI.combo(fineness);
        bottom.add(preset);bottom.add(view);bottom.add(message);add(bottom,BorderLayout.SOUTH);
        view.addActionListener(e->{
            if(test==null)return;
            if(art!=null){SwingUtilities.getWindowAncestor(art).toFront();return;}
            var dialog=new JDialog(SwingUtilities.getWindowAncestor(this),"S02H  /  Assembly test");
            art=new JatoArtwork(()->test.snapshot(),org.jyaguchi.jato.core.design.DesignProfile::defaults,()->"Nepal",()->test.profile(),config.maxGrainKg(),new CultureScenes());
            dialog.setContentPane(art);dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            dialog.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent event){if(dialog.getContentPane()==art)art=null;}});
            dialog.pack();dialog.setLocationRelativeTo(this);dialog.setVisible(true);
        });
        start.addActionListener(e->start());stop.addActionListener(e->{if(test!=null&&test.stop()){message.setText("Decelerating the isolated virtual design.");refreshView();}});
        reset.addActionListener(e->clear("Test reset. Adjust scenario and start again."));
        refreshView();
    }
    AssemblyTest test(){return test;}
    private void start(){
        if(test==null){
            var design=graph.get();var result=AssemblySimulationPlan.compile(design);diagnostics.accept(result);
            if(!result.runnable()){message.setText("BLOCKED — "+result.errors().getFirst());refreshView();return;}
            try{
                rpm.commitEdit();load.commitEdit();
                test=new AssemblyTest(design,config,((Number)rpm.getValue()).doubleValue(),((Number)load.getValue()).doubleValue(),(GrainProfile)material.getSelectedItem(),(GrindingFineness)fineness.getSelectedItem());
            test.selectPreset((JatoSimulator.Preset)preset.getSelectedItem());
            }catch(Exception e){message.setText("BLOCKED — "+e.getMessage());refreshView();return;}
        }
        if(test.start()){message.setText("Running this graph in an isolated synthetic process model.");refreshView();}
    }
    void invalidate(String reason){if(test!=null)clear(reason);}
    private void clear(String reason){if(art!=null){SwingUtilities.getWindowAncestor(art).dispose();art=null;}test=null;message.setText(reason);refreshView();}
    void advance(){
        if(test==null)return;
        var prior=test.snapshot().state();if(!test.stationary())test.advance(.05);
        var now=test.snapshot().state();
        if(now!=prior&&now==JatoSimulator.State.COMPLETED)message.setText("Completed. Restart repeats the same virtual batch; Reset changes scenario.");
        if(now!=prior&&now==JatoSimulator.State.STOPPED)message.setText("Stopped. Resume preserves remaining grain.");
        if(now!=prior||!test.stationary())refreshView();
    }
    private void refreshView(){
        boolean exists=test!=null;view.setEnabled(exists);preset.setEnabled(!exists);if(art!=null)art.repaint();
        rpm.setEnabled(!exists);load.setEnabled(!exists);material.setEnabled(!exists);fineness.setEnabled(!exists);
        start.setEnabled(!exists||test.canStart());stop.setEnabled(exists&&test.canStop());reset.setEnabled(exists);
        if(!exists){start.setText("Start test");values.setText("READY · No test running");channels.setText("Synthetic results only");}
        else{
            var s=test.snapshot();start.setText(s.state()==JatoSimulator.State.COMPLETED?"Restart test":s.state()==JatoSimulator.State.STOPPED?"Resume test":"Start test");
            values.setText(String.format(Locale.ROOT,"%s  |  %.1f rpm  |  %.2f kg  |  %.2f A  |  %.3f Wh  |  %.1f s",s.state(),s.rpm(),s.remainingKg(),s.currentA(),s.energyWh(),s.elapsedSeconds()));
            channels.setText(String.format(Locale.ROOT,"RPM sensor: %s · Load sensor: %s · Acoustic: %s · Client route: %s",test.sensorAvailable(Part.RPM)?String.format(Locale.ROOT,"%.1f",s.rpm()):"—",test.sensorAvailable(Part.LOAD)?String.format(Locale.ROOT,"%.2f kg",s.remainingKg()):"—",test.sensorAvailable(Part.MIC)?"linked":"—",test.networkAvailable()?"linked":"—"));
            channels.setToolTipText("Connected synthetic channels and conceptual route only; no real measurements or network traffic.");
        }
        refresh.run();
    }
}
