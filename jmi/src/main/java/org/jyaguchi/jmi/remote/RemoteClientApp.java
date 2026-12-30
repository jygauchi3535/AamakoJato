package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.media.AudioDiagnostics;
import org.jyaguchi.jmi.media.CameraDiagnostics;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/** Lightweight home-PC client. Connection is always through the local tunnel endpoint.
 * Device diagnostics remain local; only command evidence is transferred. */
public final class RemoteClientApp {
    private RemoteClientApp(){}
    public static void main(String[] args){
        Path root=args.length==0?Path.of("."):Path.of(args[0]);
        SwingUtilities.invokeLater(()->show(root));
    }
    private static void show(Path root){
        JFrame frame=new JFrame("Jyaguchi JMI 0.3.4 — Remote Interaction Client");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel main=new JPanel();main.setLayout(new BoxLayout(main,BoxLayout.Y_AXIS));main.setBorder(new EmptyBorder(16,16,16,16));
        JLabel title=new JLabel("Remote interaction");title.setFont(title.getFont().deriveFont(Font.BOLD,22f));add(main,title);
        add(main,new JLabel("Home PC · simulation only · local tunnel endpoint"));
        JSpinner port=new JSpinner(new SpinnerNumberModel(RemoteProtocol.DEFAULT_PORT,1024,65535,1));
        JTextField target=new JTextField("JATO-JP-000001",24);
        JPasswordField token=new JPasswordField(24);
        JComboBox<String> language=new JComboBox<>(Texts.LOCALES.toArray(String[]::new));
        JTextField phrase=new JTextField("Check status",24);
        add(main,new JLabel("Tunnel port on this computer"));add(main,port);
        add(main,new JLabel("Exact target ID (from host)"));add(main,target);
        add(main,new JLabel("Session key (from host)"));add(main,token);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT,0,0));
        JButton ping=new JButton("Test connection"), send=new JButton("Send text command");controls.add(ping);controls.add(send);add(main,controls);
        add(main,new JLabel("Command language"));add(main,language);
        add(main,new JLabel("Exact command phrase"));add(main,phrase);
        add(main,new JLabel("English examples: Check status / Start grinding / Stop grinding"));
        JTextArea feedback=new JTextArea("Start the host receiver, then establish a trusted tunnel.",4,30);feedback.setEditable(false);feedback.setLineWrap(true);feedback.setWrapStyleWord(true);add(main,new JScrollPane(feedback));
        JButton capture=new JButton("Open remote voice & gesture");
        java.util.concurrent.atomic.AtomicInteger busyCount=new java.util.concurrent.atomic.AtomicInteger();
        Runnable busy=()->{busyCount.incrementAndGet();capture.setEnabled(false);};
        Runnable done=()->{if(busyCount.decrementAndGet()==0)capture.setEnabled(true);};
        java.util.function.Consumer<Operation> submit=operation->{
            char[] secret=token.getPassword();String key=new String(secret).strip();java.util.Arrays.fill(secret,'\0');
            String id=target.getText().strip(),text=operation==Operation.PING?"":phrase.getText().strip();
            if(!key.matches("[0-9a-f]{64}")||id.isBlank()||id.length()>128||text.length()>RemoteProtocol.MAX_PHRASE||operation==Operation.TEXT&&text.isBlank()){
                feedback.setText("Enter the session key, exact target and valid phrase.");return;
            }
            int p=(Integer)port.getValue();String lang=(String)language.getSelectedItem();
            Request request=RemoteProtocol.request(key,operation,id,lang,text);
            ping.setEnabled(false);send.setEnabled(false);busy.run();feedback.setText("Waiting for host response…");
            new SwingWorker<Response,Void>(){
                protected Response doInBackground()throws Exception{return RemoteClient.send(p,request);}
                protected void done(){try{Response r=get();feedback.setText(r.code()+"\n"+r.detail());}
                    catch(Exception e){feedback.setText("No confirmed response. Check tunnel, session and host state before retrying.\n"+e.getCause());}
                    finally{ping.setEnabled(true);send.setEnabled(true);done.run();}}
            }.execute();
        };
        ping.addActionListener(e->submit.accept(Operation.PING));send.addActionListener(e->submit.accept(Operation.TEXT));
        add(main,capture);
        capture.addActionListener(e->{
            char[] secret=token.getPassword();String key=new String(secret).strip();java.util.Arrays.fill(secret,'\0');
            String id=target.getText().strip();
            if(!key.matches("[0-9a-f]{64}")||id.isBlank()||id.length()>128){feedback.setText("Enter valid session key and target first.");return;}
            var endpoint=new RemoteInput.Endpoint((Integer)port.getValue(),key,id,(String)language.getSelectedItem());
            new RemoteCaptureDialog(frame,root,endpoint).setVisible(true);
        });
        add(main,new JSeparator());add(main,new JLabel("Local device diagnostics · no audio or images sent"));
        JButton mic=new JButton("Test home microphone (3 seconds)");JProgressBar level=new JProgressBar(0,100);level.setStringPainted(true);JLabel micStatus=new JLabel("Not tested");
        add(main,mic);add(main,level);add(main,micStatus);
        AtomicBoolean cancel=new AtomicBoolean();
        mic.addActionListener(e->{cancel.set(false);mic.setEnabled(false);busy.run();level.setValue(0);micStatus.setText("Speak now…");
            new SwingWorker<Boolean,Integer>(){
                protected Boolean doInBackground()throws Exception{return AudioDiagnostics.microphone(cancel,this::publish);}
                protected void process(java.util.List<Integer> values){level.setValue(values.getLast());}
                protected void done(){try{micStatus.setText(get()?"Local audio captured":"No local signal detected");}
                    catch(Exception ex){micStatus.setText("Microphone unavailable");}finally{mic.setEnabled(true);done.run();}}
            }.execute();
        });
        JPanel cameraRow=new JPanel(new FlowLayout(FlowLayout.LEFT,0,0));JSpinner cameraIndex=new JSpinner(new SpinnerNumberModel(0,0,9,1));JButton cam=new JButton("Test home camera");cameraRow.add(cam);cameraRow.add(cameraIndex);add(main,cameraRow);
        JLabel image=new JLabel("No local preview",SwingConstants.CENTER);image.setPreferredSize(new Dimension(320,180));add(main,image);
        java.util.concurrent.atomic.AtomicReference<Process> cameraProcess=new java.util.concurrent.atomic.AtomicReference<>();
        AtomicBoolean closing=new AtomicBoolean();
        cam.addActionListener(e->{cam.setEnabled(false);busy.run();image.setIcon(null);image.setText("Opening camera…");int index=(Integer)cameraIndex.getValue();
            new SwingWorker<org.jyaguchi.jmi.media.CameraProbe.Result,Void>(){
                protected org.jyaguchi.jmi.media.CameraProbe.Result doInBackground()throws Exception{
                    return new CameraDiagnostics(root.resolve("tools/python/camera_test.py")).test(index,p->{cameraProcess.set(p);if(closing.get())p.destroyForcibly();});}
                protected void done(){try{var r=get();image.setText(r.image()==null?r.code():"");if(r.image()!=null){
                    int w=r.image().getWidth(),h=r.image().getHeight();double scale=Math.min(320.0/w,180.0/h);
                    image.setIcon(new ImageIcon(r.image().getScaledInstance(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)),Image.SCALE_SMOOTH)));}}
                    catch(Exception ex){image.setText("Camera unavailable (check Python/OpenCV)");}finally{cam.setEnabled(true);done.run();cameraProcess.set(null);}}
            }.execute();
        });
        frame.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){closing.set(true);cancel.set(true);Process p=cameraProcess.get();if(p!=null)p.destroyForcibly();token.setText("");}});
        frame.setContentPane(new JScrollPane(main));frame.setSize(530,760);frame.setMinimumSize(new Dimension(420,460));frame.setLocationRelativeTo(null);frame.setVisible(true);
    }
    private static void add(JPanel p,JComponent c){c.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(c);p.add(Box.createVerticalStrut(5));}
}
