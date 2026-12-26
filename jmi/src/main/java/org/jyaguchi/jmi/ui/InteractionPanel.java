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

/** Embeddable Swing component. All UI and dispatch operations are on the EDT. */
public final class InteractionPanel extends JPanel {
    private final Texts texts;
    private final Preferences prefs;
    private final CommandRegistry registry;
    private final Supplier<String> uiLocale,target;
    private final BiConsumer<JComponent,String> font;
    private final VoiceEngine voice;
    private final CameraProbe camera;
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
    private boolean initializing=true;
    private static final class Job {
        final AtomicBoolean cancelled=new AtomicBoolean();
        volatile Process process;
        void attach(Process p){process=p;if(cancelled.get())p.destroyForcibly();}
        void cancel(){cancelled.set(true);Process p=process;if(p!=null)p.destroyForcibly();}
    }
    public InteractionPanel(Path root,Texts texts,Preferences prefs,CommandRegistry registry,Supplier<String> uiLocale,Supplier<String> target,BiConsumer<JComponent,String> font) {
        this(root,texts,prefs,registry,uiLocale,target,font,new WindowsVoice(root.resolve("tools/powershell/WindowsVoice.ps1")),new CameraDiagnostics(root.resolve("tools/python/camera_test.py")));
    }
    public InteractionPanel(Path root,Texts texts,Preferences prefs,CommandRegistry registry,Supplier<String> uiLocale,Supplier<String> target,BiConsumer<JComponent,String> font,VoiceEngine voice,CameraProbe camera) {
        super(new BorderLayout(0,8));this.texts=texts;this.prefs=prefs;this.registry=registry;this.uiLocale=uiLocale;this.target=target;this.font=font;
        this.voice=Objects.requireNonNull(voice);this.camera=Objects.requireNonNull(camera);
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
        language.addActionListener(e->{if(!initializing){deactivate();save("language",locale());translate();}});
        JPanel voiceCard=column();
        voiceCard.add(label("audioTitle"));
        mic=button("mic",()->startMic());mic.setName("jmi-microphone");voiceCard.add(mic);
        meter.setAlignmentX(LEFT_ALIGNMENT);meter.setMaximumSize(new Dimension(Integer.MAX_VALUE,22));meter.setStringPainted(true);meter.setName("jmi-level");voiceCard.add(meter);
        speaker=button("speaker",()->startSpeaker(false));sample=button("sample",()->startSpeaker(true));
        confirm=button("heardTone",()->{setStatus("speakerConfirmed","");save("speakerTest","confirmed");});
        confirm.setEnabled(false);voiceCard.add(speaker);voiceCard.add(sample);voiceCard.add(confirm);
        voiceCard.add(Box.createVerticalStrut(8));voiceCard.add(label("speechTitle"));
        replies=new JCheckBox();buttonKeys.put(replies,"replies");replies.setSelected(true);replies.setAlignmentX(LEFT_ALIGNMENT);voiceCard.add(replies);
        recognize=button("recognize",()->startVoice(true));listen=button("listen",()->startVoice(false));voiceCard.add(recognize);voiceCard.add(listen);
        JPanel gestureCard=column();gestureCard.add(label("cameraTitle"));gestureCard.add(label("cameraIndex"));gestureCard.add(cameraIndex);
        cam=button("camera",()->startCamera());cam.setName("jmi-camera-test");gestureCard.add(cam);
        cameraIndex.setAlignmentX(LEFT_ALIGNMENT);cameraIndex.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));cameraImage.setAlignmentX(LEFT_ALIGNMENT);cameraImage.setHorizontalAlignment(SwingConstants.CENTER);cameraImage.setPreferredSize(new Dimension(306,170));cameraImage.setMinimumSize(new Dimension(300,170));cameraImage.setMaximumSize(new Dimension(Integer.MAX_VALUE,170));cameraImage.setOpaque(true);cameraImage.setBackground(new Color(34,49,63));cameraImage.setForeground(Color.WHITE);gestureCard.add(cameraImage);
        gestureCard.add(label("gestureUnavailable"));gestureCard.add(label("cameraPrivacy"));
        try{cameraIndex.setValue(Math.max(0,Math.min(9,Integer.parseInt(prefs.get("cameraIndex","0")))));}catch(NumberFormatException ignored){}
        cameraIndex.addChangeListener(e->{if(!initializing){deactivate();save("cameraIndex",cameraIndex.getValue().toString());}});
        JPanel textCard=column();textCard.add(label("textHelp"));input.setAlignmentX(LEFT_ALIGNMENT);input.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));input.setName("jmi-text-input");textCard.add(input);
        JButton send=button("send",this::sendText);send.setName("jmi-send");textCard.add(send);input.addActionListener(e->sendText());
        modeCards.put("voice",voiceCard);modeCards.put("gesture",gestureCard);modeCards.put("text",textCard);
        cards.setAlignmentX(LEFT_ALIGNMENT);cards.setOpaque(false);cards.add(voiceCard,BorderLayout.CENTER);
        body.add(Box.createVerticalStrut(7));guideLabel=label("guideTitle");body.add(guideLabel);
        guide.setName("jmi-command-guide");guide.setEditable(false);guide.setLineWrap(true);guide.setWrapStyleWord(true);guide.setBorder(new EmptyBorder(6,6,6,6));guide.setBackground(Color.WHITE);
        guideScroll=new JScrollPane(guide);guideScroll.setAlignmentX(LEFT_ALIGNMENT);guideScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE,150));body.add(guideScroll);
        body.add(Box.createVerticalStrut(5));body.add(notice);
        feedback.setOpaque(true);feedback.setBackground(Color.WHITE);feedback.setBorder(new EmptyBorder(6,6,6,6));body.add(feedback);body.add(heard);
        stop=button("stop",this::deactivate);body.add(stop);body.add(Box.createVerticalStrut(5));body.add(cards);
        body.add(Box.createVerticalGlue());
        var scroll=new JScrollPane(body);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(16);scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);add(scroll,BorderLayout.CENTER);
        initializing=false;translate();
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
    private static String html(String s){return "<html>"+s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>")+"</html>";}
    private void setLabel(JLabel l,String s){
        font.accept(l,s);l.setAlignmentX(LEFT_ALIGNMENT);
        // A fixed wrap bound keeps long translations and diagnostics inside the narrow sidebar.
        l.setText("<html><div style='width: 225px'>"+html(s).substring(6,html(s).length()-7)+"</div></html>");l.setToolTipText(s);
        l.setMaximumSize(new Dimension(Integer.MAX_VALUE,l.getPreferredSize().height+4));
    }
    private void setStatus(String key,String detail){statusKey=key;details=detail;setLabel(feedback,tr(key)+(detail.isBlank()?"":"\n"+detail));}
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
        languageLabel.setVisible(!mode.equals("gesture"));language.setVisible(!mode.equals("gesture"));guideLabel.setVisible(!mode.equals("gesture"));guideScroll.setVisible(!mode.equals("gesture"));heard.setVisible(mode.equals("voice"));
        setStatus(statusKey,details);cards.setMaximumSize(new Dimension(Integer.MAX_VALUE,cards.getPreferredSize().height));updateButtons();revalidate();
    }
    private void updateButtons(){
        boolean busy=job!=null;
        mic.setEnabled(!busy);speaker.setEnabled(!busy);sample.setEnabled(!busy&&voice.supports(locale()));cam.setEnabled(!busy);cameraIndex.setEnabled(!busy);
        recognize.setEnabled(!busy&&voice.supports(locale()));listen.setEnabled(!busy&&voice.supports(locale())&&target.get()!=null);
        stop.setEnabled(busy);replies.setEnabled(!busy);language.setEnabled(!busy);
    }
    public void selectMode(String next){if(!Set.of("voice","gesture","text").contains(next))throw new IllegalArgumentException();deactivate();mode=next;cards.removeAll();cards.add(modeCards.get(next),BorderLayout.CENTER);cards.revalidate();cards.repaint();translate();if(next.equals("gesture"))startCamera();}
    public void targetChanged(){deactivate();translate();}
    public void deactivate(){
        if(job!=null){job.cancel();job=null;}
        meter.setValue(0);cameraImage.setIcon(null);recognized="";confirm.setEnabled(false);
        setStatus("ready","");translate();
    }
    private Job begin(String status){if(job!=null)return null;job=new Job();confirm.setEnabled(false);setStatus(status,"");updateButtons();return job;}
    private void post(Job j,Runnable r){SwingUtilities.invokeLater(()->{if(job==j&&!j.cancelled.get())r.run();});}
    private void finish(Job j,String key,String detail,Runnable extra){post(j,()->{job=null;extra.run();setStatus(key,detail);updateButtons();revalidate();repaint();});}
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
        cameraImage.setIcon(null);font.accept(cameraImage,tr("cameraPreview"));cameraImage.setText(tr("cameraPreview"));
        Job j=begin("cameraRunning");if(j==null)return;int index=(Integer)cameraIndex.getValue();
        background(()->{try{var result=camera.test(index,j::attach);finish(j,result.code(),"",()->{
            if(result.image()!=null){cameraImage.setText("");cameraImage.setIcon(new ImageIcon(result.image().getScaledInstance(300,169,Image.SCALE_SMOOTH)));save("cameraTest","frame");}
        });}catch(Exception e){finish(j,"cameraFailed",e.getClass().getSimpleName(),()->{});}});
    }
    private void sendText(){
        var id=registry.resolve(locale(),input.getText());if(id.isEmpty()){setStatus("unknown","");return;}
        var r=registry.dispatch(new Intent(target.get(),id.get(),Modality.TEXT,100,false,locale()));setStatus(r.message(),r.detail());
    }
    private void startVoice(boolean dry){
        if(!voice.supports(locale())){setStatus("speechUnsupported","");return;}
        String pinned=target.get(),lang=locale();boolean speak=replies.isSelected();
        if(!dry&&pinned==null){setStatus("noTarget","");return;}
        Job j=begin("voiceOpening");if(j==null)return;
        background(()->{try{voice.listen(lang,registry.commands(),speak,j::attach,event->{
            FutureTask<String> task=new FutureTask<>(()->{
                if(job!=j||j.cancelled.get())return "EXIT";
                if(event.kind().equals("ready")){setStatus(dry?"voiceTesting":"voiceListening",event.value()+" / "+(Boolean.parseBoolean(event.detail())?tr("voiceOutputOn"):tr("voiceOutputOff")));return null;}
                if(event.kind().equals("error")){job=null;setStatus("voiceFailed",event.detail());updateButtons();return "EXIT";}
                recognized=event.detail()+" ("+event.confidence()+"%)";setLabel(heard,tr("heard")+": "+recognized);
                if(event.value().equals("OFF")){if(event.confidence()>=65){deactivate();return "EXIT";}setStatus("unclear","");return "-";}
                if(!Objects.equals(pinned,target.get())){deactivate();return "EXIT";}
                Result r=dry?new Result(false,"dryRun",""):registry.dispatch(new Intent(pinned,event.value(),Modality.VOICE,event.confidence(),false,lang));
                setStatus(r.message(),r.detail());return r.reply().isBlank()?texts.get(lang,r.message()):r.reply();
            });
            SwingUtilities.invokeLater(task);try{return task.get();}catch(Exception e){return "EXIT";}
        });finish(j,"ready","",()->{});}catch(Exception e){finish(j,"voiceFailed",e.getClass().getSimpleName(),()->{});}});
    }
}
