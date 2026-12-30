package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.twin.JatoSimulator;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.core.JatoRegistry;
import org.jyaguchi.jato.acoustics.GrainProfile;
import org.jyaguchi.jato.core.GrindingFineness;
import org.jyaguchi.jato.core.design.*;
import java.util.UUID;
import org.jyaguchi.jato.twin.JatoSimulator.Snapshot;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayDeque;
import java.util.Locale;

public final class TwinDashboard extends JPanel {
    private static final Color BG = new Color(240,243,246), NAVY = new Color(23,41,56);
    private static final Color PANEL = new Color(29,52,68), INK = new Color(29,45,58);
    private static final Color MUTED = new Color(92,112,123), TEAL = new Color(32,116,101);
    private final JatoBinding model;
    private final JLabel modeBadge=label("",12,true,new Color(119,69,24));
    private final CultureControls cultureControls;
    private final JLabel bindingLabel=label("",12,false,MUTED);
    private final JButton bind=button("Bind demo endpoint",new Color(225,232,235),INK);
    private final JButton unbind=button("Unbind",new Color(225,232,235),INK);
    private final JComboBox<GrainProfile> profile=new JComboBox<>(GrainProfile.values());
    private final JComboBox<GrindingFineness> fineness=new JComboBox<>(GrindingFineness.values());
    private long displayedBatch;
    private JatoBinding.Mode displayedMode;
    private JatoBinding.OperationMode displayedOperation;
    private JatoSimulator.State displayedState;
    private boolean updatingRecipe;
    private final JLabel state = label("", 20, true, INK);
    private final JLabel requested = label("", 13, false, MUTED);
    private final JLabel batchNoticeLabel=label("",13,true,TEAL);
    private final JLabel message = label("Ready to test. No hardware connection.", 13, false, MUTED);
    private final JLabel[] values = new JLabel[6];
    private final JButton start = button("Start simulation", TEAL, Color.WHITE);
    private final JButton stop = button("Stop simulation", new Color(169,73,63), Color.WHITE);
    private final JButton reload = button("Reload grain / reset", new Color(225,232,235), INK);
    private final JSpinner mass;
    private final JComboBox<JatoSimulator.Preset> preset=new JComboBox<>(JatoSimulator.Preset.values());
    private final JLabel output=new JLabel();
    private final JatoArtwork grinder;
    private final DesignRepository designs;
    private final CultureScenes scenes;
    private final JPanel center=new JPanel(new GridLayout(1,2,14,0));
    private final JPanel detailPanel;
    private DesignProfile.Layout shownLayout;
    private final TracePanel trace = new TracePanel();
    private final ArrayDeque<Double> history = new ArrayDeque<>();
    private int ticks;

    public TwinDashboard(JatoSimulator simulation, boolean animate) {
        this(new JatoBinding(new JatoRegistry.Descriptor("JATO-SIM-TEST", UUID.fromString("7ca3cd57-1cee-4ca8-b105-a52369d60001"), "TWIN-SIM-TEST", UUID.fromString("7ca3cd57-1cee-4ca8-b105-a52369d60002"), "Virtual", "Standalone test", "", false), simulation, e->{}),animate);
    }
    public TwinDashboard(JatoBinding model, boolean animate) {this(model,animate,new DesignRepository(),new CultureScenes());}
    public TwinDashboard(JatoBinding model, boolean animate,DesignRepository designs,CultureScenes scenes) {
        this.model = model;this.designs=designs;this.scenes=scenes;
        setLayout(new BorderLayout(14,10));
        setBackground(BG);
        setBorder(new EmptyBorder(10,14,10,14));
        setPreferredSize(new Dimension(1160,665));
        cultureControls=new CultureControls(scenes,()->designs.get(model.descriptor().uuid()).proposed().theme().resolve(model.descriptor().country()),this::refreshCulture,"culture");
        add(header(), BorderLayout.NORTH);
        grinder = new JatoArtwork(model::snapshot,()->designs.get(model.descriptor().uuid()).proposed(),()->model.descriptor().country(),model::profile,model.config().maxGrainKg(),scenes);
        grinder.setBenchMode(model::isPhysicalMode);
        grinder.setName("cultureArtwork");center.setOpaque(false);detailPanel=details();
        center.add(grinder);center.add(detailPanel);
        add(center,BorderLayout.CENTER);
        JPanel controls = new JPanel(new BorderLayout(10,8)); controls.setOpaque(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); actions.setOpaque(false);
        actions.add(start); actions.add(stop); actions.add(label("Grain load (kg)",13,true,INK));
        mass = new JSpinner(new SpinnerNumberModel(model.snapshot().initialKg(),0.0,model.config().maxGrainKg(),0.1));
        mass.setPreferredSize(new Dimension(85,34)); actions.add(mass); actions.add(reload);
        actions.add(label("Material",13,true,INK));profile.setName("twinMaterial");profile.setSelectedItem(model.profile());actions.add(profile);
        actions.add(label("Fineness",13,true,INK));fineness.setSelectedItem(model.fineness());actions.add(fineness);
        JButton readStory=button("Story",new Color(225,232,235),INK);actions.add(readStory);
        readStory.addActionListener(e->{
            var p=designs.get(model.descriptor().uuid()).proposed();var n=scenes.narrative(p.theme().resolve(model.descriptor().country()));
            String text=n.supplied()?n.title()+"\nContributor: "+n.author()+"\nSource: "+n.source()+"\n\n"+n.text():p.culturalStory(model.descriptor().country())+"\n\nAdd expert history through Settings.";
            JTextArea body=new JTextArea(text,14,46);body.setEditable(false);body.setLineWrap(true);body.setWrapStyleWord(true);body.setCaretPosition(0);
            JOptionPane.showMessageDialog(this,new JScrollPane(body),"Cultural narrative — selected scene",JOptionPane.INFORMATION_MESSAGE);
        });
        var row=new JPanel(new FlowLayout(FlowLayout.LEFT,9,0));row.setOpaque(false);
        LocalUI.combo(preset);LocalUI.combo(profile);LocalUI.combo(fineness);
        preset.setName("twinPreset");preset.setSelectedItem(model.snapshot().preset());
        preset.addActionListener(e->{if(!updatingRecipe){model.selectPreset((JatoSimulator.Preset)preset.getSelectedItem());refresh();}});
        row.add(label("Model",13,true,INK));row.add(preset);row.add(output);controls.add(row,BorderLayout.NORTH);
        controls.add(actions,BorderLayout.CENTER);
        JPanel notices=new JPanel(new BorderLayout());notices.setOpaque(false);notices.add(message,BorderLayout.NORTH);
        batchNoticeLabel.setName("twin-batch-notice");batchNoticeLabel.setBorder(new EmptyBorder(6,8,6,8));batchNoticeLabel.setOpaque(true);batchNoticeLabel.setBackground(new Color(222,244,235));
        notices.add(batchNoticeLabel,BorderLayout.CENTER);controls.add(notices,BorderLayout.SOUTH);
        add(controls,BorderLayout.SOUTH);
        start.addActionListener(e -> {
            var prior=model.snapshot().state();
            if(model.start())message.setText(model.isPhysicalMode()?"Relay ON queued; awaiting device report.":prior==JatoSimulator.State.COMPLETED?"Previous virtual load reloaded; new batch starting.":prior==JatoSimulator.State.STOPPED?"Resuming remaining virtual load.":"Simulation start accepted; virtual speed is ramping up.");
            refresh();
        });
        stop.addActionListener(e -> { if(model.stop()) message.setText(model.isPhysicalMode()?"Relay OFF queued; awaiting device report.":model.isStationary()?"Pending interaction start cancelled.":"Simulation stop accepted; virtual motor is slowing."); refresh(); });
        reload.addActionListener(e -> { if(model.reload(((Number)mass.getValue()).doubleValue())) {
            history.clear(); ticks=0; LocalUI.bind(message,"Virtual grain reloaded; synthetic counters reset."); } refresh(); });
        profile.addActionListener(e->{if(!updatingRecipe&&model.selectProfile((GrainProfile)profile.getSelectedItem())){LocalUI.bind(message,"Synthetic material profile changed.");grinder.repaint();}});
        fineness.addActionListener(e->{if(!updatingRecipe&&model.selectFineness((GrindingFineness)fineness.getSelectedItem()))LocalUI.bind(message,"Synthetic fineness changed; no physical stone-gap adjustment.");});
        bind.addActionListener(e->{if(model.bind()){history.clear();mass.setValue(model.snapshot().initialKg());LocalUI.bind(message,"Bound to a local emulated endpoint only. No start requested.");}refresh();});
        unbind.addActionListener(e->{if(model.unbind()){history.clear();mass.setValue(model.snapshot().initialKg());LocalUI.bind(message,"Unassigned virtual simulation restored.");}refresh();});
        history.add(model.snapshot().rpm());
        refresh();
        if (animate) {
            Timer timer = new Timer(50,e -> advanceFrame());
            timer.start();
        }
    }

    /** Advances one fixed synthetic frame. Called on the Swing event dispatch thread. */
    public void advanceFrame() {
        if (!SwingUtilities.isEventDispatchThread()) throw new IllegalStateException("Update on the Swing event dispatch thread.");
        model.advance(.05);
        displayFrame();
    }

    /** Immediate view refresh after a command, without sampling history or advancing time. */
    public void refreshView(){refresh();}
    public void displayFrame(){
        if (++ticks % 4 == 0) {
            history.add(model.snapshot().rpm());
            if (history.size()>140) history.removeFirst();
        }
        refresh();
    }

    private JPanel header() {
        JPanel h = new JPanel(new BorderLayout()); h.setOpaque(false);
        JPanel text = new JPanel(); text.setOpaque(false); text.setLayout(new BoxLayout(text,BoxLayout.Y_AXIS));
        text.add(label(model.descriptor().id(),23,true,INK)); text.add(label(model.descriptor().twinId()+"  /  local synthetic state",13,false,MUTED));
        h.add(text,BorderLayout.WEST);
        modeBadge.setOpaque(true);modeBadge.setBackground(new Color(249,232,202));modeBadge.setBorder(new EmptyBorder(8,10,8,10));
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));right.setOpaque(false);
        right.add(cultureControls);right.add(modeBadge);h.add(right,BorderLayout.EAST);return h;
    }

    private JPanel details() {
        JPanel p = new JPanel(new BorderLayout(0,9)); p.setOpaque(false);
        JPanel top = new JPanel(new GridLayout(1,2,12,0)); top.setBackground(Color.WHITE); top.setBorder(new EmptyBorder(8,13,8,13));
        top.setPreferredSize(new Dimension(400,90));
        JPanel statusPanel=new JPanel(new GridLayout(3,1,0,1));statusPanel.setOpaque(false);
        statusPanel.add(label(model.descriptor().country()+" / "+model.descriptor().site(),12,true,TEAL));statusPanel.add(state);statusPanel.add(requested);
        JPanel assignment=new JPanel(new GridLayout(3,1,0,2));assignment.setOpaque(false);assignment.add(bindingLabel);
        bind.setBorder(new EmptyBorder(3,8,3,8));unbind.setBorder(new EmptyBorder(3,8,3,8));assignment.add(bind);assignment.add(unbind);
        top.add(statusPanel);top.add(assignment);
        p.add(top,BorderLayout.NORTH);
        JPanel metrics = new JPanel(new GridLayout(3,2,10,8)); metrics.setOpaque(false);
        String[] names = {"Motor speed", "Grain remaining", "Motor current", "Temperature", "Energy used", "Active time"};
        for (int i=0;i<names.length;i++) {
            JPanel card = new JPanel(new BorderLayout(0,2)); card.setBackground(Color.WHITE); card.setBorder(new EmptyBorder(5,12,5,12));
            card.add(label(names[i],12,true,MUTED),BorderLayout.NORTH);
            values[i]=label("—",20,true,INK); card.add(values[i],BorderLayout.CENTER); metrics.add(card);
        }
        JPanel bottom = new JPanel(new BorderLayout(0,8)); bottom.setOpaque(false);
        bottom.add(metrics,BorderLayout.CENTER);
        trace.setPreferredSize(new Dimension(320,80)); bottom.add(trace,BorderLayout.SOUTH);
        p.add(bottom,BorderLayout.CENTER);return p;
    }

    public void refreshCulture(){cultureControls.sync();grinder.repaint();}
    private void refresh() {
        Snapshot s=model.snapshot();
        var design=designs.get(model.descriptor().uuid()).proposed();
        var theme=design.theme().resolve(model.descriptor().country());
        cultureControls.sync();
        grinder.setToolTipText(design.culturalStory(model.descriptor().country()));
        if(shownLayout!=design.layout()){
            shownLayout=design.layout();center.removeAll();
            if(shownLayout==DesignProfile.Layout.GRINDER_LEFT){center.add(grinder);center.add(detailPanel);}
            else {center.add(detailPanel);center.add(grinder);}
            center.revalidate();center.repaint();
        }
        if(displayedOperation!=model.operationMode()||displayedMode!=model.mode()||displayedBatch!=s.batchId()){
            displayedOperation=model.operationMode();displayedMode=model.mode();displayedBatch=s.batchId();history.clear();history.add(s.rpm());ticks=0;
            mass.setValue(s.initialKg());
        }
        updatingRecipe=true;
        preset.setSelectedItem(s.preset());
        preset.setEnabled(s.state()==JatoSimulator.State.IDLE||s.state()==JatoSimulator.State.COMPLETED);
        output.setText(model.isPhysicalMode()?"Grain sensor not installed — no measured quantity":(s.preset()==JatoSimulator.Preset.TRADITIONAL?LocalUI.t("Hand crank demo / Around stone"):s.preset().brush()?LocalUI.t("Tray")+" "+fmt("%.1f g",1000*s.trayKg())+"   /   "+LocalUI.t("Bin"):LocalUI.t("Ground"))
            +fmt("  %.1f g",1000*s.collectedKg())+(preset.isEnabled()?"":"   /   "+LocalUI.t("Reset to change model")));
        LocalUI.fit(output,output.getText());
        if(profile.getSelectedItem()!=model.profile())profile.setSelectedItem(model.profile());
        if(fineness.getSelectedItem()!=model.fineness())fineness.setSelectedItem(model.fineness());
        updatingRecipe=false;
        modeBadge.setText(model.isPhysicalMode()?model.operationMode()+" · RELAY BENCH":model.mode()==JatoBinding.Mode.BOUND_EMULATED?"BOUND DEMO  ·  NO REAL HARDWARE":"SIMULATION  ·  UNASSIGNED");
        bindingLabel.setText(model.isPhysicalMode()?model.physicalStatus():model.mode()==JatoBinding.Mode.BOUND_EMULATED?"Stand-in: "+model.descriptor().endpoint():model.descriptor().endpointStatus());
        bindingLabel.setToolTipText(model.isPhysicalMode()?"GPIO report only; motor and contact measurement unavailable.":"Emulated endpoint only; no physical connection.");
        bind.setEnabled(model.canBind());unbind.setEnabled(model.canUnbind());profile.setEnabled(model.isStationary());fineness.setEnabled(model.isStationary());
        state.setText(model.isPhysicalOnly()?"Virtual dynamics disabled":LocalUI.t(s.state().toString()));LocalUI.fit(state,state.getText());
        state.setForeground(s.requestedRun() ? TEAL : INK);
        requested.setText(model.isPhysicalMode()?model.physicalStatus():"Requested: "+(s.requestedRun()?"RUN":"STOP")+"  ·  Synthetic feedback");
        values[0].setText(model.isPhysicalOnly()?"Disabled":(fmt("%.1f rpm",s.rpm())+(model.isPhysicalMode()?" (virtual)":"")));
        values[1].setText(model.isPhysicalMode()?"Unavailable":fmt("%.2f kg",s.remainingKg()));
        values[2].setText(model.isPhysicalMode()?"Unavailable":fmt("%.2f A",s.currentA()));
        values[3].setText(model.isPhysicalMode()?"Unavailable":fmt("%.1f °C",s.temperatureC()));
        values[4].setText(model.isPhysicalMode()?"Unavailable":fmt("%.2f Wh",s.energyWh()));
        values[5].setText(String.format(Locale.ROOT,"%02d:%02d",(int)s.elapsedSeconds()/60,(int)s.elapsedSeconds()%60));
        start.setText(model.isPhysicalMode()?"Request relay ON":LocalUI.t(s.state()==JatoSimulator.State.COMPLETED?"Restart batch":s.state()==JatoSimulator.State.STOPPED?"Resume simulation":"Start simulation"));
        start.setEnabled(model.canStart()); stop.setEnabled(model.canStop());
        reload.setEnabled(!model.isPhysicalMode()&&model.isStationary()); mass.setEnabled(!model.isPhysicalMode()&&model.isStationary());
        if(model.isPhysicalMode()){preset.setEnabled(false);profile.setEnabled(false);fineness.setEnabled(false);stop.setText("Request relay OFF");}
        else stop.setText(LocalUI.t("Stop simulation"));
        if(displayedState!=s.state()){
            displayedState=s.state();
            LocalUI.bind(message,model.isPhysicalMode()?"Relay bench: visual rotation only; grain measurement unavailable.":switch(s.state()){
                case IDLE -> "Virtual Jato ready. Select material, fineness and load.";
                case STARTING -> "Virtual speed is ramping up.";
                case GRINDING -> "Grinding virtual material.";
                case STOPPING -> "Stopping virtual motor; wait for zero speed.";
                case STOPPED -> "Stopped. Resume simulation to grind the remaining load.";
                case COMPLETING -> "Hopper empty. Finishing collection and slowing down.";
                case COMPLETED -> "Batch complete. Restart batch reloads the previous virtual quantity.";
            });
        }
        var notice=model.batchNotice();
        batchNoticeLabel.setVisible(notice.isPresent());message.setVisible(notice.isEmpty());
        notice.ifPresent(n->{String text=BatchNoticeText.format(n);batchNoticeLabel.setText(text);batchNoticeLabel.setToolTipText(text);LocalUI.fit(batchNoticeLabel,text);});
        if(notice.isEmpty()){batchNoticeLabel.setText("");batchNoticeLabel.setToolTipText(null);}
        grinder.repaint(); trace.repaint();
    }
    private static JLabel label(String t,int size,boolean bold,Color color) {
        JLabel l=new JLabel(t);l.setForeground(color);l.setFont(new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,size));LocalUI.bind(l,t); return l;
    }
    private static JButton button(String t,Color bg,Color fg) {
        JButton b=new JButton(t);b.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));LocalUI.bind(b,t);
        b.setBackground(bg); b.setForeground(fg); b.setFocusPainted(true); b.setBorder(new EmptyBorder(12,15,12,15)); return b;
    }
    private static String fmt(String f,double n) { return String.format(Locale.ROOT,f,n); }

    private final class TracePanel extends JPanel {
        TracePanel(){setOpaque(true);setBackground(Color.WHITE);}
        @Override protected void paintComponent(Graphics raw){
            super.paintComponent(raw);Graphics2D g=(Graphics2D)raw.create();try{
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                caption(g,"SYNTHETIC MOTOR SPEED",13,20,MUTED,11,Font.BOLD);
                int x=40,y=35,w=Math.max(1,getWidth()-55),h=Math.max(1,getHeight()-60);
                g.setColor(new Color(222,229,232));for(int i=0;i<=2;i++){int yy=y+i*h/2;g.drawLine(x,yy,x+w,yy);}
                caption(g,fmt("%.0f",model.config().maxTargetRpm()),8,y+4,MUTED,10,Font.PLAIN);
                caption(g,"0",20,y+h+4,MUTED,10,Font.PLAIN);
                caption(g,"Recent simulated samples",x,y+h+17,MUTED,10,Font.PLAIN);
                Path2D path=new Path2D.Double();int idx=0;int n=history.size();
                for(double v:history){double xx=x+w*(n<=1?0:idx/(Math.max(1.0,n-1)));double yy=y+h*(1-Math.min(1,v/model.config().maxTargetRpm()));if(idx++==0)path.moveTo(xx,yy);else path.lineTo(xx,yy);}
                g.setStroke(new BasicStroke(2.4f));g.setColor(TEAL);g.draw(path);
            }finally{g.dispose();}
        }
    }
    private static void caption(Graphics2D g,String t,int x,int y,Color color,int size,int style){g.setColor(color);g.setFont(new Font(Font.SANS_SERIF,style,size));g.drawString(t,x,y);}
}
