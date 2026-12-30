package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.core.CommandRegistry;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.*;

/** Explicit host-side start/revoke, target pinned until stopped. EDT only. */
public final class RemoteReceiverPanel extends JPanel {
    private final Supplier<String> target;
    private final BooleanSupplier allowed;
    private final CommandRegistry registry;
    private final JSpinner port=new JSpinner(new SpinnerNumberModel(RemoteProtocol.DEFAULT_PORT,1024,65535,1));
    private final JTextField key=new JTextField(24);
    private final JTextArea state=new JTextArea(5,23),last=new JTextArea(5,23);
    private final JButton start=new JButton("Start remote session"), stop=new JButton("Revoke / stop");
    private final Timer timer;
    private final JCheckBox multimodal=new JCheckBox("Allow remote voice and gesture (simulation only)");
    private RemoteServer server;
    private long generation;
    public RemoteReceiverPanel(Supplier<String> target,BooleanSupplier allowed,CommandRegistry registry){
        super(new BorderLayout());this.target=target;this.allowed=allowed;this.registry=registry;
        JPanel body=new JPanel();body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));body.setBorder(new EmptyBorder(10,10,10,10));
        JLabel heading=new JLabel("Remote interaction · L4C");heading.setFont(heading.getFont().deriveFont(Font.BOLD,17f));addRow(body,heading);
        addRow(body,new JLabel("Simulation only · loopback + approved tunnel"));
        addRow(body,new JLabel("Receiver port (127.0.0.1)"));port.setName("jmi-remote-port");addRow(body,port);
        start.setName("jmi-remote-start");stop.setName("jmi-remote-stop");
        multimodal.setName("jmi-remote-multimodal");addRow(body,multimodal);addRow(body,start);addRow(body,stop);addRow(body,new JLabel("Session status"));
        state.setName("jmi-remote-state");addRow(body,area(state));
        addRow(body,new JLabel("Session key (copy privately to client)"));key.setEditable(false);key.setName("jmi-remote-key");addRow(body,key);
        addRow(body,new JLabel("Last response"));last.setName("jmi-remote-result");addRow(body,area(last));
        JTextArea hint=new JTextArea("Enable voice/gesture before starting the session if desired. Recognition remains on the client. Keep this tab open. Changing the target, leaving the tab or choosing Local revokes the session. Media is not forwarded.");
        hint.setEditable(false);hint.setLineWrap(true);hint.setWrapStyleWord(true);hint.setOpaque(false);addRow(body,hint);
        body.add(Box.createVerticalGlue());JScrollPane scroll=new JScrollPane(body);scroll.setBorder(null);add(scroll);
        setPreferredSize(new Dimension(370,580));setMinimumSize(new Dimension(300,220));
        start.addActionListener(e->startSession());stop.addActionListener(e->revoke("Session revoked."));
        timer=new Timer(1000,e->{if(server!=null){if(!server.isRunning())revoke("Session expired or receiver stopped.");else if(!allowed.getAsBoolean())revoke("Target no longer authorized.");}});
        revoke("Receiver stopped. Select a simulated twin.");
    }
    private static JScrollPane area(JTextArea a){a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);var scroll=new JScrollPane(a);scroll.setPreferredSize(new Dimension(290,88));return scroll;}
    private static void addRow(JPanel body,JComponent c){c.setAlignmentX(LEFT_ALIGNMENT);body.add(c);body.add(Box.createVerticalStrut(6));}
    private void startSession(){
        if(server!=null)return;
        if(!allowed.getAsBoolean()){state.setText("Select an unassigned simulated twin first.");return;}
        String pinned=target.get();
        RemoteSession session=new RemoteSession(pinned,registry,()->allowed.getAsBoolean()&&pinned.equals(target.get()),java.time.Clock.systemUTC(),multimodal.isSelected());
        long run=++generation;
        try{
            server=new RemoteServer((Integer)port.getValue(),session,SwingUtilities::invokeLater,r->SwingUtilities.invokeLater(()->{
                if(run==generation&&server!=null)last.setText(r.code()+"\n"+(r.code().equals("PROFILE")?"Command catalog retrieved.":r.detail()+(r.reply().isBlank()?"":"\n"+r.reply())));
            }));
            key.setText(session.token());key.setCaretPosition(0);
            state.setText("Listening on 127.0.0.1:"+server.port()+"\nTarget: "+pinned+"\nSession expires in 30 minutes.");
            last.setText("Waiting for authenticated client.");start.setEnabled(false);stop.setEnabled(true);port.setEnabled(false);multimodal.setEnabled(false);timer.start();
        }catch(Exception e){session.close();state.setText("Receiver failed: "+e.getMessage());}
    }
    public void revoke(String reason){
        timer.stop();generation++;if(server!=null){server.close();server=null;}key.setText("");state.setText(reason);
        last.setText("");start.setEnabled(true);stop.setEnabled(false);port.setEnabled(true);multimodal.setEnabled(true);multimodal.setSelected(false);
    }
    public void dispose(){revoke("Receiver closed.");timer.stop();}
}
