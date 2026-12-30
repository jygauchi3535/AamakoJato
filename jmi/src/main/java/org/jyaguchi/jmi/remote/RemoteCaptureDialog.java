package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.voice.*;
import org.jyaguchi.jmi.gesture.*;
import org.jyaguchi.jmi.remote.RemoteInput.Endpoint;
import org.jyaguchi.jmi.remote.RemoteProtocol.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/** Modal capture workflow: connection is pinned and only one request is in flight.
 * Frames/audio never leave the client. No retry of an uncertain action. */
final class RemoteCaptureDialog extends JDialog {
    private final Endpoint endpoint;
    private final VoiceEngine voice;
    private final GestureStream stream;
    private RemoteProfile profile;
    private RemoteInput filter;
    private final VoiceFeedback conversation=new VoiceFeedback();
    private final JCheckBox spokenReplies=new JCheckBox("Speak system replies on this PC",true);
    private final JLabel recognition=new JLabel("No recognition event yet");
    private final JLabel state=new JLabel("Retrieving authenticated command catalog…");
    private final JTextArea guide=new JTextArea(7,40), outcome=new JTextArea(5,40);
    private final JProgressBar meter=new JProgressBar(0,100),hold=new JProgressBar(0,100);
    private final JLabel preview=new JLabel("No camera preview",SwingConstants.CENTER);
    private final JButton voiceTest=new JButton("Test recognition (no commands)"),voiceLive=new JButton("Listen and send"),camera=new JButton("Start local camera"),stop=new JButton("Stop capture");
    private final JCheckBox arm=new JCheckBox("Arm ONE remote gesture");
    private final JSpinner cameraIndex=new JSpinner(new SpinnerNumberModel(0,0,9,1));
    private Job job;
    private boolean closing,aiReady;
    private static final class Job {
        final AtomicBoolean cancelled=new AtomicBoolean();
        volatile Process process;
        volatile boolean oneShotDone;
        void attach(Process p){process=p;if(cancelled.get())p.destroyForcibly();}
        void cancel(){cancelled.set(true);if(process!=null)process.destroyForcibly();}
    }
    RemoteCaptureDialog(JFrame owner,Path root,Endpoint endpoint){
        super(owner,"Remote voice & gesture — "+endpoint.target(),true);
        this.endpoint=endpoint;voice=new WindowsVoice(root.resolve("tools/powershell/WindowsVoice.ps1"));stream=new MediaPipeStream(root);
        JPanel body=new JPanel();body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));body.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        addRow(body,new JLabel("Pinned target: "+endpoint.target()+" · language: "+endpoint.language()));
        addRow(body,state);guide.setEditable(false);guide.setLineWrap(true);addRow(body,new JScrollPane(guide));
        JPanel buttons=new JPanel(new FlowLayout(FlowLayout.LEFT));buttons.add(voiceTest);buttons.add(voiceLive);addRow(body,buttons);addRow(body,spokenReplies);
        addRow(body,meter);meter.setStringPainted(true);addRow(body,recognition);
        JPanel camRow=new JPanel(new FlowLayout(FlowLayout.LEFT));camRow.add(camera);camRow.add(cameraIndex);camRow.add(arm);addRow(body,camRow);
        preview.setPreferredSize(new Dimension(320,180));preview.setMinimumSize(new Dimension(320,180));addRow(body,preview);
        hold.setStringPainted(true);addRow(body,hold);
        outcome.setEditable(false);outcome.setLineWrap(true);outcome.setWrapStyleWord(true);addRow(body,new JScrollPane(outcome));
        addRow(body,stop);var content=new JPanel(new BorderLayout(0,6));conversation.reset(endpoint.language(),spokenReplies.isSelected());content.add(conversation,BorderLayout.NORTH);content.add(new JScrollPane(body),BorderLayout.CENTER);setContentPane(content);setSize(660,740);setMinimumSize(new Dimension(480,460));setLocationRelativeTo(owner);
        voiceTest.addActionListener(e->startVoice(false));voiceLive.addActionListener(e->startVoice(true));camera.addActionListener(e->startCamera());
        arm.addActionListener(e->{if(filter!=null)filter.arm(arm.isSelected());hold.setValue(0);});
        stop.addActionListener(e->cancel());
        addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){if(job!=null){cancel();return;}closing=true;dispose();}});
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);buttons();
        new SwingWorker<RemoteProfile,Void>(){
            protected RemoteProfile doInBackground()throws Exception{
                Response r=RemoteClient.send(endpoint.port(),endpoint.request(Operation.PROFILE,"",100));
                if(!r.accepted()||!r.code().equals("PROFILE"))throw new java.io.IOException(r.code()+": "+r.detail());
                return RemoteProfile.decode(r.detail(),endpoint.language());
            }
            protected void done(){if(closing)return;try{
                profile=get();filter=new RemoteInput(profile);
                StringBuilder b=new StringBuilder("Voice threshold: "+profile.voiceThreshold()+"% | Gesture threshold: "+profile.gestureThreshold()+"%\n");
                profile.commands().forEach(c->b.append(c.phrase("en")).append('\n'));
                profile.gestures().forEach((g,id)->b.append(g).append(" → ").append(profile.commands().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow().phrase("en")).append('\n'));
                guide.setText(b.toString());guide.setCaretPosition(0);state.setText(profile.multimodal()?"Host authorized voice/gesture; test first.":"Host allows text only. Reopen an authorized host session.");
            }catch(Exception e){state.setText("Catalog unavailable; verify tunnel/session/version.");outcome.setText(String.valueOf(e.getCause()));}buttons();}
        }.execute();
    }
    private static void addRow(JPanel p,JComponent c){c.setAlignmentX(LEFT_ALIGNMENT);p.add(c);p.add(Box.createVerticalStrut(5));}
    private void buttons(){
        boolean ready=profile!=null, idle=job==null;
        voiceTest.setEnabled(ready&&idle&&voice.supports(endpoint.language()));
        voiceLive.setEnabled(ready&&idle&&profile.multimodal()&&voice.supports(endpoint.language()));
        camera.setEnabled(ready&&idle);cameraIndex.setEnabled(idle);spokenReplies.setEnabled(idle);
        arm.setEnabled(ready&&!idle&&aiReady&&profile.multimodal());stop.setEnabled(!idle);
    }
    private void cancel(){
        if(job!=null){job.cancel();state.setText("Stopping capture… An in-flight command may have executed.");}
        if(filter!=null)filter.arm(false);arm.setSelected(false);arm.setEnabled(false);
    }
    private void post(Job j,Runnable r){SwingUtilities.invokeLater(()->{if(job==j&&!j.cancelled.get()&&!closing)r.run();});}
    private void finished(Job j,String s){SwingUtilities.invokeLater(()->{if(job!=j)return;job=null;aiReady=false;filter.arm(false);arm.setSelected(false);meter.setValue(0);hold.setValue(0);conversation.ended();if(!closing){state.setText(j.cancelled.get()?"Capture stopped. Check host state if a command was in flight.":s);buttons();}});}
    private Response send(Job j,Request request)throws Exception{
        if(j.cancelled.get())throw new InterruptedException("Capture stopped");
        Response response=RemoteClient.send(endpoint.port(),request);
        post(j,()->outcome.setText(response.code()+"\n"+response.detail()));
        if(!response.accepted()&&!Set.of("DECLINED","LOW_CONFIDENCE","UNKNOWN_COMMAND").contains(response.code()))throw new java.io.IOException(response.code()+": session or request rejected");
        return response;
    }
    private void startVoice(boolean live){
        if(job!=null||profile==null)return;
        Job j=job=new Job();boolean speak=spokenReplies.isSelected();String lang=endpoint.language();
        conversation.reset(lang,speak);recognition.setText("No recognition event yet");buttons();state.setText(live?"Opening microphone for live commands…":"Opening microphone in test mode…");
        Thread.ofPlatform().daemon().start(()->{
            String end="Voice capture ended.";
            AtomicBoolean stopAfterReply=new AtomicBoolean();
            try{voice.listen(lang,profile.commands(),speak,j::attach,event->{
                if(j.cancelled.get())return "EXIT";
                if(event.kind().equals("error")){post(j,()->outcome.setText("Recognition error: "+event.detail()));return "EXIT";}
                // For ambiguous network outcomes, play the uncertainty response if available,
                // then terminate on next LISTENING (before accepting another utterance).
                if(event.kind().equals("listening")&&stopAfterReply.get())return "EXIT";
                if(event.kind().equals("ready")){post(j,()->{conversation.audioEvent(event);state.setText(live?"Listening — accepted final phrases are sent.":"Listening — TEST ONLY.");});return null;}
                if(Set.of("speaking","spoken","ttsError","listening").contains(event.kind())){
                    post(j,()->conversation.audioEvent(event));return null;
                }
                if(event.kind().equals("level")){post(j,()->meter.setValue(event.confidence()));return null;}
                post(j,()->recognition.setText(event.kind()+" · "+event.detail()+" · "+event.confidence()+"%"));
                if(!event.kind().equals("heard"))return null;
                if(event.value().equals("OFF")&&event.confidence()>=65)return "EXIT";
                post(j,()->{conversation.recognized(event.detail(),event.confidence());conversation.pending();});
                var request=filter.voice(endpoint,event,live);
                if(request.isEmpty()){
                    String reply=!live&&event.confidence()>=profile.voiceThreshold()&&profile.commands().stream().anyMatch(c->c.id().equals(event.value())&&c.phrase(lang).equalsIgnoreCase(event.detail().strip()))?RemoteVoiceReply.test(lang):RemoteVoiceReply.unmatched(lang);
                    post(j,()->{recognition.setText((live?"Not sent: below threshold or unmatched":"TEST ONLY")+" · "+event.detail()+" / "+event.confidence()+"%");conversation.response(reply,false);});return reply;
                }
                if(j.cancelled.get())return "EXIT";
                try{
                    Response response=RemoteClient.send(endpoint.port(),request.get());
                    String reply=RemoteVoiceReply.from(response,lang);
                    post(j,()->{outcome.setText(response.code()+"\n"+response.detail()+"\n"+reply);conversation.response(reply,response.accepted());});
                    if(!response.accepted()&&!Set.of("DECLINED","LOW_CONFIDENCE","UNKNOWN_COMMAND").contains(response.code()))stopAfterReply.set(true);
                    return reply;
                }catch(Exception e){
                    String reply=RemoteVoiceReply.uncertain(lang);stopAfterReply.set(true);
                    post(j,()->{outcome.setText("No confirmed action response.\n"+e.getMessage());conversation.response(reply,false);});return reply;
                }
            });}catch(Exception e){end="Voice unavailable: "+e.getClass().getSimpleName();}finally{finished(j,end);}
        });
    }
    private void startCamera(){
        if(job!=null||profile==null)return;Job j=job=new Job();buttons();state.setText("Opening local camera. Commands disarmed.");int index=(Integer)cameraIndex.getValue();
        Thread.ofPlatform().daemon().start(()->{
            String end="Camera capture ended.";
            try{stream.run(index,j::attach,f->{
                if(j.cancelled.get()||j.oneShotDone)return;
                // Backpressure: synchronous presentation and gate, never queue stale frames.
                FutureTask<RemoteInput.GestureResult> task=new FutureTask<>(()->{
                    if(j.cancelled.get()||job!=j||closing)return null;
                    aiReady=f.aiReady();preview.setText("");preview.setIcon(new ImageIcon(f.image().getScaledInstance(320,180,Image.SCALE_FAST)));
                    var result=filter.gesture(endpoint,f.gesture(),f.confidence(),System.nanoTime()/1_000_000,aiReady);
                    state.setText((aiReady?"AI ready":"Preview only")+" · "+f.gesture()+" · "+f.confidence()+"% · "+result.decision().stage());
                    hold.setValue(result.decision().progress());arm.setSelected(filter.armed());if(result.request().isPresent())aiReady=false;buttons();
                    return result;
                });SwingUtilities.invokeLater(task);
                try{var result=task.get();if(result!=null&&result.request().isPresent()){
                    send(j,result.request().get());
                    // Camera remains preview-only until deliberately rearmed. Disallow stale frames by stopping after action.
                    j.oneShotDone=true;Process process=j.process;if(process!=null)process.destroyForcibly();
                }}catch(Exception e){post(j,()->outcome.setText("No confirmed action response. Check host state before retry.\n"+e.getMessage()));j.oneShotDone=true;Process process=j.process;if(process!=null)process.destroyForcibly();}
            },s->post(j,()->state.setText(s)));}catch(Exception e){end="Camera unavailable: "+e.getClass().getSimpleName();}finally{finished(j,j.oneShotDone?"Gesture capture ended. Restart camera for another command.":end);}
        });
    }
}
