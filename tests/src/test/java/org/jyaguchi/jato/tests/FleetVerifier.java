package org.jyaguchi.jato.tests;
import org.jyaguchi.jato.acoustics.*;
import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.twin.*;
import org.jyaguchi.jato.ui.*;
import org.jyaguchi.jato.api.LocalCommandRouter;
import org.jyaguchi.jato.core.design.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

public final class FleetVerifier{
    private static int count;
    private static void check(String label,boolean ok){if(!ok)throw new AssertionError("[FAIL] "+label);count++;System.out.println("[PASS] "+label);}
    private static double rms(byte[] bytes){double energy=0;for(int i=0;i<bytes.length;i+=2){short v=(short)((bytes[i]&255)|bytes[i+1]<<8);energy+=(double)v*v;}return Math.sqrt(energy/(bytes.length/2));}
    private static byte[] render(GrindingSynth.Signal s){return new GrindingSynth(42).generate(s,22050);}
    public static void main(String[] args)throws Exception{
        var c=SimulationConfig.load(Path.of(args[0]));var r=JatoRegistry.load(Path.of(args[1]));
        var jp=r.exact("jato-jp-000001").orElseThrow();var np=r.exact("JATO-NP-000001").orElseThrow();var offline=r.exact("JATO-NP-000002").orElseThrow();
        check("Four demo identities",r.devices().size()==4);
        check("Exact case-insensitive device ID search",jp.country().equals("Japan"));
        check("Exact persistent UUID lookup",r.exact(jp.uuid().toString()).orElseThrow()==jp);
        check("Exact twin alias lookup",r.exact(jp.twinId()).orElseThrow()==jp);
        check("Exact twin UUID lookup",r.exact(jp.twinUuid().toString()).orElseThrow()==jp);
        check("Location and ID filtering",r.search("Nepal").size()==2&&r.search("NP-000002").size()==1);
        check("Missing query returns no matches",r.search("No such device").isEmpty());
        boolean collision=false;try{new JatoRegistry(java.util.List.of(jp,jp));}catch(IllegalArgumentException e){collision=true;}
        check("Duplicate identity rejected",collision);
        var a=new JatoBinding(jp,c,x->{});var b=new JatoBinding(np,c,x->{});var off=new JatoBinding(offline,c,x->{});
        check("All sessions initially unassigned and stationary",a.mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION&&a.isStationary()&&b.isStationary());
        check("Unassigned device can start virtual-only",a.start());
        for(int i=0;i<100;i++){a.advance(.05);b.advance(.05);}
        check("Independent Jatos do not share RPM or grain",a.snapshot().rpm()>0&&b.snapshot().rpm()==0&&b.snapshot().remainingKg()==c.initialGrainKg());
        check("Cannot bind moving virtual Jato",!a.bind());
        check("Cannot bind unavailable stand-in",!off.bind());
        check("Available stand-in can bind without start",b.bind()&&b.mode()==JatoBinding.Mode.BOUND_EMULATED&&b.snapshot().rpm()==0);
        check("Bound start operates stand-in model",b.start());
        for(int i=0;i<100;i++)b.advance(.05);
        check("Bound twin follows stand-in synthetic state",b.snapshot().rpm()>0&&b.snapshot().remainingKg()<c.initialGrainKg());
        check("Cannot unbind moving stand-in",!b.unbind());
        b.stop();for(int i=0;i<100;i++)b.advance(.05);
        check("Stand-in stops before unbind",b.snapshot().rpm()==0&&b.isStationary());
        check("Unbind restores own stationary virtual backend",b.unbind()&&b.mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION&&b.snapshot().rpm()==0&&b.snapshot().remainingKg()==c.initialGrainKg());
        var idle=render(GrindingSynth.Signal.silence());var loaded=render(new GrindingSynth.Signal(60,2.4,2.4,GrainProfile.COFFEE,.5));
        var fast=render(new GrindingSynth.Signal(90,2.4,2.4,GrainProfile.COFFEE,.5));var empty=render(new GrindingSynth.Signal(60,0,2.4,GrainProfile.COFFEE,.5));var rice=render(new GrindingSynth.Signal(60,2.4,2.4,GrainProfile.RICE,.5));
        check("Stationary initial synthesis is silent",rms(idle)==0);
        check("Rotating loaded synthetic audio is nonzero",rms(loaded)>100);
        check("Simulated speed changes PCM",!Arrays.equals(loaded,fast));
        check("Grain depletion changes PCM",!Arrays.equals(loaded,empty));
        check("Selected synthetic grain profile changes PCM",!Arrays.equals(loaded,rice));
        check("Zero volume initial synthesis is silent",rms(render(new GrindingSynth.Signal(60,2.4,2.4,GrainProfile.COFFEE,0)))==0);
        check("PCM is signed 16-bit mono",loaded.length==44100);
        check("Same seed and inputs yield deterministic PCM",Arrays.equals(loaded,render(new GrindingSynth.Signal(60,2.4,2.4,GrainProfile.COFFEE,.5))));
        for(var profile:GrainProfile.values()){
            byte[] pcm=render(new GrindingSynth.Signal(60,2.4,2.4,profile,.5));
            check("Nonzero synthesis for "+profile,rms(pcm)>100);
        }
        check("Fineness changes synthetic sound",!Arrays.equals(loaded,render(new GrindingSynth.Signal(60,2.4,2.4,GrainProfile.COFFEE,.5,GrindingFineness.EXTRA_FINE))));
        var c1=new JatoBinding(jp,c,x->{});var c2=new JatoBinding(np,c,x->{});
        var router=new LocalCommandRouter(java.util.List.of(c1,c2),x->{});
        check("Typed command requires an exact target",!router.executeTyped("Nepal START").accepted()&&!router.executeTyped("START").accepted());
        check("Unknown action rejected",!router.executeTyped(jp.id()+" LAUNCH").accepted());
        check("Exact UUID command operates only addressed model",router.executeTyped(jp.uuid()+" START").accepted()&&c1.snapshot().requestedRun()&&!c2.snapshot().requestedRun());
        check("Explicit STOP accepted",router.executeTyped(jp.id()+" STOP").accepted());
        for(int i=0;i<100;i++)c1.advance(.05);
        c1.reload(.03);c1.start();for(int i=0;i<300;i++)c1.advance(.05);
        check("Typed START cannot implicitly reload completed batch",!router.executeTyped(jp.id()+" START").accepted()&&c1.snapshot().remainingKg()==0);
        check("RESTART explicitly reloads completed model",router.executeTyped(jp.id()+" RESTART").accepted()&&c1.snapshot().remainingKg()==.03);
        check("Mobile input cannot use arbitrary endpoint or network commands",!router.executeTyped("https://example.com START").accepted());
        var catalog=new RecordingCatalog(java.util.List.of(jp.uuid(),np.uuid()));
        Path file=Files.createTempFile("jato-test-reference-",".mp4"),bad=Files.createTempFile("jato-test-reference-",".txt");
        try{
            catalog.attach(jp.uuid(),file);
            check("Recording references isolated by UUID",catalog.recording(jp.uuid()).orElseThrow().equals(file.toAbsolutePath())&&catalog.recording(np.uuid()).isEmpty());
            boolean invalid=false;try{catalog.attach(np.uuid(),bad);}catch(IllegalArgumentException e){invalid=true;}
            check("Non-video extension rejected",invalid);
            catalog.remove(jp.uuid());check("Removing link preserves original file",catalog.recording(jp.uuid()).isEmpty()&&Files.exists(file));
        }finally{Files.deleteIfExists(file);Files.deleteIfExists(bad);}
        check("Default culture follows device registry country",DesignProfile.defaults().theme().resolve(jp.country())==DesignProfile.Theme.JAPAN&&DesignProfile.defaults().theme().resolve(np.country())==DesignProfile.Theme.NEPAL);
        check("Unassigned geography uses technical scene",DesignProfile.defaults().theme().resolve("Virtual")==DesignProfile.Theme.TECHNICAL);
        check("Explicit culture override independent of registry",DesignProfile.Theme.NEPAL.resolve("Japan")==DesignProfile.Theme.NEPAL);
        CultureScenes scenes=new CultureScenes(Path.of(args[0]).resolveSibling("culture-scenes.png"));
        check("Bundled offline concept scenery readable",scenes.hasPhoto());
        boolean badGeometry=false;try{new DesignProfile(DesignProfile.Theme.AUTO,DesignProfile.StoneColor.GRANITE,Double.NaN,8,DesignProfile.Layout.GRINDER_LEFT,"");}catch(IllegalArgumentException e){badGeometry=true;}
        check("Invalid geometry rejected",badGeometry);
        Path local=Files.createTempDirectory("aj-design-test-");
        Path designFile=local.resolve("design-profiles.local.properties");
        var persisted=new DesignRepository(designFile);
        var proposed=new DesignProfile(DesignProfile.Theme.NEPAL,DesignProfile.StoneColor.SANDSTONE,40,10,DesignProfile.Layout.GRINDER_RIGHT,"Family story");
        var reference=new DesignProfile.Measurement(DesignProfile.StoneColor.DARK_STONE,36,9);
        check("Manual reference and proposal remain distinct",proposed.withGeometry(reference).diameterCm()==36&&proposed.diameterCm()==40);
        check("Per-device design revision saved",persisted.save(jp.uuid(),proposed,reference).revision()==1);
        var loadedDesign=new DesignRepository(designFile);
        check("Reload restores proposal and separate manual reference",loadedDesign.get(jp.uuid()).proposed().equals(proposed)&&loadedDesign.get(jp.uuid()).measured().equals(reference));
        check("Saved design isolated by device UUID",loadedDesign.get(np.uuid()).equals(DesignRepository.Entry.defaults()));
        check("Next save increments only selected revision",loadedDesign.save(jp.uuid(),proposed,null).revision()==2&&loadedDesign.get(np.uuid()).revision()==0);
        Files.deleteIfExists(designFile);Files.delete(local);
        var uiDesigns=new DesignRepository();
        SwingUtilities.invokeAndWait(()->{
            FleetConsole f=new FleetConsole(r,c,false,uiDesigns,scenes);
            try{
                f.setSize(1330,850);layout(f);
                check("Initial twin workspace open",f.openTwinCount()==1);
                check("Video and Commands tabs available",hasTab(f,"Video")&&hasTab(f,"Commands"));
                check("Sound visibly enabled by default; headless audio device not opened",hasChecked(f,"Enable sound"));
                check("Exact ID search opens desired workspace",f.submitSearch("JATO-NP-000001")&&f.activeDevice().equals(np.id()));
                check("Exact UUID opens same workspace without duplicate",f.submitSearch(np.uuid().toString())&&f.openTwinCount()==2);
                check("Twin ID finds existing workspace",f.submitSearch(jp.twinId())&&f.activeDevice().equals(jp.id())&&f.openTwinCount()==2);
                f.session(jp.id()).start();for(int i=0;i<100;i++)f.advanceFrame();
                check("Fleet UI advances independent virtual twins",f.session(jp.id()).snapshot().rpm()>0&&f.session(np.id()).snapshot().rpm()==0);
                if(args.length==3)write(f,Path.of(args[2]+"-twin.png"));
                check("Ambiguous country search keeps results instead of opening arbitrary twin",!f.submitSearch("Nepal"));
                if(args.length==3)write(f,Path.of(args[2]+"-devices.png"));
                check("No fictitious ID resolves",!f.submitSearch("missing-id"));
                check("Selected exact ID can reopen twin",f.submitSearch(np.id()));
                TwinDashboard dash=f.activeDashboard();
                JButton bind=findButton(dash,"Bind demo endpoint"),start=findButton(dash,"Start simulation"),stop=findButton(dash,"Stop simulation"),unbind=findButton(dash,"Unbind");
                check("Stationary selected twin permits demo binding",bind.isEnabled());
                bind.doClick(0);
                check("Actual UI binding changes mode without rotation",f.session(np.id()).mode()==JatoBinding.Mode.BOUND_EMULATED&&f.session(np.id()).snapshot().rpm()==0);
                start.doClick(0);for(int i=0;i<100;i++)f.advanceFrame();
                check("Actual UI start moves only selected stand-in backend",f.session(np.id()).snapshot().rpm()>0&&f.session(np.id()).mode()==JatoBinding.Mode.BOUND_EMULATED&&!unbind.isEnabled());
                stop.doClick(0);for(int i=0;i<100;i++)f.advanceFrame();
                check("Actual UI stop reports stand-in stopped",f.session(np.id()).snapshot().rpm()==0&&unbind.isEnabled());
                unbind.doClick(0);
                check("Actual UI unbind returns idle local simulation",f.session(np.id()).mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION&&f.session(np.id()).snapshot().rpm()==0);
                JTabbedPane main=findTabs(f,"Commands");
                int digital=main.indexOfTab("Digital Twins"),commands=main.indexOfTab("Commands");
                var before=f.activeDashboard();var binding=f.session(np.id());var beforeSnapshot=binding.snapshot();
                main.setSelectedIndex(commands);layout(f);
                check("Commands mounts the identical selected twin dashboard",f.activeDashboard()==before&&SwingUtilities.isDescendingFrom(before,main.getComponentAt(commands)));
                check("Switching tabs does not reset or advance simulation",binding.snapshot().equals(beforeSnapshot));
                JTextField field=findCommandInput(main.getComponentAt(commands));
                check("Command input prefills selected device ID",field!=null&&field.getText().equals(np.id()+" STATUS"));
                JButton submit=findButton((Container)main.getComponentAt(commands),"Send command");
                field.setText(np.id()+" START");submit.doClick(0);
                check("Commands button immediately updates same dashboard controls",binding.snapshot().requestedRun()&&!start.isEnabled()&&stop.isEnabled()&&main.getSelectedIndex()==commands);
                var beforeTick=binding.snapshot();for(int i=0;i<20;i++)f.advanceFrame();
                var afterTick=binding.snapshot();
                check("One timer/frame advances model once with Commands visible",Math.abs(afterTick.elapsedSeconds()-beforeTick.elapsedSeconds()-1.0)<1e-8);
                main.setSelectedIndex(digital);layout(f);
                check("Digital Twins restores identical view and telemetry without reload",f.activeDashboard()==before&&SwingUtilities.isDescendingFrom(before,main.getComponentAt(digital))&&binding.snapshot().equals(afterTick));
                main.setSelectedIndex(commands);layout(f);
                if(args.length==3)write(f,Path.of(args[2]+"-commands.png"));
                field.setText(np.id()+" STOP");field.postActionEvent();
                check("Enter submits STOP and immediately disables duplicate stop",!binding.snapshot().requestedRun()&&!stop.isEnabled());
                for(int i=0;i<100;i++)f.advanceFrame();
                check("Stopped twin retains resume action and remaining grain",start.getText().equals("Resume simulation")&&start.isEnabled()&&binding.snapshot().remainingKg()>0);
                var npStopped=binding.snapshot();field.setText(offline.uuid()+" START");submit.doClick(0);
                check("Command opens exact previously unopened UUID target in same tab",f.activeDevice().equals(offline.id())&&main.getSelectedIndex()==commands&&f.session(offline.id()).snapshot().requestedRun()&&binding.snapshot().equals(npStopped));
                var offView=f.activeDashboard();var offState=f.session(offline.id()).snapshot();
                field.setText("Nepal STOP");submit.doClick(0);
                check("Invalid ambiguous command neither switches view nor changes target state",f.activeDashboard()==offView&&f.session(offline.id()).snapshot().equals(offState));
                main.setSelectedIndex(digital);main.setSelectedIndex(commands);
                check("Multiple tab switches preserve target and dashboard instance",f.activeDashboard()==offView&&f.activeDevice().equals(offline.id())&&f.session(offline.id()).snapshot().equals(offState));
                var offStop=findButton(offView,"Stop simulation");offStop.doClick(0);
                check("Graphical stop from Commands acts on same model",!f.session(offline.id()).snapshot().requestedRun());
                for(int i=0;i<100;i++)f.advanceFrame();
                field.setText(offline.id()+" RESTART");submit.doClick(0);
                check("Invalid RESTART leaves stopped partial batch unchanged",f.session(offline.id()).snapshot().state()==JatoSimulator.State.STOPPED);
                f.session(offline.id()).reload(.03);f.session(offline.id()).start();for(int i=0;i<300;i++)f.advanceFrame();
                check("Completed batch displayed while Commands tab open",findButton(offView,"Restart batch").isEnabled());
                field.setText(offline.id()+" RESTART");submit.doClick(0);
                check("Explicit typed restart updates active dashboard and new batch immediately",f.session(offline.id()).snapshot().requestedRun()&&f.session(offline.id()).snapshot().remainingKg()==.03&&findButton(offView,"Start simulation")!=null);
                main.setSelectedIndex(digital);
                check("Restarted batch stays synchronized after switching back",f.activeDashboard()==offView&&f.session(offline.id()).snapshot().requestedRun());
                var offBatch=f.session(offline.id()).snapshot();
                findButton((Container)main.getComponentAt(digital),"Close selected twin").doClick(0);
                check("Closing view does not stop or reset a running device",f.session(offline.id()).snapshot().equals(offBatch));
                main.setSelectedIndex(commands);
                field.setText(offline.id()+" STATUS");submit.doClick(0);
                check("STATUS reopens a closed view without reloading its running batch",f.activeDevice().equals(offline.id())&&f.session(offline.id()).snapshot().equals(offBatch)&&f.activeDashboard()!=offView);
                int design=main.indexOfTab("Design");check("Design tab present",design>=0);
                var sharedView=f.activeDashboard();var liveBefore=f.session(offline.id()).snapshot();
                main.setSelectedIndex(design);layout(f);
                Container editor=(Container)main.getComponentAt(design);
                var dev=(JComboBox<?>)findNamed(editor,"designDevice");
                check("Design uses currently selected Jato identity",dev.getSelectedItem().equals(offline.id()));
                var th=(JComboBox<?>)findNamed(editor,"designTheme");var co=(JComboBox<?>)findNamed(editor,"designColor");
                var dia=(JSpinner)findNamed(editor,"designDiameter");var thick=(JSpinner)findNamed(editor,"designThickness");
                var layoutChoice=(JComboBox<?>)findNamed(editor,"designLayout");
                th.setSelectedItem(DesignProfile.Theme.JAPAN);co.setSelectedItem(DesignProfile.StoneColor.SANDSTONE);
                dia.setValue(42.0);thick.setValue(12.0);layoutChoice.setSelectedItem(DesignProfile.Layout.GRINDER_RIGHT);
                check("Draft changes do not overwrite saved profile or advance model",uiDesigns.get(offline.uuid()).revision()==0&&f.session(offline.id()).snapshot().equals(liveBefore));
                findButton(editor,"Save & apply").doClick(0);
                check("Apply saves selected UUID design and not other device",uiDesigns.get(offline.uuid()).proposed().diameterCm()==42&&uiDesigns.get(offline.uuid()).proposed().layout()==DesignProfile.Layout.GRINDER_RIGHT&&uiDesigns.get(offline.uuid()).revision()==1&&uiDesigns.get(np.uuid()).revision()==0);
                check("Applying visual design never changes operational state",f.session(offline.id()).snapshot().equals(liveBefore)&&f.activeDashboard()==sharedView);
                var ref=(JCheckBox)findNamed(editor,"designReference");ref.doClick(0);
                ((JSpinner)findNamed(editor,"referenceDiameter")).setValue(36.0);((JSpinner)findNamed(editor,"referenceThickness")).setValue(9.0);
                ((JComboBox<?>)findNamed(editor,"referenceColor")).setSelectedItem(DesignProfile.StoneColor.DARK_STONE);
                findButton(editor,"Match reference").doClick(0);
                check("Match reference changes draft without altering saved proposal",((Number)dia.getValue()).doubleValue()==36&&uiDesigns.get(offline.uuid()).proposed().diameterCm()==42);
                findButton(editor,"Save & apply").doClick(0);
                check("Manual match saved with explicit separate reference",uiDesigns.get(offline.uuid()).measured().diameterCm()==36&&uiDesigns.get(offline.uuid()).proposed().diameterCm()==36&&f.session(offline.id()).snapshot().equals(liveBefore));
                if(args.length==3)write(f,Path.of(args[2]+"-design.png"));
                main.setSelectedIndex(commands);
                check("Commands still mounts shared twin with same running batch",f.activeDashboard()==sharedView&&f.session(offline.id()).snapshot().equals(liveBefore));
                if(args.length==3)write(f,Path.of(args[2]+"-culture.png"));
                main.setSelectedIndex(digital);main.setSelectedIndex(design);
                check("Returning to Design preserves saved profile",((Number)dia.getValue()).doubleValue()==36&&co.getSelectedItem()==DesignProfile.StoneColor.DARK_STONE);
                dev.setSelectedItem(jp.id());check("Design target selection synchronizes workspace without leaving tab",f.activeDevice().equals(jp.id())&&main.getSelectedIndex()==design&&uiDesigns.get(jp.uuid()).revision()==0);
                dev.setSelectedItem(offline.id());check("Device design reopened without load reset",((Number)dia.getValue()).doubleValue()==36&&f.session(offline.id()).snapshot().equals(liveBefore));


            }finally{f.close();}
        });
        System.out.println("Checks: "+count+"; Passed: "+count+"; Failed: 0");
        System.out.println("Scope: deterministic local registry, emulated bindings, synthetic PCM and headless Swing interaction. OS sound output, Windows interactive execution, actual physical devices and mMTC scale are not verified.");
    }
    private static Component findNamed(Component c,String name){if(name.equals(c.getName()))return c;if(c instanceof Container n)for(Component x:n.getComponents()){var v=findNamed(x,name);if(v!=null)return v;}return null;}
    private static JTabbedPane findTabs(Container c,String tab){for(Component x:c.getComponents()){if(x instanceof JTabbedPane t&&t.indexOfTab(tab)>=0)return t;if(x instanceof Container n){var t=findTabs(n,tab);if(t!=null)return t;}}return null;}
    private static JTextField findCommandInput(Component c){if(c instanceof JTextField f&&"commandInput".equals(f.getName()))return f;if(c instanceof Container n)for(Component x:n.getComponents()){var f=findCommandInput(x);if(f!=null)return f;}return null;}
    private static boolean hasTab(Container c,String name){for(Component x:c.getComponents()){if(x instanceof JTabbedPane t&&t.indexOfTab(name)>=0)return true;if(x instanceof Container n&&hasTab(n,name))return true;}return false;}
    private static boolean hasChecked(Container c,String name){for(Component x:c.getComponents()){if(x instanceof JCheckBox b&&b.getText().equals(name)&&b.isSelected())return true;if(x instanceof Container n&&hasChecked(n,name))return true;}return false;}
    private static JButton findButton(Container c,String text){for(Component child:c.getComponents()){if(child instanceof JButton b&&text.equals(b.getText()))return b;if(child instanceof Container nest){JButton b=findButton(nest,text);if(b!=null)return b;}}return null;}
    private static void write(FleetConsole f,Path file){try{layout(f);var image=new BufferedImage(f.getWidth(),f.getHeight(),BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();f.printAll(g);g.dispose();Files.createDirectories(file.toAbsolutePath().getParent());ImageIO.write(image,"png",file.toFile());}catch(Exception e){throw new RuntimeException(e);}}
    private static void layout(Container c){c.doLayout();for(Component child:c.getComponents())if(child instanceof Container container)layout(container);}
}
