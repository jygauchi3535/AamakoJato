package org.jyaguchi.jato.ui;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import javax.swing.*;
import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.twin.*;
import org.jyaguchi.jato.api.*;
import org.jyaguchi.jmi.gesture.*;
import org.jyaguchi.jmi.ui.*;
import org.jyaguchi.jmi.voice.*;
import org.jyaguchi.jmi.i18n.*;
import org.jyaguchi.jmi.deployment.*;
import org.jyaguchi.jmi.media.*;

public class MultimodalInteractionVerifier {
  static final BufferedImage image=new BufferedImage(320,180,BufferedImage.TYPE_INT_RGB);
  static final AtomicReference<Consumer<GestureStream.Frame>> callback=new AtomicReference<>();
  static final CountDownLatch started=new CountDownLatch(1),finished=new CountDownLatch(1);
  static InteractionPanel panel;
  static JatoBinding binding;
  static final AtomicInteger refreshes=new AtomicInteger();
  static int checks;
  static final LinkedBlockingQueue<VoiceEngine.Event> speech=new LinkedBlockingQueue<>();
  static final AtomicInteger speechHandled=new AtomicInteger();
  static final AtomicReference<String> speechReply=new AtomicReference<>();
  static final AtomicBoolean speechFinished=new AtomicBoolean(),muted=new AtomicBoolean();
  static final java.util.List<String> trace=new CopyOnWriteArrayList<>(),gestureTrace=new CopyOnWriteArrayList<>();
  static final CountDownLatch speechReady=new CountDownLatch(1);
  static Component find(Component c,String name) {
    if(name.equals(c.getName()))return c;
    if(c instanceof Container p)for(Component child:p.getComponents()){
      Component match=find(child,name);if(match!=null)return match;
    }
    return null;
  }
  static void emit(String category,int score) throws Exception {
    callback.get().accept(new GestureStream.Frame(image,category,score,12,true));
  }
  static void frames(String category,int score,int count,int interval) throws Exception {
    for(int i=0;i<count;i++){emit(category,score);Thread.sleep(interval);}
  }
  static void voiceEvent(VoiceEngine.Event event)throws Exception{
    int before=speechHandled.get();speech.offer(event);
    long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
    while(speechHandled.get()==before&&System.nanoTime()<until)Thread.sleep(10);
    if(speechHandled.get()==before)throw new AssertionError("Voice event not handled");
  }
  static void check(String name,JatoSimulator.State expected) throws Exception {
    SwingUtilities.invokeAndWait(()->{
      var s=binding.snapshot().state();
      if(s!=expected)throw new AssertionError(name+": expected "+expected+", got "+s);
      checks++;System.out.println("[PASS] "+name+"; state="+s+", refresh count="+refreshes.get()+", gate="+(find(panel,"jmi-gate-status") instanceof JLabel gate?gate.getToolTipText():((JLabel)find(panel,"jmi-voice-input-status")).getToolTipText()));
    });
  }
  public static void main(String[] args)throws Exception {
    Path root=Path.of("jmi").toAbsolutePath(),tmp=Files.createTempDirectory("jato-interaction-");
    SwingUtilities.invokeAndWait(()->{
      try{
        LocalUI.load(Path.of("config"));
        var desc=JatoRegistry.load(Path.of("config/fleet-demo.properties")).exact("JATO-JP-000001").orElseThrow();
        binding=new JatoBinding(desc,SimulationConfig.load(Path.of("config/twin-simulation.properties")),System.out::println);
        var router=new LocalCommandRouter(java.util.List.of(binding),System.out::println);
        var registry=VoicePanel.createCommands(desc::id,id->binding,router,id->refreshes.incrementAndGet());
        var mockVoice=new VoiceEngine(){
          public boolean supports(String locale){return true;}
          public void listen(String l,java.util.List<org.jyaguchi.jmi.core.CommandRegistry.Command> c,boolean s,Consumer<Process> p,Function<Event,String> e)throws Exception{
            e.apply(new Event("ready","en-US",0,"true"));speechReady.countDown();
            while(!speechFinished.get()){
              Event event=speech.poll(100,TimeUnit.MILLISECONDS);
              if(event!=null){String reply=e.apply(event);if(event.kind().equals("heard"))speechReply.set(reply);speechHandled.incrementAndGet();if("EXIT".equals(reply))return;}
            }
          }
        };
        GestureStream mock=(index,process,frames,status)->{
          callback.set(frames);status.accept("gestureAiReady");started.countDown();finished.await();
        };
        panel=new InteractionPanel(root,new Texts(root.resolve("config/languages")),new Preferences(tmp.resolve("prefs.properties")),registry,()->"en",desc::id,(c,s)->{},mockVoice,(i,proc)->new CameraProbe.Result("cameraFailed",null),mock);
        panel.setVoiceLifecycle(muted::set,trace::add);panel.setGestureTrace(gestureTrace::add);
        ((AbstractButton)find(panel,"jmi-gesture")).doClick(0);
      }catch(Exception ex){throw new RuntimeException(ex);}
    });
    try{
      if(!started.await(3,TimeUnit.SECONDS))throw new AssertionError("Fixture unavailable");
      emit("None",0);frames("None",0,4,150);frames("Thumb_Up",66,8,150);
      check("Unarmed pose above threshold cannot start",JatoSimulator.State.IDLE);
      SwingUtilities.invokeAndWait(()->((JCheckBox)find(panel,"jmi-gesture-arm")).doClick(0));
      frames("Thumb_Up",80,8,150);
      check("Armed pose without neutral cannot start",JatoSimulator.State.IDLE);
      frames("None",0,5,150);
      for(int i=0;i<5;i++){emit("Thumb_Up",66);Thread.sleep(150);emit("Thumb_Up",64);Thread.sleep(150);}
      check("Repeated alternating confidence without stable evidence cannot start",JatoSimulator.State.IDLE);
      // A 550ms gap resets the gate, even at high confidence.
      frames("Thumb_Up",90,4,550);
      check("Slow stream gaps reset gate",JatoSimulator.State.IDLE);
      frames("None",0,5,150);
      for(int i=0;i<9;i++){emit("Thumb_Up",i==3?64:68);Thread.sleep(150);}
      check("Stable mixed-confidence thumb-up schedules but does not yet move",JatoSimulator.State.IDLE);
      SwingUtilities.invokeAndWait(()->{
        JLabel notice=(JLabel)find(panel,"jmi-gesture-confirmation"), countdown=(JLabel)find(panel,"jmi-gesture-countdown");
        if(!binding.hasPendingStart()||!countdown.isVisible()||!notice.getToolTipText().contains("lower your hand"))throw new AssertionError("Missing gesture countdown acknowledgement");
        checks++;System.out.println("[PASS] Visible countdown and lower-hand instruction after stable gesture");
      });
      // The pose can be released, but camera must remain live.
      frames("None",0,20,150);
      check("Lowering the hand permits delayed start without manual Start button",JatoSimulator.State.STARTING);
      String dispatch=gestureTrace.stream().filter(x->x.contains("ACTION_DISPATCHED")).findFirst().orElseThrow();
      long delay=Long.parseLong(dispatch.substring(dispatch.indexOf("+")+1,dispatch.indexOf(" ms")));
      if(delay<2500||delay>3000)throw new AssertionError("Unexpected observed fixture delay "+delay);
      checks++;System.out.println("[PASS] Gesture dispatch follows recognition after 2.5 s (fixture "+delay+" ms)");
      frames("Thumb_Up",80,6,150);
      check("Held pose cannot dispatch a second command",JatoSimulator.State.STARTING);
      if(refreshes.get()!=2)throw new AssertionError("Repeated start");
      frames("None",0,5,150);frames("Open_Palm",65,9,150);
      check("Exact 65% sustained open palm stops actual simulator",JatoSimulator.State.STOPPING);
      if(refreshes.get()!=3)throw new AssertionError("Incorrect number of commands");
      SwingUtilities.invokeAndWait(()->{binding.advance(.2);if(!binding.reload(.5))throw new AssertionError("Fixture reload");});
      frames("None",0,5,150);frames("Thumb_Up",80,9,150);
      check("Second gesture start reserves stationary twin",JatoSimulator.State.IDLE);
      emit("Open_Palm",80);
      if(binding.hasPendingStart())throw new AssertionError("Cancel pose did not clear reservation");
      check("Open palm cancels countdown without full second hold",JatoSimulator.State.IDLE);
      frames("None",0,5,150);frames("Thumb_Up",80,9,150);
      SwingUtilities.invokeAndWait(()->((JButton)find(panel,"jmi-gesture-cancel")).doClick(0));
      frames("None",0,4,150);
      check("Visible Cancel button withdraws scheduled start",JatoSimulator.State.IDLE);
      if(binding.hasPendingStart())throw new AssertionError("Cancel button left pending");
      frames("None",0,3,150);frames("Thumb_Up",80,9,150);
      if(!binding.hasPendingStart())throw new AssertionError("Missing reservation");
      Thread.sleep(650);
      check("Camera frame loss cancels scheduled motion",JatoSimulator.State.IDLE);
      if(binding.hasPendingStart())throw new AssertionError("Camera watchdog left reservation");
      frames("None",0,5,150);frames("Thumb_Up",80,9,150);
      SwingUtilities.invokeAndWait(()->{if(!binding.stop())throw new AssertionError("Manual stop could not withdraw schedule");});
      frames("None",0,4,150);
      check("Manual STOP cancels scheduled gesture start",JatoSimulator.State.IDLE);
      if(binding.hasPendingStart())throw new AssertionError("Manual stop left pending");
      frames("None",0,4,150);frames("Thumb_Up",80,9,150);
      SwingUtilities.invokeAndWait(()->((JCheckBox)find(panel,"jmi-gesture-arm")).doClick(0));
      check("Disarming withdraws countdown",JatoSimulator.State.IDLE);
      if(binding.hasPendingStart())throw new AssertionError("Disarm left pending");
      SwingUtilities.invokeAndWait(()->((JCheckBox)find(panel,"jmi-gesture-arm")).doClick(0));
      SwingUtilities.invokeAndWait(()->{if(!binding.reload(0))throw new AssertionError("Fixture reload");});
      frames("None",0,5,150);frames("Thumb_Up",70,9,150);
      check("Empty batch remains idle despite valid gesture",JatoSimulator.State.IDLE);
      SwingUtilities.invokeAndWait(()->{
        String feedback=((JLabel)find(panel,"jmi-gesture-outcome")).getToolTipText();
        if(!feedback.contains("reload grain first"))throw new AssertionError("Missing router decline: "+feedback);
        checks++;System.out.println("[PASS] Visible router rejection identifies empty grain");
      });
      SwingUtilities.invokeAndWait(()->{if(!binding.reload(.5))throw new AssertionError("Fixture reload");});
      frames("None",0,5,150);frames("Thumb_Up",80,9,150);
      if(!binding.hasPendingStart())throw new AssertionError("Expected start reservation before mode switch");
      SwingUtilities.invokeAndWait(()->{
        ((AbstractButton)find(panel,"jmi-voice")).doClick(0);
        if(binding.hasPendingStart()||binding.snapshot().requestedRun())throw new AssertionError("Mode switch failed to cancel scheduled gesture");
        checks++;System.out.println("[PASS] Switching to voice cancels scheduled gesture start");
        ((AbstractButton)find(panel,"jmi-voice-live")).doClick(0);
      });
      if(!speechReady.await(3,TimeUnit.SECONDS))throw new AssertionError("Voice fixture unavailable");
      voiceEvent(new VoiceEngine.Event("noMatch","",0,"en-US"));
      check("Voice no-match diagnostic cannot start actual simulator",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("level","",54,""));
      SwingUtilities.invokeAndWait(()->{
        if(((JProgressBar)find(panel,"jmi-live-voice-meter")).getValue()!=54)throw new AssertionError("Missing live meter");
        checks++;System.out.println("[PASS] Live simulated recognizer audio level visible");
      });
      voiceEvent(new VoiceEngine.Event("speech","",0,""));
      check("Speech activity without final phrase cannot start actual simulator",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("partial","START",99,"Start grind"));
      check("Tentative command hypothesis cannot start actual simulator",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("rejected","START",99,"Start grinding"));
      check("Rejected phrase cannot start actual simulator",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("noMatchSpeech","START",99,"en-US"));
      check("Captured but unmatched speech cannot start actual simulator",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("heard","START",90,"Stop grinding"));
      check("Mismatched final phrase cannot start simulation",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("heard","START",65,"Start grinding"));
      check("Voice START at 65% remains stationary while acknowledgement pending",JatoSimulator.State.IDLE);
      if(!muted.get()||!binding.hasPendingVoiceStart())throw new AssertionError("Missing mute/reservation");
      checks++;System.out.println("[PASS] Grinder audio muted and motion reserved before TTS");
      voiceEvent(new VoiceEngine.Event("speaking","",0,""));
      check("Speech start cannot start actual simulator",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("spoken","",0,""));
      check("Actual simulator starts only after playback completion",JatoSimulator.State.STARTING);
      if(muted.get()||binding.hasPendingVoiceStart())throw new AssertionError("Speech gate or reservation not released");
      int played=-1,action=-1;for(int i=0;i<trace.size();i++){if(trace.get(i).contains("SPEECH_COMPLETED"))played=i;if(trace.get(i).contains("ACTION_DISPATCHED"))action=i;}
      if(played<0||action<=played)throw new AssertionError("Wrong timing trace: "+trace);
      checks++;System.out.println("[PASS] Monotonic trace orders playback completion before motion; audio restored");
      SwingUtilities.invokeAndWait(()->{
        var heard=(JTextArea)find(panel,"jmi-conversation-heard");var reply=(JTextArea)find(panel,"jmi-conversation-reply");
        if(!heard.getText().contains("Start grinding")||!heard.getText().contains("65%")||!reply.getText().contains("start the simulated stone grinder")||!reply.getText().equals(speechReply.get()))throw new AssertionError("Missing natural reply");
        checks++;System.out.println("[PASS] Local final phrase and actual spoken START reply visible");
      });
      voiceEvent(new VoiceEngine.Event("noMatch","",0,"en-US"));
      SwingUtilities.invokeAndWait(()->{
        if(!((JTextArea)find(panel,"jmi-conversation-reply")).getText().contains("start the simulated stone grinder"))throw new AssertionError("Conversation lost");
        if(!((JLabel)find(panel,"jmi-feedback")).getToolTipText().contains("STARTING"))throw new AssertionError("No-match overwrote last outcome");
        checks++;System.out.println("[PASS] Voice no-match preserves last accepted command outcome");
      });
      voiceEvent(new VoiceEngine.Event("heard","STOP",65,"Stop grinding"));
      check("Voice STOP at 65% stops actual simulator",JatoSimulator.State.STOPPING);
      if(!speechReply.get().contains("received the stop command"))throw new AssertionError("Missing stop voice reply");
      checks++;System.out.println("[PASS] Local STOP returns action-specific natural response");
      if(!muted.get())throw new AssertionError("STOP reply not muted");
      voiceEvent(new VoiceEngine.Event("speaking","",0,""));
      check("STOP does not wait for TTS",JatoSimulator.State.STOPPING);
      voiceEvent(new VoiceEngine.Event("spoken","",0,""));
      if(muted.get())throw new AssertionError("Mute not restored");
      checks++;System.out.println("[PASS] STOP playback restores grinder audio");
      SwingUtilities.invokeAndWait(()->{binding.advance(.2);if(!binding.reload(0))throw new AssertionError("Could not empty fixture");});
      voiceEvent(new VoiceEngine.Event("heard","START",90,"Start grinding"));
      check("Empty batch refuses voice start",JatoSimulator.State.IDLE);
      if(!speechReply.get().contains("reload the grain"))throw new AssertionError("Missing decline reason");
      checks++;System.out.println("[PASS] Empty batch gives truthful spoken rejection, not start confirmation");
      voiceEvent(new VoiceEngine.Event("speaking","",0,""));voiceEvent(new VoiceEngine.Event("spoken","",0,""));
      SwingUtilities.invokeAndWait(()->binding.reload(.5));
      voiceEvent(new VoiceEngine.Event("heard","START",95,"Start grinding"));
      voiceEvent(new VoiceEngine.Event("speaking","",0,""));
      SwingUtilities.invokeAndWait(()->{if(!binding.stop())throw new AssertionError("Manual stop could not cancel pending start");});
      voiceEvent(new VoiceEngine.Event("spoken","",0,""));
      check("Manual STOP invalidates pending start even if TTS completes",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("heard","START",95,"Start grinding"));
      voiceEvent(new VoiceEngine.Event("listening","",0,""));
      check("Missing playback completion cancels pending start",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("heard","START",95,"Start grinding"));
      voiceEvent(new VoiceEngine.Event("speaking","",0,""));
      voiceEvent(new VoiceEngine.Event("ttsError","",0,""));
      check("TTS failure cancels pending start",JatoSimulator.State.IDLE);
      if(muted.get()||binding.hasPendingVoiceStart())throw new AssertionError("TTS failure left reservation or mute");
      checks++;System.out.println("[PASS] Failure releases reservation and audio gate");
      voiceEvent(new VoiceEngine.Event("heard","START",95,"Start grinding"));
      check("Requested spoken reply unavailable: no start",JatoSimulator.State.IDLE);
      voiceEvent(new VoiceEngine.Event("ready","en-US",0,"true"));
      voiceEvent(new VoiceEngine.Event("heard","START",95,"Start grinding"));
      voiceEvent(new VoiceEngine.Event("speaking","",0,""));
      SwingUtilities.invokeAndWait(()->panel.deactivate());
      voiceEvent(new VoiceEngine.Event("spoken","",0,""));
      check("Cancelled capture ignores stale completion",JatoSimulator.State.IDLE);
      SwingUtilities.invokeAndWait(()->{
        var router=new LocalCommandRouter(java.util.List.of(binding),x->{});
        var reg=VoicePanel.createCommands(()->binding.descriptor().id(),id->binding,router,x->{});
        var modality=org.jyaguchi.jmi.core.CommandRegistry.Modality.VOICE;
        var target=binding.descriptor().id();
        var start=reg.prepareVoice(new org.jyaguchi.jmi.core.CommandRegistry.Intent(target,"START",modality,95,false,"ja"));
        if(!start.deferred()||!start.result().reply().contains("開始")||binding.snapshot().requestedRun())throw new AssertionError("Japanese plan");
        start.cancel().run();
        checks++;System.out.println("[PASS] Japanese START preview is non-actuating and cancellable");
        binding.start();binding.stop();binding.advance(.2);
        var resume=reg.prepareVoice(new org.jyaguchi.jmi.core.CommandRegistry.Intent(target,"RESUME",modality,95,false,"ja"));
        if(!resume.deferred()||binding.snapshot().state()!=JatoSimulator.State.STOPPED||!resume.commit().get().accepted()||!binding.snapshot().requestedRun())throw new AssertionError("Resume plan");
        checks++;System.out.println("[PASS] Japanese RESUME waits in STOPPED until commit");
        binding.stop();binding.advance(.2);binding.reload(.001);binding.start();for(int i=0;i<300;i++)binding.advance(.05);
        var restart=reg.prepareVoice(new org.jyaguchi.jmi.core.CommandRegistry.Intent(target,"RESTART",modality,95,false,"ja"));
        if(!restart.deferred()||binding.snapshot().state()!=JatoSimulator.State.COMPLETED||!restart.commit().get().accepted()||!binding.snapshot().requestedRun())throw new AssertionError("New batch plan");
        checks++;System.out.println("[PASS] Japanese new batch stays COMPLETED until commit");
        binding.stop();binding.advance(.2);binding.reload(.5);binding.start();binding.stop();binding.advance(.2);
        var g=reg.prepareGesture(new org.jyaguchi.jmi.core.CommandRegistry.Intent(target,"RESUME",org.jyaguchi.jmi.core.CommandRegistry.Modality.GESTURE,95,false,"ja"));
        if(!g.deferred()||g.delayMs()!=2500||!g.valid().getAsBoolean()||binding.snapshot().state()!=JatoSimulator.State.STOPPED)throw new AssertionError("Gesture RESUME plan");
        g.cancel().run();if(g.valid().getAsBoolean()||binding.snapshot().requestedRun())throw new AssertionError("Cancelled resume");
        checks++;System.out.println("[PASS] Gesture RESUME uses same delay and cancellation as START");
      });
      System.out.printf("Multimodal interaction checks: %d passed, 0 failed%n",checks);
    }finally{
      SwingUtilities.invokeAndWait(()->panel.deactivate());
      finished.countDown();speechFinished.set(true);
      try(var files=Files.walk(tmp)){for(Path file:files.sorted(java.util.Comparator.reverseOrder()).toList())Files.deleteIfExists(file);}
    }
  }
}
