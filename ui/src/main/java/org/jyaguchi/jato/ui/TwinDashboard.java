package org.jyaguchi.jato.ui;

import org.jyaguchi.jato.twin.JatoSimulator;
import org.jyaguchi.jato.twin.JatoBinding;
import org.jyaguchi.jato.core.JatoRegistry;
import org.jyaguchi.jato.acoustics.GrainProfile;
import org.jyaguchi.jato.core.GrindingFineness;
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
    private final JLabel bindingLabel=label("",12,false,MUTED);
    private final JButton bind=button("Bind demo endpoint",new Color(225,232,235),INK);
    private final JButton unbind=button("Unbind",new Color(225,232,235),INK);
    private final JComboBox<GrainProfile> profile=new JComboBox<>(GrainProfile.values());
    private final JComboBox<GrindingFineness> fineness=new JComboBox<>(GrindingFineness.values());
    private long displayedBatch;
    private JatoBinding.Mode displayedMode;
    private JatoSimulator.State displayedState;
    private boolean updatingRecipe;
    private final JLabel state = label("", 20, true, INK);
    private final JLabel requested = label("", 13, false, MUTED);
    private final JLabel message = label("Ready to test. No hardware connection.", 13, false, MUTED);
    private final JLabel[] values = new JLabel[6];
    private final JButton start = button("Start simulation", TEAL, Color.WHITE);
    private final JButton stop = button("Stop simulation", new Color(169,73,63), Color.WHITE);
    private final JButton reload = button("Reload grain / reset", new Color(225,232,235), INK);
    private final JSpinner mass;
    private final GrinderPanel grinder;
    private final TracePanel trace = new TracePanel();
    private final ArrayDeque<Double> history = new ArrayDeque<>();
    private int ticks;

    public TwinDashboard(JatoSimulator simulation, boolean animate) {
        this(new JatoBinding(new JatoRegistry.Descriptor("JATO-SIM-TEST", UUID.fromString("7ca3cd57-1cee-4ca8-b105-a52369d60001"), "TWIN-SIM-TEST", UUID.fromString("7ca3cd57-1cee-4ca8-b105-a52369d60002"), "Virtual", "Standalone test", "", false), simulation, e->{}),animate);
    }
    public TwinDashboard(JatoBinding model, boolean animate) {
        this.model = model;
        setLayout(new BorderLayout(14,10));
        setBackground(BG);
        setBorder(new EmptyBorder(10,14,10,14));
        setPreferredSize(new Dimension(1160,560));
        add(header(), BorderLayout.NORTH);
        grinder = new GrinderPanel();
        JPanel center = new JPanel(new GridLayout(1,2,14,0)); center.setOpaque(false);
        center.add(grinder);center.add(details());
        add(center,BorderLayout.CENTER);
        JPanel controls = new JPanel(new BorderLayout(10,8)); controls.setOpaque(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); actions.setOpaque(false);
        actions.add(start); actions.add(stop); actions.add(label("Grain load (kg)",13,true,INK));
        mass = new JSpinner(new SpinnerNumberModel(model.snapshot().initialKg(),0.0,model.config().maxGrainKg(),0.1));
        mass.setPreferredSize(new Dimension(85,34)); actions.add(mass); actions.add(reload);
        actions.add(label("Material",13,true,INK));profile.setSelectedItem(model.profile());actions.add(profile);
        actions.add(label("Fineness",13,true,INK));fineness.setSelectedItem(model.fineness());actions.add(fineness);
        controls.add(actions,BorderLayout.CENTER); controls.add(message,BorderLayout.SOUTH);
        add(controls,BorderLayout.SOUTH);
        start.addActionListener(e -> {
            var prior=model.snapshot().state();
            if(model.start())message.setText(prior==JatoSimulator.State.COMPLETED?"Previous virtual load reloaded; new batch starting.":prior==JatoSimulator.State.STOPPED?"Resuming remaining virtual load.":"Simulation start accepted; virtual speed is ramping up.");
            refresh();
        });
        stop.addActionListener(e -> { if(model.stop()) message.setText("Simulation stop accepted; virtual motor is slowing."); refresh(); });
        reload.addActionListener(e -> { if(model.reload(((Number)mass.getValue()).doubleValue())) {
            history.clear(); ticks=0; message.setText("Virtual grain reloaded; synthetic counters reset."); } refresh(); });
        profile.addActionListener(e->{if(!updatingRecipe&&model.selectProfile((GrainProfile)profile.getSelectedItem()))message.setText("Synthetic material profile changed.");});
        fineness.addActionListener(e->{if(!updatingRecipe&&model.selectFineness((GrindingFineness)fineness.getSelectedItem()))message.setText("Synthetic fineness changed; no physical stone-gap adjustment.");});
        bind.addActionListener(e->{if(model.bind()){history.clear();mass.setValue(model.snapshot().initialKg());message.setText("Bound to a local emulated endpoint only. No start requested.");}refresh();});
        unbind.addActionListener(e->{if(model.unbind()){history.clear();mass.setValue(model.snapshot().initialKg());message.setText("Unassigned virtual simulation restored.");}refresh();});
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
        h.add(modeBadge,BorderLayout.EAST);return h;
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

    private void refresh() {
        Snapshot s=model.snapshot();
        if(displayedMode!=model.mode()||displayedBatch!=s.batchId()){
            displayedMode=model.mode();displayedBatch=s.batchId();history.clear();history.add(s.rpm());ticks=0;
            mass.setValue(s.initialKg());
        }
        updatingRecipe=true;
        if(profile.getSelectedItem()!=model.profile())profile.setSelectedItem(model.profile());
        if(fineness.getSelectedItem()!=model.fineness())fineness.setSelectedItem(model.fineness());
        updatingRecipe=false;
        modeBadge.setText(model.mode()==JatoBinding.Mode.BOUND_EMULATED?"BOUND DEMO  ·  NO REAL HARDWARE":"SIMULATION  ·  UNASSIGNED");
        bindingLabel.setText(model.mode()==JatoBinding.Mode.BOUND_EMULATED?"Stand-in: "+model.descriptor().endpoint():model.descriptor().endpointStatus());
        bindingLabel.setToolTipText("Emulated endpoint only; no physical connection.");
        bind.setEnabled(model.canBind());unbind.setEnabled(model.canUnbind());profile.setEnabled(model.isStationary());fineness.setEnabled(model.isStationary());
        state.setText(s.state().toString());
        state.setForeground(s.requestedRun() ? TEAL : INK);
        requested.setText("Requested: "+(s.requestedRun()?"RUN":"STOP")+"  ·  Synthetic feedback");
        values[0].setText(fmt("%.1f rpm",s.rpm()));
        values[1].setText(fmt("%.2f kg",s.remainingKg()));
        values[2].setText(fmt("%.2f A",s.currentA()));
        values[3].setText(fmt("%.1f °C",s.temperatureC()));
        values[4].setText(fmt("%.2f Wh",s.energyWh()));
        values[5].setText(String.format(Locale.ROOT,"%02d:%02d",(int)s.elapsedSeconds()/60,(int)s.elapsedSeconds()%60));
        start.setText(s.state()==JatoSimulator.State.COMPLETED?"Restart batch":s.state()==JatoSimulator.State.STOPPED?"Resume simulation":"Start simulation");
        start.setEnabled(model.canStart()); stop.setEnabled(model.canStop());
        reload.setEnabled(model.isStationary()); mass.setEnabled(model.isStationary());
        if(displayedState!=s.state()){
            displayedState=s.state();
            message.setText(switch(s.state()){
                case IDLE -> "Virtual Jato ready. Select material, fineness and load.";
                case STARTING -> "Virtual speed is ramping up.";
                case GRINDING -> "Grinding virtual material.";
                case STOPPING -> "Stopping virtual motor; wait for zero speed.";
                case STOPPED -> "Stopped. Resume simulation to grind the remaining load.";
                case COMPLETING -> "Virtual load depleted; slowing down.";
                case COMPLETED -> "Batch complete. Restart batch reloads the previous virtual quantity.";
            });
        }
        grinder.repaint(); trace.repaint();
    }
    private static JLabel label(String t,int size,boolean bold,Color color) {
        JLabel l=new JLabel(t); l.setForeground(color);l.setFont(new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,size)); return l;
    }
    private static JButton button(String t,Color bg,Color fg) {
        JButton b=new JButton(t); b.setFont(new Font(Font.SANS_SERIF,Font.BOLD,13));
        b.setBackground(bg); b.setForeground(fg); b.setFocusPainted(true); b.setBorder(new EmptyBorder(12,15,12,15)); return b;
    }
    private static String fmt(String f,double n) { return String.format(Locale.ROOT,f,n); }

    private final class GrinderPanel extends JPanel {
        GrinderPanel(){setPreferredSize(new Dimension(600,480));setOpaque(false);}
        @Override protected void paintComponent(Graphics raw) {
            super.paintComponent(raw);
            Graphics2D g=(Graphics2D)raw.create(); try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(NAVY); g.fillRoundRect(0,0,getWidth(),getHeight(),20,20);
                double scale=Math.min(getWidth()/580.0,getHeight()/500.0);
                g.translate((getWidth()-580*scale)/2,(getHeight()-500*scale)/2); g.scale(scale,scale);
                Snapshot s=model.snapshot();
                caption(g,"VIRTUAL STONE GRINDER",24,32,new Color(167,194,208),12,Font.BOLD);
                caption(g,"2D functional model",24,52,new Color(156,181,194),12,Font.PLAIN);
                g.setColor(new Color(14,30,43)); g.fill(new Ellipse2D.Double(112,387,365,42));
                // Frame and cross-members.
                g.setStroke(new BasicStroke(10,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.setColor(new Color(115,139,147)); g.drawLine(135,335,135,403);g.drawLine(407,335,407,403);g.drawLine(135,393,407,393);
                g.setStroke(new BasicStroke(1.5f));
                // Static lower stone with shaded side and rim.
                g.setColor(new Color(99,104,103)); g.fillRoundRect(123,290,300,67,28,28);
                g.setColor(new Color(146,150,140)); g.fill(new Ellipse2D.Double(123,267,300,62));
                g.setColor(new Color(181,186,174));g.draw(new Ellipse2D.Double(123,267,300,62));
                // Upper rotating stone, side cylinder.
                g.setColor(new Color(121,130,125));g.fillRoundRect(132,227,282,74,26,26);
                g.setPaint(new GradientPaint(132,205,new Color(209,215,199),414,268,new Color(136,151,144)));
                g.fill(new Ellipse2D.Double(132,205,282,90));
                g.setColor(new Color(217,221,208));g.draw(new Ellipse2D.Double(132,205,282,90));
                // Surface grooves rotate with the simulated RPM.
                AffineTransform prev=g.getTransform(); g.translate(273,250);g.scale(1,.32);g.rotate(Math.toRadians(s.angleDegrees()));
                g.setStroke(new BasicStroke(4,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.setColor(new Color(91,109,101));
                for(int i=0;i<8;i++){double a=i*Math.PI/4;g.drawLine((int)(46*Math.cos(a)),(int)(46*Math.sin(a)),(int)(122*Math.cos(a+.13)),(int)(122*Math.sin(a+.13)));}
                g.setTransform(prev);
                g.setColor(new Color(59,74,70));g.fill(new Ellipse2D.Double(250,242,46,15));
                // Removeable transparent hopper and grain.
                Path2D hopper=new Path2D.Double(); hopper.moveTo(221,90);hopper.lineTo(325,90);hopper.lineTo(294,188);hopper.lineTo(252,188);hopper.closePath();
                g.setColor(new Color(88,134,153,110));g.fill(hopper);
                Shape old=g.getClip();g.clip(hopper);double fill=model.config().maxGrainKg()>0?s.remainingKg()/model.config().maxGrainKg():0;
                g.setColor(new Color(212,174,91));g.fillRect(219,(int)(188-98*fill),110,(int)Math.ceil(98*fill));
                g.setColor(new Color(241,208,130)); for(int i=0;i<17;i++) for(int j=0;j<7;j++) if(184-i*6>=188-98*fill)g.fillOval(225+j*15+(i%2)*4,184-i*6,4,3);
                g.setClip(old);g.setColor(new Color(164,194,209));g.setStroke(new BasicStroke(2));g.draw(hopper);
                g.setColor(new Color(153,180,187));g.fillRoundRect(252,188,42,29,5,5);
                // Motor and shaft. A visible strip indicates motion only in simulation.
                g.setColor(new Color(43,59,70));g.fillRoundRect(254,350,38,21,6,6);
                g.setColor(new Color(62,125,153));g.fillRoundRect(226,368,94,36,8,8);
                g.setColor(new Color(38,80,110)); for(int i=0;i<8;i++)g.fillRect(235+i*9,373,4,26);
                g.setColor(s.rpm()>0?new Color(111,219,169):new Color(133,151,158));g.fillOval(306,372,6,6);
                // Sensor callouts with clear short leaders.
                callout(g,"Grain level",365,104,327,117);
                callout(g,"Rotating stone",24,223,132,250);
                callout(g,"Fixed stone",432,298,423,315);
                callout(g,"DC motor",396,389,321,387);
                // Progress band and two labels.
                g.setColor(new Color(65,90,103));g.fillRoundRect(25,450,530,8,8,8);
                g.setColor(new Color(95,198,155));g.fillRoundRect(25,450,(int)(530*s.progress()),8,8,8);
                caption(g,fmt("%.0f%% of simulated load ground",100*s.progress()),25,480,new Color(210,225,229),12,Font.BOLD);
                caption(g,"SYNTHETIC",466,480,new Color(242,195,116),12,Font.BOLD);
            } finally {g.dispose();}
        }
        private void callout(Graphics2D g,String text,int x,int y,int tx,int ty){
            g.setStroke(new BasicStroke(1));g.setColor(new Color(138,181,198));
            int lineX=x<tx?x+Math.min(84,text.length()*6):x-6;g.drawLine(lineX,y+3,tx,ty);g.fillOval(tx-3,ty-3,6,6);
            caption(g,text,x,y,new Color(200,218,225),11,Font.PLAIN);
        }
    }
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
