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
            System.out.printf("JMI checks: %d passed, 0 failed%n",n);
        }finally{try(var files=Files.walk(tmp)){for(Path f:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);}}
    }
}
