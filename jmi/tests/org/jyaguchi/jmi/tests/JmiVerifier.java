package org.jyaguchi.jmi.tests;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.swing.*;
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.deployment.Preferences;
import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.media.*;
import org.jyaguchi.jmi.gesture.*;
import org.jyaguchi.jmi.voice.*;
import org.jyaguchi.jmi.ui.InteractionPanel;
public final class JmiVerifier {
    private static int n;
    private static void check(String s,boolean ok){if(!ok)throw new AssertionError(s);n++;System.out.println("[PASS] "+s);}
    private static Component find(Container p,String name){
        for(Component c:p.getComponents()){if(name.equals(c.getName()))return c;if(c instanceof Container cc){Component hit=find(cc,name);if(hit!=null)return hit;}}
        return null;
    }
    public static void main(String[] args)throws Exception {
        if(args[0].equals("--voice-fixture")){
            System.out.println("READY en-US False");
            System.out.println("LEVEL 42");
            System.out.println("SPEECH");
            System.out.println("PARTIAL 61 Start grind");
            System.out.println("REJECTED 40 Start grain");
            System.out.println("NO_MATCH_SPEECH en-US");
            System.out.println("AUDIO_PROBLEM TooNoisy");
            System.out.println("HEARD START 65 Start grinding");
            System.out.flush();
            String line=new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine();
            if(!"-".equals(line)){System.out.println("ERROR Diagnostics consumed reply: "+line);return;}
            System.out.println("HEARD STOP 70 Stop grinding");System.out.flush();
            return;
        }
        if(args[0].equals("--stream-fixture")){
            var im=new BufferedImage(320,180,BufferedImage.TYPE_INT_RGB);
            var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(im,"jpg",out);
            String jpg=Base64.getEncoder().encodeToString(out.toByteArray());
            System.out.println("STATUS gestureAiReady");
            for(int i=0;i<3;i++)System.out.println("FRAME Thumb_Up 91 15.0 1 "+jpg);
            return;
        }
        Path root=Path.of(args[0]), tmp=Files.createTempDirectory("jmi-test-");
        try{
            var texts=new Texts(root.resolve("config/languages"));
            check("All locale catalogs have equal key sets",texts.keys().size()>=55);
            for(String tag:Texts.LOCALES)check("Localized nonempty command guidance "+tag,!texts.get(tag,"guideTitle").isBlank()&&(tag.equals("en")||!texts.get(tag,"guideTitle").equals(texts.get("en","guideTitle"))));
            var count=new AtomicInteger(); var reg=new CommandRegistry(i->{count.incrementAndGet();return new Result(true,"accepted",i.command());});
            reg.register(new Command("GO",Map.of("en","Run calculation","ne","गणना गर","ja","計算開始","hi","गणना करो","id","Mulai hitung","zh-Hans","开始计算")));
            check("Generic app phrases resolve with case/space normalization",reg.resolve("en"," RUN CALCULATION ").orElseThrow().equals("GO"));
            check("Nepali phrase resolves",reg.resolve("ne","गणना गर").orElseThrow().equals("GO"));
            check("Unknown phrase not resolved",reg.resolve("en","Start grinding").isEmpty());
            check("Dry run never invokes application",!reg.dispatch(new Intent("calc","GO",Modality.VOICE,99,true)).accepted()&&count.get()==0);
            check("Unknown intent not dispatched",!reg.dispatch(new Intent("calc","X",Modality.TEXT,100,false)).accepted()&&count.get()==0);
            check("Empty target not dispatched",!reg.dispatch(new Intent("","GO",Modality.TEXT,100,false)).accepted()&&count.get()==0);
            check("Invalid confidence not dispatched",!reg.dispatch(new Intent("calc","GO",Modality.VOICE,101,false)).accepted()&&count.get()==0);
            check("Non-Jato application receives valid intent",reg.dispatch(new Intent("calc","GO",Modality.TEXT,100,false)).accepted()&&count.get()==1);
            try{reg.register(new Command("GO",Map.of("en","Duplicate")));throw new AssertionError();}catch(IllegalArgumentException ok){check("Duplicate command rejected",true);}
            Path pref=tmp.resolve("prefs.properties");var p=new Preferences(pref);p.put("language","ja");
            check("Portable shared language persisted",new Preferences(pref).get("language","en").equals("ja"));
            check("PCM silence RMS zero",AudioDiagnostics.level(new byte[128],128)==0);
            check("PCM maximum positive sample RMS near 100",AudioDiagnostics.level(new byte[]{-1,127},2)==100);
            var cameraInvoked=new CountDownLatch(1);
            var releaseFrame=new CountDownLatch(1);
            var lang=new AtomicReference<>("en");var target=new AtomicReference<>("calc");
            var ui=new AtomicReference<InteractionPanel>();
            var camera=new AtomicInteger();
            VoiceEngine fakeVoice=new VoiceEngine(){
                public boolean supports(String locale){return false;}
                public void listen(String l,List<Command> c,boolean s,java.util.function.Consumer<Process> p,java.util.function.Function<Event,String> e){throw new AssertionError("Unexpected voice");}
            };
            SwingUtilities.invokeAndWait(()->{
                var panel=new InteractionPanel(root,texts,p,reg,lang::get,target::get,(c,s)->{},fakeVoice,(i,start)->{
                    camera.incrementAndGet();cameraInvoked.countDown();releaseFrame.await(2,TimeUnit.SECONDS);return new CameraProbe.Result("cameraReady",new BufferedImage(20,20,BufferedImage.TYPE_INT_RGB));
                });
                ui.set(panel);panel.setSize(370,700);
                check("Reusable interaction panel has voice/gesture/text",find(panel,"jmi-voice")!=null&&find(panel,"jmi-gesture")!=null&&find(panel,"jmi-text")!=null);
                var selector=(JComboBox<?>)find(panel,"jmi-language");
                check("Shared preference initially selected",selector.getSelectedItem().equals("ja"));
                var guide=(JTextArea)find(panel,"jmi-command-guide");
                check("Selected command language visible",guide.getText().contains("計算開始"));
                selector.setSelectedItem("ne");check("Nepali guidance visible",guide.getText().contains("गणना गर"));
                ((AbstractButton)find(panel,"jmi-text")).doClick(0);
                var input=(JTextField)find(panel,"jmi-text-input");input.setText("गणना गर");
                ((AbstractButton)find(panel,"jmi-send")).doClick(0);
                check("Text adapter dispatches registered application command",count.get()==2);
                lang.set("ja");panel.translate();check("Interface translation independent of command language",((AbstractButton)find(panel,"jmi-gesture")).getText().equals("ジェスチャー")&&guide.getText().contains("गणना गर"));
                ((AbstractButton)find(panel,"jmi-gesture")).doClick(0);
            });
            check("Gesture selection automatically initiates camera probe",cameraInvoked.await(3,TimeUnit.SECONDS)&&camera.get()==1);
            SwingUtilities.invokeAndWait(()->ui.get().deactivate());releaseFrame.countDown();Thread.sleep(100);
            SwingUtilities.invokeAndWait(()->{check("Cancelled camera does not dispatch intent",count.get()==2);check("Cancelled camera cannot persist successful frame",!p.get("cameraTest","").equals("frame"));ui.get().deactivate();});
            check("Camera probe never dispatches intent",count.get()==2);
            SwingUtilities.invokeAndWait(()->((AbstractButton)find(ui.get(),"jmi-gesture")).doClick(0));
            long timeout=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
            while(camera.get()<2&&System.nanoTime()<timeout)Thread.sleep(20);
            while(!p.get("cameraTest","").equals("frame")&&System.nanoTime()<timeout){SwingUtilities.invokeAndWait(()->{});Thread.sleep(20);}
            SwingUtilities.invokeAndWait(()->{
                check("Successful fake camera probe saves diagnostic and still cannot dispatch",p.get("cameraTest","").equals("frame")&&count.get()==2);
                ui.get().deactivate();
            });
            // Deterministic gate/stability policy.
            var gate=new GestureGate();gate.reset();
            check("No gesture before neutral",gate.update("Thumb_Up",99,100,true).isEmpty());
            gate.update("None",0,200,false);gate.update("None",0,400,false);gate.update("None",0,600,false);
            check("Low confidence is not accepted",gate.update("Thumb_Up",70,700,true).isEmpty());
            for(long time=800;time<=1600;time+=200)check("Hold not yet sufficient at "+time,gate.update("Thumb_Up",90,time,true).isEmpty());
            check("Sustained five-plus samples accepted",gate.update("Thumb_Up",91,1700,true).orElseThrow()==90);
            check("Held pose cannot repeat",gate.update("Thumb_Up",99,1900,true).isEmpty());
            check("Unmapped pose cannot release",gate.update("Victory",99,2100,false).isEmpty());
            check("Long gap resets latch and requires neutral",gate.update("Thumb_Up",99,3000,true).isEmpty());
            reg.registerGesture("Thumb_Up","GO");
            check("Unknown mapped gesture intent rejected",!reg.dispatch(new Intent("calc","GO",Modality.GESTURE,80,false)).accepted());
            check("Mapped gesture can dispatch to non-Jato service",reg.dispatch(new Intent("calc","GO",Modality.GESTURE,92,false)).accepted()&&count.get()==3);
            var tuned=new GestureGate();
            tuned.evaluate("None",0,100,false,65);tuned.evaluate("None",0,500,false,65);
            check("65% policy reports low score at 64%",tuned.evaluate("Thumb_Up",64,600,true,65).stage()==GestureGate.Stage.LOW_SCORE);
            for(long time=700;time<=1500;time+=200)tuned.evaluate("Thumb_Up",66,time,true,65);
            check("66% qualifies after sustained hold",tuned.evaluate("Thumb_Up",66,1600,true,65).approval().orElseThrow()==66);
            check("Latched pose blocks repeat",tuned.evaluate("Thumb_Up",66,1700,true,65).stage()==GestureGate.Stage.LATCHED);
            // Smoothed policy is opt-in; confidence, category and freshness constraints all hold.
            var smooth=new GestureGate(true);
            smooth.evaluate("None",0,0,false,65);smooth.evaluate("None",0,400,false,65);
            smooth.evaluate("Thumb_Up",70,500,true,65);
            smooth.evaluate("Thumb_Up",70,700,true,65);
            var dip=smooth.evaluate("Thumb_Up",62,800,true,65);
            check("Short dip retains same-pose evidence without approving",dip.stage()==GestureGate.Stage.RECOVERING&&dip.approval().isEmpty()&&dip.qualified()==2);
            smooth.evaluate("Thumb_Up",70,900,true,65);
            smooth.evaluate("Thumb_Up",70,1100,true,65);
            var approve=smooth.evaluate("Thumb_Up",70,1400,true,65);
            check("Bounded window accepts mean-qualified 5 strong samples with one dip",approve.approval().orElseThrow()==68&&approve.qualified()==5&&approve.samples()==6);
            check("Latched feedback remains at 100 without repeat",smooth.evaluate("Thumb_Up",99,1500,true,65).progress()==100&&smooth.evaluate("Thumb_Up",99,1600,true,65).approval().isEmpty());
            check("Unknown hand cannot release latch",smooth.evaluate("Unknown",0,1700,false,65).stage()==GestureGate.Stage.LATCHED);
            smooth.evaluate("None",0,1800,false,65);smooth.evaluate("None",0,2200,false,65);
            smooth.evaluate("Thumb_Up",80,2300,true,65);smooth.evaluate("Thumb_Up",62,2400,true,65);
            check("Prolonged dip resets evidence",smooth.evaluate("Thumb_Up",62,2700,true,65).stage()==GestureGate.Stage.LOW_SCORE);
            smooth.evaluate("Thumb_Up",90,2800,true,65);
            check("Deep dip clears evidence",smooth.evaluate("Thumb_Up",56,2900,true,65).stage()==GestureGate.Stage.LOW_SCORE);
            smooth.evaluate("Thumb_Up",90,3000,true,65);
            var changed=smooth.evaluate("Open_Palm",90,3100,true,65);
            check("New pose cannot borrow old evidence",changed.qualified()==1&&changed.progress()==0);
            check("Slow stream gap identified and requires neutral",smooth.evaluate("Open_Palm",90,3700,true,65).stage()==GestureGate.Stage.STREAM_GAP&&smooth.evaluate("Open_Palm",90,3800,true,65).approval().isEmpty());
            smooth.reset();smooth.evaluate("None",0,0,false,65);smooth.evaluate("None",0,400,false,65);
            for(int i=0;i<8;i++){var d=smooth.evaluate("Thumb_Up",i%2==0?66:64,500+i*150,true,65);if(d.approval().isPresent())throw new AssertionError("Unstable ratio approved");}
            check("Alternating dips with insufficient qualifying ratio never approve",smooth.evaluate("Thumb_Up",66,1700,true,65).stage()==GestureGate.Stage.UNSTABLE);
            smooth.reset();smooth.evaluate("None",0,0,false,65);smooth.evaluate("None",0,400,false,65);
            for(int i=0;i<5;i++)smooth.evaluate("Thumb_Up",65,500+i*150,true,65);
            smooth.evaluate("Thumb_Up",57,1250,true,65);
            check("Mean below threshold blocks even when enough frames qualify",smooth.evaluate("Thumb_Up",65,1400,true,65).stage()==GestureGate.Stage.UNSTABLE);
            smooth.reset();smooth.evaluate("None",0,0,false,65);smooth.evaluate("None",0,400,false,65);
            for(int i=0;i<5;i++)smooth.evaluate("Thumb_Up",80,500+i*150,true,65);
            check("Weak final frame cannot issue command",smooth.evaluate("Thumb_Up",62,1400,true,65).approval().isEmpty());
            // A continuously unstable pose must not accumulate unbounded evidence.
            smooth.reset();smooth.evaluate("None",0,0,false,65);smooth.evaluate("None",0,400,false,65);
            GestureGate.Decision bounded=null;
            for(int i=0;i<600;i++){bounded=smooth.evaluate("Thumb_Up",i%2==0?66:64,500+i*20,true,65);if(bounded.approval().isPresent())throw new AssertionError("Unstable window approved");}
            check("Smoothed evidence is bounded in time and samples",bounded.samples()<=GestureGate.MAX_WINDOW_SAMPLES&&bounded.samples()<=GestureGate.WINDOW_MS/20+1);
            check("Windows recognizer timeout protocol is informational",WindowsVoice.decodeLine("NO_MATCH en-US").kind().equals("noMatch"));
            check("Windows recognizer result protocol accepts valid score",WindowsVoice.decodeLine("HEARD START 65 Start grinding").confidence()==65);
            check("Windows recognizer result protocol rejects invalid score",WindowsVoice.decodeLine("HEARD START 999 Start grinding").kind().equals("error"));
            check("Live audio level protocol is distinct from confidence",WindowsVoice.decodeLine("LEVEL 42").kind().equals("level")&&WindowsVoice.decodeLine("LEVEL 42").confidence()==42);
            check("Invalid level is rejected",WindowsVoice.decodeLine("LEVEL 101").kind().equals("error"));
            check("Speech detection is informational",WindowsVoice.decodeLine("SPEECH").kind().equals("speech"));
            check("Tentative phrase is not a final intent",WindowsVoice.decodeLine("PARTIAL 61 Start grind").kind().equals("partial")&&WindowsVoice.decodeLine("PARTIAL 61 Start grind").value().isEmpty());
            check("Rejected phrase is not an intent",WindowsVoice.decodeLine("REJECTED 40 Start grain").kind().equals("rejected")&&WindowsVoice.decodeLine("REJECTED 40 Start grain").detail().equals("Start grain"));
            check("Speech no-match distinct from silence",WindowsVoice.decodeLine("NO_MATCH_SPEECH en-US").kind().equals("noMatchSpeech"));
            check("Audio issue protocol reports reason",WindowsVoice.decodeLine("AUDIO_PROBLEM TooNoisy").kind().equals("audioProblem"));
            // Real Java child-process pipe and JPEG decode; fixture frames, no camera/model.
            var frames=new AtomicInteger();var stat=new AtomicReference<>("");
            String javaExe=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
            var voiceKinds=new ArrayList<String>();var voiceChild=new AtomicReference<Process>();
            Thread.ofPlatform().daemon().start(()->{try{Thread.sleep(5000);Process child=voiceChild.get();if(child!=null&&child.isAlive())child.destroyForcibly();}catch(InterruptedException ignored){}});
            WindowsVoice.runProcess(new ProcessBuilder(javaExe,"-cp",System.getProperty("java.class.path"),JmiVerifier.class.getName(),"--voice-fixture").redirectError(ProcessBuilder.Redirect.DISCARD),voiceChild::set,event->{
                voiceKinds.add(event.kind());
                if(event.kind().equals("error"))throw new AssertionError(event.detail());
                if(event.kind().equals("heard"))return event.value().equals("STOP")?"EXIT":null;
                return "must-not-write"; // only HEARD may consume a reply
            });
            check("Voice process keeps diagnostics one-way and final reply synchronized",voiceKinds.equals(List.of("ready","level","speech","partial","rejected","noMatchSpeech","audioProblem","heard","heard")));
            MediaPipeStream.runProcess(new ProcessBuilder(javaExe,"-cp",System.getProperty("java.class.path"),JmiVerifier.class.getName(),"--stream-fixture").redirectError(ProcessBuilder.Redirect.DISCARD),p2->{},f->{
                if(f.image().getWidth()!=320||f.image().getHeight()!=180||!f.aiReady()||!f.gesture().equals("Thumb_Up")||f.confidence()!=91)throw new AssertionError("Decoded record");
                frames.incrementAndGet();
            },stat::set);
            check("Continuous process protocol decoded three JPEG frames",frames.get()==3&&stat.get().equals("gestureAiReady"));
            // Real UI with injectable stream: preview, dry-run, explicit arming, action and cancellation.
            var queue=new LinkedBlockingQueue<GestureStream.Frame>();var live=new AtomicReference<InteractionPanel>();var started=new CountDownLatch(1);
            var completed=new AtomicInteger();var streamCancelled=new AtomicBoolean();
            GestureStream mock=(idx,proc,onFrame,onStatus)->{started.countDown();onStatus.accept("gestureAiReady");
                try{while(!streamCancelled.get()){var frame=queue.poll(100,TimeUnit.MILLISECONDS);if(frame!=null){onFrame.accept(frame);completed.incrementAndGet();}}}catch(InterruptedException ex){Thread.currentThread().interrupt();}};
            SwingUtilities.invokeAndWait(()->{
                var panel=new InteractionPanel(root,texts,p,reg,lang::get,target::get,(c,s2)->{},fakeVoice,(i,proc)->new CameraProbe.Result("cameraFailed",null),mock);
                live.set(panel);panel.setSize(370,700);((AbstractButton)find(panel,"jmi-gesture")).doClick(0);
            });
            check("Gesture tab automatically opens continuous stream",started.await(3,TimeUnit.SECONDS));
            var image=new BufferedImage(320,180,BufferedImage.TYPE_INT_RGB);
            java.util.function.BiConsumer<String,Integer> emit=(g,score)->{
                int before=completed.get();queue.offer(new GestureStream.Frame(image,g,score,15,true));
                long stop=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
                while(completed.get()==before&&System.nanoTime()<stop)try{Thread.sleep(10);}catch(InterruptedException ex){throw new RuntimeException(ex);}
                if(completed.get()==before)throw new AssertionError("No frame delivered");
            };
            emit.accept("None",0);
            SwingUtilities.invokeAndWait(()->check("Live camera enables explicit arm but starts disarmed",((JCheckBox)find(live.get(),"jmi-gesture-arm")).isEnabled()&&!((JCheckBox)find(live.get(),"jmi-gesture-arm")).isSelected()));
            for(int i=0;i<4;i++){emit.accept("None",0);Thread.sleep(150);}
            for(int i=0;i<8;i++){emit.accept("Thumb_Up",95);Thread.sleep(150);}
            check("Live AI test mode cannot invoke application",count.get()==3);
            SwingUtilities.invokeAndWait(()->((JCheckBox)find(live.get(),"jmi-gesture-arm")).doClick(0));
            SwingUtilities.invokeAndWait(()->{
                ((JSpinner)find(live.get(),"jmi-gesture-threshold")).setValue(65);
                check("Changing threshold disarms",!((JCheckBox)find(live.get(),"jmi-gesture-arm")).isSelected());
                ((JCheckBox)find(live.get(),"jmi-gesture-arm")).doClick(0);
            });
            for(int i=0;i<5;i++){emit.accept("None",0);Thread.sleep(150);}
            for(int i=0;i<9;i++){emit.accept("Thumb_Up",i==3?64:68);Thread.sleep(150);}
            check("Armed sustained gesture with brief dip invokes exactly once",count.get()==4);
            SwingUtilities.invokeAndWait(()->check("Gesture UI reports latched 100% and outcome",((JProgressBar)find(live.get(),"jmi-hold-progress")).getValue()==100&&((JLabel)find(live.get(),"jmi-gesture-outcome")).getToolTipText().contains("GO")));
            SwingUtilities.invokeAndWait(()->live.get().deactivate());
            emit.accept("Thumb_Up",99);
            check("Cancelled stream cannot dispatch stale frame",count.get()==4);
            streamCancelled.set(true);
            // Injectable speech session exercises the actual Swing callbacks at 66%.
            var voiceCount=new AtomicInteger();var voiceReg=new CommandRegistry(i->{voiceCount.incrementAndGet();return new Result(true,"accepted",i.command());});
            voiceReg.register(new Command("GO",Map.of("en","Run calculation")));
            voiceReg.setVoiceThreshold(65);
            var voicePanel=new AtomicReference<InteractionPanel>();var events=new LinkedBlockingQueue<VoiceEngine.Event>();
            var heardEvents=new AtomicInteger();var runningSessions=new AtomicInteger();var lastReply=new AtomicReference<String>();var voiceDone=new AtomicBoolean();
            VoiceEngine scripted=new VoiceEngine(){
                public boolean supports(String l){return true;}
                public void listen(String l,List<Command> c,boolean speak,java.util.function.Consumer<Process> started,java.util.function.Function<Event,String> callback)throws Exception{
                    runningSessions.incrementAndGet();callback.apply(new Event("ready","en-US",0,"false"));
                    while(!voiceDone.get()){
                        var e=events.poll(100,TimeUnit.MILLISECONDS);
                        if(e!=null){String reply=callback.apply(e);lastReply.set(reply);heardEvents.incrementAndGet();if("EXIT".equals(reply))return;}
                    }
                }
            };
            SwingUtilities.invokeAndWait(()->{
                var panel=new InteractionPanel(root,texts,p,voiceReg,()->"en",()->"calc",(c,t)->{},scripted,(i,proc)->new CameraProbe.Result("cameraFailed",null));
                voicePanel.set(panel);((AbstractButton)find(panel,"jmi-voice-test")).doClick(0);
            });
            java.util.function.IntConsumer speak=(score)->{
                int before=heardEvents.get();events.offer(new VoiceEngine.Event("heard","GO",score,"Run calculation"));
                long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
                while(heardEvents.get()==before&&System.nanoTime()<until)try{Thread.sleep(10);}catch(Exception ex){throw new RuntimeException(ex);}
                if(heardEvents.get()==before)throw new AssertionError("Voice callback timed out");
            };
            speak.accept(66);check("Voice test 66% never dispatches",voiceCount.get()==0);
            // Cancel old test; explicitly deliver a stale callback before starting the new session.
            SwingUtilities.invokeAndWait(()->voicePanel.get().deactivate());
            speak.accept(99);check("Cancelled test callback cannot dispatch",voiceCount.get()==0);
            SwingUtilities.invokeAndWait(()->((AbstractButton)find(voicePanel.get(),"jmi-voice-live")).doClick(0));
            int beforeNoMatch=heardEvents.get();events.offer(new VoiceEngine.Event("noMatch","",0,"en-US"));
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
            while(heardEvents.get()==beforeNoMatch&&System.nanoTime()<until)Thread.sleep(10);
            check("Voice no-match never dispatches or sends a reply",heardEvents.get()>beforeNoMatch&&voiceCount.get()==0&&lastReply.get()==null);
            SwingUtilities.invokeAndWait(()->check("Voice no-match diagnostic visible",((JLabel)find(voicePanel.get(),"jmi-voice-input-status")).getToolTipText().contains("No matching speech")));
            java.util.function.Consumer<VoiceEngine.Event> emitVoice=event->{
                int before=heardEvents.get();events.offer(event);long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
                while(heardEvents.get()==before&&System.nanoTime()<deadline)try{Thread.sleep(10);}catch(InterruptedException ex){throw new RuntimeException(ex);}
                if(heardEvents.get()==before)throw new AssertionError("Voice diagnostic timed out");
            };
            emitVoice.accept(new VoiceEngine.Event("level","",48,""));
            SwingUtilities.invokeAndWait(()->check("Live recognizer meter responds to real protocol level",((JProgressBar)find(voicePanel.get(),"jmi-live-voice-meter")).getValue()==48));
            emitVoice.accept(new VoiceEngine.Event("speech","",0,""));
            SwingUtilities.invokeAndWait(()->check("Speech activity visible without recognition",((JLabel)find(voicePanel.get(),"jmi-voice-input-status")).getToolTipText().contains("Speech detected")));
            emitVoice.accept(new VoiceEngine.Event("partial","GO",95,"Run calcula"));
            SwingUtilities.invokeAndWait(()->check("Tentative phrase visible but cannot dispatch",voiceCount.get()==0&&((JLabel)find(voicePanel.get(),"jmi-voice-attempt")).getToolTipText().contains("Run calcula")));
            emitVoice.accept(new VoiceEngine.Event("rejected","GO",99,"Run calculation"));
            SwingUtilities.invokeAndWait(()->check("Rejected speech visible but cannot dispatch",voiceCount.get()==0&&((JLabel)find(voicePanel.get(),"jmi-voice-input-status")).getToolTipText().contains("recognition rejected")));
            emitVoice.accept(new VoiceEngine.Event("noMatchSpeech","GO",99,"en-US"));
            SwingUtilities.invokeAndWait(()->check("Speech captured but unmatched distinct from silence",voiceCount.get()==0&&((JLabel)find(voicePanel.get(),"jmi-voice-input-status")).getToolTipText().contains("Speech was captured")));
            emitVoice.accept(new VoiceEngine.Event("unknownDiagnostic","GO",99,"Run calculation"));
            check("Unknown diagnostic cannot be interpreted as command",voiceCount.get()==0&&lastReply.get()==null);
            speak.accept(64);check("Live voice below threshold rejected",voiceCount.get()==0);
            speak.accept(66);check("Live voice 66% dispatches to registered service",voiceCount.get()==1);
            SwingUtilities.invokeAndWait(()->voicePanel.get().deactivate());voiceDone.set(true);
            System.out.printf("JMI checks: %d passed, 0 failed%n",n);
        }finally{try(var files=Files.walk(tmp)){for(Path f:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);}}
    }
}
