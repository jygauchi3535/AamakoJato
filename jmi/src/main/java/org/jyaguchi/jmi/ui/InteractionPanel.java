package org.jyaguchi.jmi.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.*;
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.deployment.Preferences;
import org.jyaguchi.jmi.media.*;
import org.jyaguchi.jmi.voice.*;
import org.jyaguchi.jmi.gesture.*;

/** Embeddable Swing component. All UI and dispatch operations are on the EDT. */
public final class InteractionPanel extends JPanel {
    private final Texts texts;
    private final Preferences prefs;
    private final CommandRegistry registry;
    private final Supplier<String> uiLocale,target;
    private final BiConsumer<JComponent,String> font;
    private final VoiceEngine voice;
    private final CameraProbe camera;
    private final GestureStream stream;
    private final GestureGate gate=new GestureGate(true);
    private final VoiceFeedback conversation=new VoiceFeedback();
    private final JLabel detection=new JLabel(),mapping=new JLabel(),streamInfo=new JLabel(),gateInfo=new JLabel(),voiceMode=new JLabel(),armInfo=new JLabel(),gestureOutcome=new JLabel(),windowInfo=new JLabel(),voiceInputStatus=new JLabel(),voiceAttemptStatus=new JLabel(),voiceLevelLabel=new JLabel();
    private final JProgressBar hold=new JProgressBar(0,100),liveVoiceMeter=new JProgressBar(0,100);
    private final JSpinner gestureThreshold,voiceThreshold;
    private final JButton enlarge;
    private JDialog previewWindow;
    private JLabel previewLarge;
    private String gateKey="gateNeutral";
    private GestureGate.Decision lastDecision;
    private String voiceModeKey="voiceInactive",voiceInputKey="voiceInputWaiting",voiceInputDetail="",voiceAttemptKey="voiceAttemptNone",voiceAttemptDetail="";
    private int voicePeak;
    private boolean voiceLevelSeen;
    private long lastVoiceLevelNanos;
    private javax.swing.Timer voiceMeterTimer;
    private final JCheckBox arm=new JCheckBox();
    private boolean aiReady;
    private String detected="None";
    private int detectedScore;
    private double frameRate;
    private final Path speechSample;
    private final Map<AbstractButton,String> buttonKeys=new LinkedHashMap<>();
    private final Map<JLabel,String> labelKeys=new LinkedHashMap<>();
    private final JLabel title=new JLabel(),targetLabel=new JLabel(),notice=new JLabel(),feedback=new JLabel(),heard=new JLabel(),cameraImage=new JLabel();
    private final JProgressBar meter=new JProgressBar(0,100);
    private final JComboBox<String> language=new JComboBox<>(Texts.LOCALES.toArray(String[]::new));
    private final JSpinner cameraIndex=new JSpinner(new SpinnerNumberModel(0,0,9,1));
    private final JTextArea guide=new JTextArea(6,18);
    private final JLabel languageLabel,guideLabel;
    private final JScrollPane guideScroll;
    private final JTextField input=new JTextField(18);
    private final JPanel cards=new JPanel(new BorderLayout());
    private final Map<String,JPanel> modeCards=new HashMap<>();
    private final JButton mic,recognize,listen,speaker,sample,confirm,stop,cam;
    private final JCheckBox replies;
    private String mode="voice",statusKey="ready",details="",recognized="";
    private Job job;
    private final JPanel gestureCardPinned=new JPanel(new BorderLayout(0,4));
    private final JLabel gestureConfirmation=new JLabel(),gestureCountdown=new JLabel();
    private final JButton cancelGestureButton=new JButton();
    private JDialog countdownPopup;
    private JLabel popupSeconds;
    private void cancelGestureByUser(){cancelPendingGesture("gestureUserCancelled");gate.reset();lastDecision=null;gateKey="gateNeutral";hold.setValue(0);refreshDetection();}
    private void showGesturePopup(String evidence,String hint,int delayMs){
        if(GraphicsEnvironment.isHeadless()||!isShowing())return;
        Window owner=SwingUtilities.getWindowAncestor(this);if(owner==null)return;
        closeGesturePopup();
        countdownPopup=new JDialog(owner,tr("gesturePopupTitle"),Dialog.ModalityType.MODELESS);
        countdownPopup.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        countdownPopup.addWindowListener(new java.awt.event.WindowAdapter(){@Override public void windowClosing(java.awt.event.WindowEvent e){cancelGestureByUser();}});
        JPanel content=new JPanel(new BorderLayout(10,12));content.setBorder(new EmptyBorder(16,22,16,22));content.setBackground(new Color(232,246,244));
        JPanel top=new JPanel(new GridLayout(0,1,0,5));top.setOpaque(false);
        JLabel heading=new JLabel(tr("gesturePending"),SwingConstants.CENTER);heading.setFont(heading.getFont().deriveFont(Font.BOLD,20f));font.accept(heading,heading.getText());
        JLabel hand=new JLabel("<html><div style='text-align:center'>"+html(tr("gestureHandRelease")).substring(6,html(tr("gestureHandRelease")).length()-7)+"</div></html>",SwingConstants.CENTER);font.accept(hand,tr("gestureHandRelease"));
        JLabel recognized=new JLabel(evidence,SwingConstants.CENTER);font.accept(recognized,evidence);
        top.add(heading);top.add(recognized);top.add(hand);
        content.add(top,BorderLayout.NORTH);
        JPanel clock=new JPanel(new BorderLayout());clock.setOpaque(false);
        JLabel clockCaption=new JLabel(tr("gestureCountdown"),SwingConstants.CENTER);clockCaption.setFont(clockCaption.getFont().deriveFont(Font.BOLD,16f));font.accept(clockCaption,clockCaption.getText());clock.add(clockCaption,BorderLayout.NORTH);
        popupSeconds=new JLabel(String.format(Locale.ROOT,"%.1f s",delayMs/1000.0),SwingConstants.CENTER);popupSeconds.setForeground(new Color(19,112,105));popupSeconds.setFont(popupSeconds.getFont().deriveFont(Font.BOLD,48f));clock.add(popupSeconds,BorderLayout.CENTER);content.add(clock,BorderLayout.CENTER);
        JPanel bottom=new JPanel(new BorderLayout(0,6));bottom.setOpaque(false);
        JLabel help=new JLabel("<html><div style='text-align:center'>"+html(hint).substring(6,html(hint).length()-7)+"</div></html>",SwingConstants.CENTER);font.accept(help,hint);bottom.add(help,BorderLayout.NORTH);
        JButton abort=new JButton(tr("gestureCancelButton"));font.accept(abort,abort.getText());abort.addActionListener(e->cancelGestureByUser());bottom.add(abort,BorderLayout.SOUTH);
        content.add(bottom,BorderLayout.SOUTH);countdownPopup.setContentPane(content);countdownPopup.setSize(480,320);countdownPopup.setLocationRelativeTo(owner);countdownPopup.setVisible(true);
    }
    private void closeGesturePopup(){if(countdownPopup!=null){countdownPopup.dispose();countdownPopup=null;popupSeconds=null;}}
    private Consumer<String> gestureTrace=message->{};
    private long lastGestureFrame=-1;
    private PendingGesture pendingGesture;
    private final javax.swing.Timer gestureTimer=new javax.swing.Timer(100,e->tickGesture());
    private record PendingGesture(Job job,String target,String command,GesturePlan plan,long started){}
    public void setGestureTrace(Consumer<String> trace){gestureTrace=Objects.requireNonNull(trace);}
    private long gestureNow(){return System.nanoTime()/1_000_000;}
    private void traceGesture(PendingGesture p,String phase){gestureTrace.accept(p.target()+" | "+p.command()+" | +"+Math.max(0,gestureNow()-p.started())+" ms | "+phase);}
    private void clearGestureCountdown(){gestureTimer.stop();closeGesturePopup();gestureCountdown.setVisible(false);cancelGestureButton.setVisible(false);gestureCardPinned.revalidate();}
    private void cancelPendingGesture(String reason){
        PendingGesture p=pendingGesture;if(p==null)return;
        pendingGesture=null;p.plan().cancel().run();clearGestureCountdown();
        traceGesture(p,"CANCELLED: "+reason);setStatus("gestureCancelled",tr(reason));
    }
    private void tickGesture(){
        PendingGesture p=pendingGesture;if(p==null){clearGestureCountdown();return;}
        long now=gestureNow();
        if(job!=p.job()||!mode.equals("gesture")||!Objects.equals(target.get(),p.target())||!arm.isSelected()||!aiReady||!p.plan().valid().getAsBoolean()){
            cancelPendingGesture("gestureConditionsChanged");return;
        }
        if(lastGestureFrame<0||now-lastGestureFrame>GestureGate.MAX_GAP_MS){cancelPendingGesture("gestureCameraLost");return;}
        long remaining=p.plan().delayMs()-(now-p.started());
        if(remaining>0){
            String seconds=String.format(Locale.ROOT,"%.1f s",Math.ceil(remaining/100.0)/10.0);
            setLabel(gestureCountdown,tr("gestureCountdown")+" "+seconds);
            if(popupSeconds!=null)popupSeconds.setText(seconds);
            gestureCountdown.setVisible(true);cancelGestureButton.setVisible(true);return;
        }
        pendingGesture=null;clearGestureCountdown();
        Result result=p.plan().commit().get();
        traceGesture(p,result.accepted()?"ACTION_DISPATCHED":"ACTION_DECLINED");
        setStatus(result.message(),result.reply().isBlank()?result.detail():result.reply()+"\n"+result.detail());
    }
    private void prepareGesture(Job j,String pinned,String command,int approved){
        if(pendingGesture!=null)return; // one reservation at a time
        GesturePlan plan=registry.prepareGesture(new Intent(pinned,command,Modality.GESTURE,approved,false,uiLocale.get()));
        Result result=plan.result();
        String evidence=command+" · "+tr("gesture."+detected)+" / "+approved+"%";
        if(!plan.deferred()){
            setStatus(result.message(),evidence+"\n"+tr("gestureHandRelease")+(result.detail().isBlank()?"":" — "+result.detail())+(result.reply().isBlank()?"":"\n"+result.reply()));
            return;
        }
        pendingGesture=new PendingGesture(j,pinned,command,plan,gestureNow());traceGesture(pendingGesture,"RECOGNIZED; ACTION_PENDING");
        String cats=registry.gestures().entrySet().stream().filter(e->plan.cancelCommands().contains(e.getValue())).map(e->tr("gesture."+e.getKey())).collect(java.util.stream.Collectors.joining(" / "));
        String hint=cats.isBlank()?tr("gestureCancelButton"):tr("gestureCancelHint")+" "+cats;
        setStatus("gesturePending",evidence+"\n"+tr("gestureHandRelease")+"\n"+hint);
        showGesturePopup(evidence,hint,plan.delayMs());gestureTimer.start();tickGesture();
    }

    private Consumer<Boolean> audioGate=muted->{};
    private Consumer<String> voiceTrace=message->{};
    public void setVoiceLifecycle(Consumer<Boolean> gate,Consumer<String> trace){audioGate=Objects.requireNonNull(gate);voiceTrace=Objects.requireNonNull(trace);}
    private void mute(Job j,boolean muted){if(j.muted!=muted){j.muted=muted;audioGate.accept(muted);}}
    private void trace(Job j,String event){if(j.heardAt!=0)voiceTrace.accept(j.command+" | +"+((System.nanoTime()-j.heardAt)/1_000_000)+" ms | "+event);}
    private void release(Job j,String reason){
        if(j.replyTimer!=null){j.replyTimer.stop();j.replyTimer=null;}
        if(j.plan!=null){var plan=j.plan;j.plan=null;plan.cancel().run();trace(j,"CANCELLED: "+reason);conversation.action("Pending action cancelled","保留中の操作を取り消し");conversation.correctedOutcome(locale().equals("ja")?"開始を取り消しました。":"Pending start cancelled.");setStatus("declined",reason);}
        j.speaking=false;mute(j,false);
    }
    private void waitForReply(Job j){
        if(j.replyTimer!=null)j.replyTimer.stop();
        j.replyTimer=new javax.swing.Timer(20000,e->{if(job==j){release(j,"reply timeout");deactivate();conversation.action("Reply timed out; no pending start","応答タイムアウト・開始中止");setStatus("voiceFailed","Speech reply timeout.");}});
        j.replyTimer.setRepeats(false);j.replyTimer.start();
    }
    private boolean initializing=true;
    private static final class Job {
        final AtomicBoolean cancelled=new AtomicBoolean();
        volatile Process process;
        VoicePlan plan;
        boolean speakerReady,speaking,muted;
        long heardAt;
        String command="";
        javax.swing.Timer replyTimer;
        void attach(Process p){process=p;if(cancelled.get())p.destroyForcibly();}
        void cancel(){cancelled.set(true);Process p=process;if(p!=null)p.destroyForcibly();}
    }
    public InteractionPanel(Path root,Texts texts,Preferences prefs,CommandRegistry registry,Supplier<String> uiLocale,Supplier<String> target,BiConsumer<JComponent,String> font) {
        this(root,texts,prefs,registry,uiLocale,target,font,new WindowsVoice(root.resolve("tools/powershell/WindowsVoice.ps1")),new CameraDiagnostics(root.resolve("tools/python/camera_test.py")),new MediaPipeStream(root));
    }
    public InteractionPanel(Path root,Texts texts,Preferences prefs,CommandRegistry registry,Supplier<String> uiLocale,Supplier<String> target,BiConsumer<JComponent,String> font,VoiceEngine voice,CameraProbe camera) {
        this(root,texts,prefs,registry,uiLocale,target,font,voice,camera,null);
    }
    public InteractionPanel(Path root,Texts texts,Preferences prefs,CommandRegistry registry,Supplier<String> uiLocale,Supplier<String> target,BiConsumer<JComponent,String> font,VoiceEngine voice,CameraProbe camera,GestureStream stream) {
        super(new BorderLayout(0,8));this.texts=texts;this.prefs=prefs;this.registry=registry;this.uiLocale=uiLocale;this.target=target;this.font=font;
        gestureThreshold=new JSpinner(new SpinnerNumberModel(registry.gestureThreshold(),60,95,5));
        voiceThreshold=new JSpinner(new SpinnerNumberModel(registry.voiceThreshold(),60,95,5));
        this.voice=Objects.requireNonNull(voice);this.camera=Objects.requireNonNull(camera);this.stream=stream;
        speechSample=root.resolve("tools/powershell/SpeakerSample.ps1");
        setName("jmiInteractionPanel");setBackground(new Color(238,245,247));setBorder(new EmptyBorder(10,10,10,10));
        setPreferredSize(new Dimension(370,580));setMinimumSize(new Dimension(300,220));
        JPanel body=new ScrollBody();body.setBackground(getBackground());body.setOpaque(true);
        JPanel header=column();header.setBackground(new Color(25,49,65));header.setOpaque(true);header.setBorder(new EmptyBorder(10,10,10,10));
        title.setForeground(Color.WHITE);title.setFont(title.getFont().deriveFont(Font.BOLD,17f));labelKeys.put(title,"title");header.add(title);
        targetLabel.setForeground(new Color(193,222,225));header.add(targetLabel);header.setMaximumSize(new Dimension(Integer.MAX_VALUE,85));body.add(header);
        var modes=new JPanel(new GridLayout(1,3,5,0));modes.setOpaque(false);modes.setAlignmentX(LEFT_ALIGNMENT);modes.setMaximumSize(new Dimension(Integer.MAX_VALUE,34));
        var group=new ButtonGroup();
        for(String key:List.of("voice","gesture","text")){
            var b=new JToggleButton();b.setName("jmi-"+key);buttonKeys.put(b,key);group.add(b);modes.add(b);b.setSelected(key.equals(mode));b.addActionListener(e->selectMode(key));
        }
        body.add(Box.createVerticalStrut(8));body.add(modes);
        body.add(Box.createVerticalStrut(8));
        // Voice and text use an explicit command language. Interface language is inherited from the service.
        languageLabel=label("language");body.add(languageLabel);language.setName("jmi-language");
        language.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean selected,boolean focus){
                super.getListCellRendererComponent(l,v,i,selected,focus);String s=texts.get(uiLocale.get(),"lang."+v);setText(s);font.accept(this,s);return this;
            }
        });
        String saved=prefs.get("language",uiLocale.get());
        language.setSelectedItem(Texts.LOCALES.contains(saved)?saved:"en");language.setAlignmentX(LEFT_ALIGNMENT);language.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));body.add(language);
        language.addActionListener(e->{if(!initializing){deactivate();resetConversation();save("language",locale());translate();}});
        JPanel voiceCard=column();
        JLabel audioTitle=label("audioTitle"),speechTitle=label("speechTitle");
        mic=button("mic",()->startMic());mic.setName("jmi-microphone");
        meter.setAlignmentX(LEFT_ALIGNMENT);meter.setMaximumSize(new Dimension(Integer.MAX_VALUE,22));meter.setStringPainted(true);meter.setName("jmi-level");
        speaker=button("speaker",()->startSpeaker(false));sample=button("sample",()->startSpeaker(true));
        confirm=button("heardTone",()->{setStatus("speakerConfirmed","");save("speakerTest","confirmed");});
        confirm.setEnabled(false);
        voiceCard.add(speechTitle);
        replies=new JCheckBox();buttonKeys.put(replies,"replies");replies.setSelected(true);replies.setAlignmentX(LEFT_ALIGNMENT);voiceCard.add(replies);
        voiceCard.add(label("voiceInstructions"));
        voiceMode.setName("jmi-voice-mode");feedback.setName("jmi-feedback");heard.setName("jmi-heard");voiceCard.add(voiceMode);
        voiceLevelLabel.setName("jmi-live-voice-label");voiceCard.add(voiceLevelLabel);
        liveVoiceMeter.setName("jmi-live-voice-meter");liveVoiceMeter.setAlignmentX(LEFT_ALIGNMENT);liveVoiceMeter.setMaximumSize(new Dimension(Integer.MAX_VALUE,24));liveVoiceMeter.setStringPainted(true);liveVoiceMeter.setForeground(new Color(19,112,105));voiceCard.add(liveVoiceMeter);
        voiceInputStatus.setName("jmi-voice-input-status");voiceCard.add(voiceInputStatus);
        voiceAttemptStatus.setName("jmi-voice-attempt");voiceCard.add(voiceAttemptStatus);
        voiceMeterTimer=new javax.swing.Timer(250,e->{
            if(voiceLevelSeen&&System.nanoTime()-lastVoiceLevelNanos>1_500_000_000L){
                liveVoiceMeter.setValue(0);liveVoiceMeter.setString(tr("voiceLevelStale")+" · "+tr("voicePeak")+" "+voicePeak+"%");
            }
        });
        voiceCard.add(label("voiceThreshold"));voiceThreshold.setName("jmi-voice-threshold");voiceThreshold.setAlignmentX(LEFT_ALIGNMENT);voiceThreshold.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));voiceCard.add(voiceThreshold);
        voiceThreshold.addChangeListener(e->{if(!initializing){deactivate();registry.setVoiceThreshold((Integer)voiceThreshold.getValue());translate();}});
        recognize=button("recognize",()->startVoice(true));recognize.setName("jmi-voice-test");
        listen=button("listen",()->startVoice(false));listen.setName("jmi-voice-live");listen.setBackground(new Color(19,112,105));listen.setForeground(Color.WHITE);
        voiceCard.add(listen,0);voiceCard.add(recognize,1);voiceCard.add(voiceMode,2);voiceCard.add(voiceLevelLabel,3);voiceCard.add(liveVoiceMeter,4);voiceCard.add(voiceInputStatus,5);voiceCard.add(voiceAttemptStatus,6);

        voiceCard.add(Box.createVerticalStrut(8));voiceCard.add(audioTitle);voiceCard.add(mic);voiceCard.add(meter);voiceCard.add(speaker);voiceCard.add(sample);voiceCard.add(confirm);
        JPanel gestureCard=column();gestureCard.add(label("cameraTitle"));gestureCard.add(label("cameraIndex"));gestureCard.add(cameraIndex);
        cam=button(stream==null?"camera":"streamStart",()->startCamera());cam.setName("jmi-camera-test");gestureCard.add(cam);
        if(stream!=null){
            buttonKeys.put(arm,"gestureArm");arm.setName("jmi-gesture-arm");arm.setAlignmentX(LEFT_ALIGNMENT);
            armInfo.setName("jmi-arm-status");gestureCard.add(arm);gestureCard.add(armInfo);
            gestureOutcome.setName("jmi-gesture-outcome");
            arm.addActionListener(e->{cancelPendingGesture("gestureDisarmedReason");gate.reset();lastDecision=null;gateKey="gateNeutral";hold.setValue(0);setStatus(arm.isSelected()?"gestureArmed":"gestureTestMode","");refreshDetection();});
        }
        cameraIndex.setAlignmentX(LEFT_ALIGNMENT);cameraIndex.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));cameraImage.setAlignmentX(LEFT_ALIGNMENT);cameraImage.setHorizontalAlignment(SwingConstants.CENTER);cameraImage.setPreferredSize(new Dimension(320,180));cameraImage.setMinimumSize(new Dimension(300,180));cameraImage.setMaximumSize(new Dimension(Integer.MAX_VALUE,180));cameraImage.setOpaque(true);cameraImage.setBackground(new Color(34,49,63));cameraImage.setForeground(Color.WHITE);
        enlarge=button("enlargePreview",this::openPreview);
        if(stream==null){gestureCard.add(cameraImage);gestureCard.add(enlarge);gestureCard.add(label("gestureUnavailable"));}
        else {
            detection.setName("jmi-detection");streamInfo.setName("jmi-stream-info");
            gestureCard.add(streamInfo);gestureCard.add(detection);
            gestureCard.add(label("gestureThreshold"));gestureThreshold.setName("jmi-gesture-threshold");gestureThreshold.setAlignmentX(LEFT_ALIGNMENT);gestureThreshold.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));gestureCard.add(gestureThreshold);
            gestureThreshold.addChangeListener(e->{if(!initializing){cancelPendingGesture("gestureConditionsChanged");arm.setSelected(false);gate.reset();lastDecision=null;registry.setGestureThreshold((Integer)gestureThreshold.getValue());gateKey="gateNeutral";hold.setValue(0);setStatus("gestureTestMode","");refreshDetection();}});
            gateInfo.setName("jmi-gate-status");gestureCard.add(gateInfo);
            hold.setName("jmi-hold-progress");hold.setAlignmentX(LEFT_ALIGNMENT);hold.setMaximumSize(new Dimension(Integer.MAX_VALUE,20));hold.setStringPainted(true);gestureCard.add(hold);
            windowInfo.setName("jmi-window-info");gestureCard.add(windowInfo);gestureCard.add(gestureOutcome);
            gestureCard.add(cameraImage);gestureCard.add(enlarge);
            gestureCard.add(label("gestureGuide"));gestureCard.add(mapping);
            gestureCard.add(label("gestureHold"));
        }
        gestureCard.add(label("cameraPrivacy"));
        try{cameraIndex.setValue(Math.max(0,Math.min(9,Integer.parseInt(prefs.get("cameraIndex","0")))));}catch(NumberFormatException ignored){}
        cameraIndex.addChangeListener(e->{if(!initializing){deactivate();save("cameraIndex",cameraIndex.getValue().toString());}});
        JPanel textCard=column();textCard.add(label("textHelp"));input.setAlignmentX(LEFT_ALIGNMENT);input.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));input.setName("jmi-text-input");textCard.add(input);
        JButton send=button("send",this::sendText);send.setName("jmi-send");textCard.add(send);input.addActionListener(e->sendText());
        modeCards.put("voice",voiceCard);modeCards.put("gesture",gestureCard);modeCards.put("text",textCard);
        cards.setAlignmentX(LEFT_ALIGNMENT);cards.setOpaque(false);cards.add(voiceCard,BorderLayout.CENTER);
        guideLabel=label("guideTitle");
        guide.setName("jmi-command-guide");guide.setEditable(false);guide.setLineWrap(true);guide.setWrapStyleWord(true);guide.setBorder(new EmptyBorder(6,6,6,6));guide.setBackground(Color.WHITE);
        guideScroll=new JScrollPane(guide);guideScroll.setAlignmentX(LEFT_ALIGNMENT);guideScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE,150));
        body.add(Box.createVerticalStrut(5));body.add(notice);
        feedback.setOpaque(true);feedback.setBackground(Color.WHITE);feedback.setBorder(new EmptyBorder(6,6,6,6));body.add(feedback);body.add(heard);
        stop=button("stop",this::deactivate);body.add(stop);body.add(Box.createVerticalStrut(5));body.add(cards);placeGuide();
        body.add(Box.createVerticalGlue());
        var scroll=new JScrollPane(body);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(16);scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);add(scroll,BorderLayout.CENTER);
        // A pinned card remains visible even when the controls are scrolled.
        gestureCardPinned.setBorder(new javax.swing.border.CompoundBorder(new javax.swing.border.LineBorder(new Color(145,178,176)),new EmptyBorder(6,8,6,8)));
        gestureCardPinned.setBackground(new Color(232,246,244));gestureCardPinned.setOpaque(true);
        gestureConfirmation.setName("jmi-gesture-confirmation");gestureCountdown.setName("jmi-gesture-countdown");cancelGestureButton.setName("jmi-gesture-cancel");
        gestureCountdown.setFont(gestureCountdown.getFont().deriveFont(Font.BOLD,16f));
        JPanel countdownControls=new JPanel(new BorderLayout(0,3));countdownControls.setOpaque(false);
        countdownControls.add(gestureCountdown,BorderLayout.NORTH);countdownControls.add(cancelGestureButton,BorderLayout.SOUTH);
        gestureCardPinned.add(gestureConfirmation,BorderLayout.NORTH);gestureCardPinned.add(countdownControls,BorderLayout.CENTER);
        buttonKeys.put(cancelGestureButton,"gestureCancelButton");cancelGestureButton.addActionListener(e->cancelGestureByUser());
        clearGestureCountdown();
        JPanel pinnedFeedback=new JPanel(new BorderLayout());pinnedFeedback.setOpaque(false);pinnedFeedback.add(conversation,BorderLayout.NORTH);pinnedFeedback.add(gestureCardPinned,BorderLayout.CENTER);add(pinnedFeedback,BorderLayout.NORTH);
        conversation.reset(locale(),replies.isSelected());initializing=false;translate();
    }
    private static final class ScrollBody extends JPanel implements Scrollable {
        ScrollBody(){setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));}
        public Dimension getPreferredScrollableViewportSize(){return new Dimension(340,580);}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 16;}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(16,r.height-32);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private JPanel column(){var p=new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setOpaque(false);p.setAlignmentX(LEFT_ALIGNMENT);return p;}
    private JLabel label(String key){var l=new JLabel();labelKeys.put(l,key);l.setAlignmentX(LEFT_ALIGNMENT);return l;}
    private JButton button(String key,Runnable action){var b=new JButton();buttonKeys.put(b,key);b.setAlignmentX(LEFT_ALIGNMENT);b.setMaximumSize(new Dimension(Integer.MAX_VALUE,29));b.addActionListener(e->action.run());return b;}
    private String tr(String key){return texts.get(uiLocale.get(),key);}
    private String locale(){return Objects.toString(language.getSelectedItem(),"en");}
    private void resetConversation(){conversation.reset(locale(),replies.isSelected());}
    private static String html(String s){return "<html>"+s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>")+"</html>";}
    private void setLabel(JLabel l,String s){
        if(Objects.equals(l.getToolTipText(),s))return;
        font.accept(l,s);l.setAlignmentX(LEFT_ALIGNMENT);
        // A fixed wrap bound keeps long translations and diagnostics inside the narrow sidebar.
        l.setText("<html><div style='width: 285px'>"+html(s).substring(6,html(s).length()-7)+"</div></html>");l.setToolTipText(s);
        l.setMaximumSize(new Dimension(Integer.MAX_VALUE,l.getPreferredSize().height+4));
    }
    private void setStatus(String key,String detail){statusKey=key;details=detail;
        String message=tr(key)+(detail.isBlank()?"":"\n"+detail);setLabel(feedback,message);
        if(mode.equals("gesture")){setLabel(gestureOutcome,message);setLabel(gestureConfirmation,message);}
    }
    private void refreshVoiceInput(){
        setLabel(voiceInputStatus,tr(voiceInputKey)+(voiceInputDetail.isBlank()?"":" ("+voiceInputDetail+")"));
        setLabel(voiceAttemptStatus,tr(voiceAttemptKey)+(voiceAttemptDetail.isBlank()?"":": "+voiceAttemptDetail));
        setLabel(voiceLevelLabel,tr("voiceLiveLevel"));
        if(!voiceLevelSeen)liveVoiceMeter.setString(tr("voiceLevelWaiting"));
        if(mode.equals("voice")){cards.setMaximumSize(new Dimension(Integer.MAX_VALUE,cards.getPreferredSize().height));cards.revalidate();}
    }
    private void voiceAttempt(String key,String detail){voiceAttemptKey=key;voiceAttemptDetail=detail;refreshVoiceInput();}
    private void resetVoiceTelemetry(){
        if(voiceMeterTimer!=null)voiceMeterTimer.stop();
        voicePeak=0;voiceLevelSeen=false;lastVoiceLevelNanos=0;
        liveVoiceMeter.setValue(0);liveVoiceMeter.setString(tr("voiceLevelWaiting"));voiceAttempt("voiceAttemptNone","");
    }
    private void voiceLevel(int value){
        if(value<0||value>100)return;
        voiceLevelSeen=true;voicePeak=Math.max(voicePeak,value);lastVoiceLevelNanos=System.nanoTime();
        liveVoiceMeter.setValue(value);liveVoiceMeter.setString(value+"% · "+tr("voicePeak")+" "+voicePeak+"%");
    }
    private void voiceInput(String key,String detail){voiceInputKey=key;voiceInputDetail=detail;refreshVoiceInput();}
    private void save(String key,String value){try{prefs.put(key,value);}catch(Exception e){setStatus("settingsFailed","");}}
    public void translate(){
        buttonKeys.forEach((b,k)->{String s=tr(k);font.accept(b,s);b.setText(s);});
        labelKeys.forEach((l,k)->setLabel(l,tr(k)));
        font.accept(language,tr("lang."+locale()));language.repaint();
        StringJoiner list=new StringJoiner("\n");
        registry.commands().forEach(c->list.add(c.phrase(locale())));
        if(mode.equals("voice")&&voice.supports(locale()))list.add(locale().equals("ja")?"音声終了":"Stop listening");
        guide.setText(list.toString());font.accept(guide,list.toString());guide.setCaretPosition(0);
        setLabel(targetLabel,tr("target")+": "+Objects.toString(target.get(),tr("noTarget")));
        setLabel(notice,mode.equals("voice")?(voice.supports(locale())?tr("voiceLocal"):tr("speechUnsupported")):mode.equals("gesture")?tr("cameraPrivacy"):tr("textHelp"));
        setLabel(heard,recognized.isBlank()?tr("nothingHeard"):tr("heard")+": "+recognized);
        if(cameraImage.getIcon()==null){font.accept(cameraImage,tr("cameraPreview"));cameraImage.setText(tr("cameraPreview"));}
        languageLabel.setVisible(!mode.equals("gesture"));language.setVisible(!mode.equals("gesture"));guideLabel.setVisible(!mode.equals("gesture"));guideScroll.setVisible(!mode.equals("gesture"));heard.setVisible(mode.equals("voice"));conversation.setVisible(mode.equals("voice"));gestureCardPinned.setVisible(mode.equals("gesture"));
        if(stream!=null){
            StringJoiner gestures=new StringJoiner("\n");
            registry.gestures().forEach((g,id)->registry.commands().stream().filter(c->c.id().equals(id)).findFirst().ifPresent(c->gestures.add(tr("gesture."+g)+" → "+c.phrase(uiLocale.get()))));
            setLabel(mapping,gestures.toString());
            refreshDetection();
        }
        setLabel(voiceMode,tr(voiceModeKey));refreshVoiceInput();setStatus(statusKey,details);cards.setMaximumSize(new Dimension(Integer.MAX_VALUE,cards.getPreferredSize().height));updateButtons();revalidate();
    }
    private void placeGuide(){
        if(guideLabel.getParent()!=null)guideLabel.getParent().remove(guideLabel);
        if(guideScroll.getParent()!=null)guideScroll.getParent().remove(guideScroll);
        if(mode.equals("voice")){
            JPanel destination=modeCards.get("voice");
            int at=0;for(int i=0;i<destination.getComponentCount();i++)if(destination.getComponent(i)==mic){at=Math.max(0,i-1);break;}
            destination.add(guideLabel,at);destination.add(guideScroll,at+1);
        }else if(mode.equals("text")){modeCards.get("text").add(guideLabel);modeCards.get("text").add(guideScroll);}
    }
    private void updateButtons(){
        boolean busy=job!=null;
        mic.setEnabled(!busy);speaker.setEnabled(!busy);sample.setEnabled(!busy&&voice.supports(locale()));cam.setEnabled(!busy);cameraIndex.setEnabled(!busy);
        recognize.setEnabled(!busy&&voice.supports(locale()));listen.setEnabled(!busy&&voice.supports(locale())&&target.get()!=null);
        stop.setEnabled(busy);replies.setEnabled(!busy);language.setEnabled(!busy);voiceThreshold.setEnabled(!busy);enlarge.setEnabled(cameraImage.getIcon()!=null);
        arm.setEnabled(busy&&aiReady&&target.get()!=null&&mode.equals("gesture")&&!registry.gestures().isEmpty());
    }
    public void selectMode(String next){if(!Set.of("voice","gesture","text").contains(next))throw new IllegalArgumentException();deactivate();conversation.reset(locale(),replies.isSelected());mode=next;cards.removeAll();cards.add(modeCards.get(next),BorderLayout.CENTER);placeGuide();cards.revalidate();cards.repaint();translate();if(next.equals("gesture"))startCamera();}
    public void targetChanged(){deactivate();conversation.reset(locale(),replies.isSelected());translate();}
    public void deactivate(){
        cancelPendingGesture("gestureConditionsChanged");lastGestureFrame=-1;
        if(job!=null){release(job,"capture stopped");job.cancel();job=null;}
        meter.setValue(0);cameraImage.setIcon(null);recognized="";confirm.setEnabled(false);
        aiReady=false;detected="None";detectedScore=0;frameRate=0;arm.setSelected(false);gate.reset();lastDecision=null;gateKey="gateNeutral";hold.setValue(0);voiceModeKey="voiceInactive";resetVoiceTelemetry();voiceInput("voiceInputWaiting","");closePreview();
        conversation.ended();setStatus("ready","");translate();
    }
    private Job begin(String status){if(job!=null)return null;job=new Job();confirm.setEnabled(false);setStatus(status,"");updateButtons();return job;}
    private void post(Job j,Runnable r){SwingUtilities.invokeLater(()->{if(job==j&&!j.cancelled.get())r.run();});}
    private void finish(Job j,String key,String detail,Runnable extra){post(j,()->{cancelPendingGesture("gestureCameraLost");lastGestureFrame=-1;release(j,"session ended");job=null;extra.run();setStatus(key,detail);updateButtons();revalidate();repaint();});}
    private void background(Runnable work){Thread.ofPlatform().daemon().start(work);}
    private void startMic(){
        Job j=begin("micRunning");if(j==null)return;
        background(()->{try{boolean signal=AudioDiagnostics.microphone(j.cancelled,v->post(j,()->meter.setValue(v)));
            finish(j,signal?"micReady":"micQuiet","",()->{if(signal)save("microphoneTest","signal");});}
            catch(Exception e){finish(j,"micFailed",e.getClass().getSimpleName(),()->{});}});
    }
    private void startSpeaker(boolean spoken){
        Job j=begin("speakerRunning");if(j==null)return;String lang=locale();
        background(()->{try{
            if(spoken){
                var p=new ProcessBuilder("powershell.exe","-NoProfile","-NonInteractive","-File",speechSample.toString(),"-Language",lang).redirectErrorStream(true).start();j.attach(p);
                if(!p.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();throw new java.io.IOException();}
                if(p.exitValue()!=0)throw new java.io.IOException();
            }else AudioDiagnostics.speaker(j.cancelled);
            finish(j,"speakerCheck","",()->confirm.setEnabled(true));
        }catch(Exception e){finish(j,"speakerFailed",e.getClass().getSimpleName(),()->{});}});
    }
    private void startCamera(){
        if(stream!=null){startStream();return;}
        cameraImage.setIcon(null);font.accept(cameraImage,tr("cameraPreview"));cameraImage.setText(tr("cameraPreview"));
        Job j=begin("cameraRunning");if(j==null)return;int index=(Integer)cameraIndex.getValue();
        background(()->{try{var result=camera.test(index,j::attach);finish(j,result.code(),"",()->{
            if(result.image()!=null){cameraImage.setText("");cameraImage.setIcon(new ImageIcon(result.image().getScaledInstance(300,169,Image.SCALE_SMOOTH)));save("cameraTest","frame");}
        });}catch(Exception e){finish(j,"cameraFailed",e.getClass().getSimpleName(),()->{});}});
    }
    private void closePreview(){if(previewWindow!=null){previewWindow.dispose();previewWindow=null;previewLarge=null;}}
    private void openPreview(){
        if(cameraImage.getIcon()==null||GraphicsEnvironment.isHeadless())return;
        closePreview();previewWindow=new JDialog(SwingUtilities.getWindowAncestor(this),tr("cameraPreview"),Dialog.ModalityType.MODELESS);
        previewLarge=new JLabel(){@Override protected void paintComponent(Graphics g){
            super.paintComponent(g);var icon=cameraImage.getIcon();if(icon instanceof ImageIcon im){
                double scale=Math.min((double)getWidth()/im.getIconWidth(),(double)getHeight()/im.getIconHeight());
                int w=(int)(im.getIconWidth()*scale),h=(int)(im.getIconHeight()*scale);
                g.drawImage(im.getImage(),(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);
            }
        }};
        previewLarge.setOpaque(true);previewLarge.setBackground(Color.BLACK);previewWindow.add(previewLarge);
        previewWindow.setSize(660,400);previewWindow.setLocationRelativeTo(this);previewWindow.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);previewWindow.setVisible(true);
    }
    private void refreshDetection(){
        setLabel(streamInfo,(aiReady?tr("gestureAiReady"):tr("gesturePreviewOnly"))+String.format(Locale.ROOT," / %.1f fps",frameRate));
        setLabel(detection,tr("gestureDetected")+": "+tr("gesture."+detected)+(detectedScore>0?" / "+detectedScore+"%":""));
        setLabel(armInfo,tr(arm.isSelected()?"gestureArmed":"gestureDisarmed"));
        setLabel(gateInfo,tr(gateKey)+(gateKey.equals("gateLow")?" ("+detectedScore+"% / "+registry.gestureThreshold()+"%)":""));
        String metrics=lastDecision==null||lastDecision.windowScore()<0?"—":lastDecision.windowScore()+"% / "+registry.gestureThreshold()+"%  ·  "+lastDecision.qualified()+"/"+lastDecision.samples();
        setLabel(windowInfo,tr("gestureWindow")+": "+metrics);
        hold.setString(hold.getValue()+"%"+(lastDecision!=null&&lastDecision.stage()==GestureGate.Stage.LATCHED?" ✓":""));
        if(mode.equals("gesture")){cards.setMaximumSize(new Dimension(Integer.MAX_VALUE,cards.getPreferredSize().height));cards.revalidate();}
    }
    private void onStreamFrame(Job j,String pinned,GestureStream.Frame f){
        if(job!=j||j.cancelled.get()||!mode.equals("gesture"))return;
        if(!Objects.equals(pinned,target.get())){deactivate();return;}
        long now=gestureNow();
        if(pendingGesture!=null&&lastGestureFrame>=0&&now-lastGestureFrame>GestureGate.MAX_GAP_MS)cancelPendingGesture("gestureCameraLost");
        lastGestureFrame=now;
        cameraImage.setText("");cameraImage.setIcon(new ImageIcon(f.image()));if(previewLarge!=null)previewLarge.repaint();enlarge.setEnabled(true);
        boolean wasReady=aiReady;
        aiReady=f.aiReady();detected=f.gesture();detectedScore=f.confidence();frameRate=f.fps();
        if(!aiReady){cancelPendingGesture("gestureCameraLost");arm.setSelected(false);gate.reset();lastDecision=null;gateKey="gateNeutral";hold.setValue(0);}
        if(wasReady!=aiReady)updateButtons();
        if(aiReady){
            String command=registry.gestures().get(detected);
            // Cancellation cannot start or stop machinery; a clear configured cancel pose
            // may withdraw a pending start without requiring a second full hold.
            if(pendingGesture!=null&&command!=null&&pendingGesture.plan().cancelCommands().contains(command)&&detectedScore>=registry.gestureThreshold()){
                cancelPendingGesture("gestureUserCancelled");gate.reset();lastDecision=null;gateKey="gateNeutral";hold.setValue(0);refreshDetection();return;
            }
            var decision=gate.evaluate(detected,detectedScore,System.nanoTime()/1_000_000,command!=null,registry.gestureThreshold());
            lastDecision=decision;
            gateKey=switch(decision.stage()){
                case NEUTRAL->"gateNeutral";case READY->"gateReady";case LOW_SCORE->"gateLow";
                case UNMAPPED->"gateUnmapped";case HOLDING->"gateHolding";case LATCHED->"gateLatched";
                case RECOVERING->"gateRecovering";case UNSTABLE->"gateUnstable";case STREAM_GAP->"gateGap";
            };
            hold.setValue(decision.progress());
            var approved=decision.approval();
            if(approved.isPresent()){
                if(arm.isSelected()&&pinned!=null){
                    prepareGesture(j,pinned,command,approved.get());
                }else setStatus("dryRun",command+" · "+tr("gesture."+detected)+" / "+approved.get()+"%\n"+tr("gestureHandRelease"));
            }
        }
        if(pendingGesture!=null)tickGesture();
        refreshDetection();
    }
    private void startStream(){
        cameraImage.setIcon(null);cameraImage.setText(tr("cameraPreview"));
        Job j=begin("cameraRunning");if(j==null)return;
        String pinned=target.get();int index=(Integer)cameraIndex.getValue();
        aiReady=false;arm.setSelected(false);gate.reset();lastDecision=null;updateButtons();
        var lastStatus=new java.util.concurrent.atomic.AtomicReference<>("streamEnded");
        background(()->{try{
            stream.run(index,j::attach,frame->{
                // One synchronous delivery per frame: no unbounded EDT queue or stale commands.
                try{SwingUtilities.invokeAndWait(()->onStreamFrame(j,pinned,frame));}
                catch(Exception ex){j.cancel();throw new RuntimeException(ex);}
            },key->{
                if(!key.equals("gestureAiReady")&&!key.equals("gesturePreviewOnly"))lastStatus.set(key);
                if(key.equals("gesturePreviewOnly")&&!lastStatus.get().equals("streamEnded"))return;
                post(j,()->setStatus(key,""));
            });
            finish(j,lastStatus.get(),"",()->{aiReady=false;arm.setSelected(false);gate.reset();lastDecision=null;cameraImage.setIcon(null);cameraImage.setText(tr("cameraPreview"));closePreview();gateKey="gateNeutral";hold.setValue(0);refreshDetection();});
        }catch(Exception ex){finish(j,"cameraFailed",ex.getClass().getSimpleName(),()->{aiReady=false;arm.setSelected(false);gate.reset();lastDecision=null;cameraImage.setIcon(null);cameraImage.setText(tr("cameraPreview"));closePreview();gateKey="gateNeutral";hold.setValue(0);refreshDetection();});}});
    }
    private void sendText(){
        var id=registry.resolve(locale(),input.getText());if(id.isEmpty()){setStatus("unknown","");return;}
        var r=registry.dispatch(new Intent(target.get(),id.get(),Modality.TEXT,100,false,locale()));setStatus(r.message(),r.detail());
    }
    private void startVoice(boolean dry){
        if(!voice.supports(locale())){setStatus("speechUnsupported","");return;}
        String pinned=target.get(),lang=locale();boolean speak=replies.isSelected();
        if(!dry&&pinned==null){setStatus("noTarget","");return;}
        Job j=begin("voiceOpening");if(j==null)return;conversation.reset(lang,speak);resetVoiceTelemetry();recognized="";setLabel(heard,tr("nothingHeard"));voiceMeterTimer.start();voiceModeKey="voiceOpening";setLabel(voiceMode,tr(voiceModeKey));voiceInput("voiceInputWaiting","");
        background(()->{try{voice.listen(lang,registry.commands(),speak,j::attach,event->{
            FutureTask<String> task=new FutureTask<>(()->{
                if(job!=j||j.cancelled.get())return "EXIT";
                if(event.kind().equals("ready")){j.speakerReady=speak&&Boolean.parseBoolean(event.detail());conversation.audioEvent(event);voiceModeKey=dry?"voiceTestActive":"voiceLiveActive";setLabel(voiceMode,tr(voiceModeKey));voiceInput("voiceInputWaiting",event.value());setStatus(dry?"voiceTesting":"voiceListening",event.value()+" / "+(Boolean.parseBoolean(event.detail())?tr("voiceOutputOn"):tr("voiceOutputOff")));return null;}
                if(event.kind().equals("speaking")){j.speaking=true;trace(j,"SPEECH_STARTED");conversation.audioEvent(event);return null;}
                if(event.kind().equals("spoken")){
                    conversation.audioEvent(event);
                    if(j.speaking){
                        trace(j,"SPEECH_COMPLETED");
                        var plan=j.plan;j.plan=null;
                        if(plan!=null){
                            Result outcome=plan.commit().get();
                            trace(j,outcome.accepted()?"ACTION_DISPATCHED":"ACTION_DECLINED");
                            if(outcome.accepted())conversation.action("Action executed after reply","音声応答後に操作を実行");
                            else {conversation.action("Pending action cancelled","保留中の操作を取り消し");conversation.correctedOutcome(outcome.reply().isBlank()?texts.get(lang,outcome.message()):outcome.reply());}
                            setStatus(outcome.message(),outcome.detail());
                        }
                    }
                    release(j,"reply finished");return null;
                }
                if(event.kind().equals("ttsError")){j.speakerReady=false;conversation.audioEvent(event);release(j,"speaker failed");return null;}
                if(event.kind().equals("listening")){if(j.plan!=null||j.muted)release(j,"no playback completion");conversation.audioEvent(event);return null;}
                if(conversation.audioEvent(event))return null;
                if(event.kind().equals("level")){voiceLevel(event.confidence());return null;}
                if(event.kind().equals("speech")){voiceInput("voiceSpeechCaptured","");return null;}
                if(event.kind().equals("partial")){voiceInput("voiceSpeechCaptured","");voiceAttempt("voicePartial",event.detail().isBlank()?"—":event.detail()+" ("+event.confidence()+"%)");return null;}
                if(event.kind().equals("rejected")){voiceInput("voiceRejected","");voiceAttempt("voiceRejectedPhrase",event.detail().isBlank()?"—":event.detail()+" ("+event.confidence()+"%)");return null;}
                if(event.kind().equals("audioProblem")){voiceInput("voiceAudioProblem",event.detail());return null;}
                if(event.kind().equals("noMatchSpeech")){voiceInput("voiceSpeechNoMatch",event.detail());return null;}
                if(event.kind().equals("noMatch")){voiceInput("voiceNoMatch",event.detail());return null;}
                if(event.kind().equals("error")){release(j,"recognizer error");conversation.ended();voiceMeterTimer.stop();voiceInput("voiceFailed","");job=null;voiceModeKey="voiceInactive";setLabel(voiceMode,tr(voiceModeKey));setStatus("voiceFailed",event.detail());updateButtons();return "EXIT";}
                if(!event.kind().equals("heard"))return null; // no diagnostic/extension can dispatch a command
                release(j,"next recognition");j.heardAt=System.nanoTime();j.command=event.value();trace(j,"RECOGNIZED");
                conversation.action("","");conversation.recognized(event.detail(),event.confidence());conversation.pending();voiceInput("voiceInputRecognized","");voiceAttempt("voiceFinalPhrase",event.detail()+" ("+event.confidence()+"%)");recognized=event.detail()+" ("+event.confidence()+"%)";setLabel(heard,tr("heard")+": "+recognized);
                if(event.value().equals("OFF")){if(event.confidence()>=65){deactivate();return "EXIT";}setStatus("unclear","");conversation.response(texts.get(lang,"unclear"),false);return texts.get(lang,"unclear");}
                if(!Objects.equals(pinned,target.get())){deactivate();return "EXIT";}
                Result r;
                if(speak&&j.speakerReady){mute(j,true);waitForReply(j);}
                else if(speak)trace(j,"SPEAKER_UNAVAILABLE");
                // Enforce exact final phrase / command pairing for local as well as remote speech.
                if(!registry.resolve(lang,event.detail()).filter(event.value()::equals).isPresent())r=new Result(false,"unknown","");
                else if(dry)r=new Result(false,event.confidence()<registry.voiceThreshold()?"unclear":"dryRun","");
                else {
                    Intent intent=new Intent(pinned,event.value(),Modality.VOICE,event.confidence(),false,lang);
                    if(speak){
                        VoicePlan plan=registry.prepareVoice(intent);r=plan.result();
                        if(plan.deferred()){
                            if(j.speakerReady){j.plan=plan;trace(j,"ACTION_PENDING");conversation.action("Waiting for speech before action","音声応答完了を待機中");}
                            else {plan.cancel().run();trace(j,"CANCELLED: speaker unavailable");r=new Result(false,"declined","Speaker unavailable; start not executed.",lang.equals("ja")?"音声出力不可のため開始しません。":"Speaker unavailable. Start cancelled.");conversation.action("Start cancelled; speaker unavailable","音声出力不可・開始中止");}
                        }else if(r.accepted()){trace(j,"ACTION_DISPATCHED");conversation.action("Action executed","操作を実行");}
                    }else {r=registry.dispatch(intent);if(r.accepted()){trace(j,"ACTION_DISPATCHED (text reply only)");conversation.action("Action executed","操作を実行");}}
                }
                String score=tr("voiceThreshold")+": "+event.confidence()+"% / "+registry.voiceThreshold()+"%";
                String reply=r.reply().isBlank()?texts.get(lang,r.message()):r.reply();
                conversation.response(reply,r.accepted());setStatus(j.plan!=null?"voicePending":r.message(),score+(r.detail().isBlank()?"":" — "+r.detail()));
                return reply;
            });
            SwingUtilities.invokeLater(task);try{return task.get();}catch(Exception e){return "EXIT";}
        });finish(j,"ready","",()->{conversation.ended();voiceMeterTimer.stop();voiceModeKey="voiceInactive";setLabel(voiceMode,tr(voiceModeKey));});}catch(Exception e){finish(j,"voiceFailed",e.getClass().getSimpleName(),()->{conversation.ended();voiceModeKey="voiceInactive";setLabel(voiceMode,tr(voiceModeKey));});}});
    }
}
