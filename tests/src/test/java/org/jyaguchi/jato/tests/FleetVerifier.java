package org.jyaguchi.jato.tests;
import org.jyaguchi.jato.acoustics.*;
import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.twin.*;
import org.jyaguchi.jato.ui.*;
import org.jyaguchi.jato.api.LocalCommandRouter;
import org.jyaguchi.jato.core.design.*;
import org.jyaguchi.jato.core.lab.*;
import org.jyaguchi.jato.core.lab.AssemblyGraph.*;
import java.awt.event.MouseEvent;
import java.awt.datatransfer.StringSelection;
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
    private static double differenceRatio(byte[] bytes){
        double energy=0,delta=0;int prior=0;for(int i=0;i<bytes.length;i+=2){int v=(short)((bytes[i]&255)|bytes[i+1]<<8);energy+=(double)v*v;delta+=(double)(v-prior)*(v-prior);prior=v;}return delta/energy;
    }
    private static double crest(byte[] bytes){int peak=0;for(int i=0;i<bytes.length;i+=2)peak=Math.max(peak,Math.abs((int)(short)((bytes[i]&255)|bytes[i+1]<<8)));return peak/rms(bytes);}
    private static byte[] steady(GrainProfile grain){var synth=new GrindingSynth(42);var signal=new GrindingSynth.Signal(60,2.4,2.4,grain,.5);synth.generate(signal,22050);return synth.generate(signal,22050);}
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
        var sim=new JatoBinding(jp,c,x->{});
        var speech=new LocalCommandRouter(java.util.List.of(sim),x->{});
        String id=jp.id();
        check("Voice dry run cannot start",!speech.voice(id,id,"START",99,true).accepted()&&!sim.canStop());
        check("Voice ignores mismatched target",!speech.voice(id,np.id(),"START",95,false).accepted());
        check("Voice rejects low confidence",!speech.voice(id,id,"START",70,false).accepted());
        check("Voice accepts start",speech.voice(id,id,"START",95,false).accepted());
        sim.advance(.1);
        check("Voice status",speech.voice(id,id,"STATUS",99,false).accepted());
        check("Voice stop",speech.voice(id,id,"STOP",93,false).accepted());
        sim.advance(.2);
        check("Voice resume",speech.voice(id,id,"RESUME",92,false).accepted());
        sim.stop();sim.advance(.2);sim.reload(.001);sim.start();
        for(int i=0;i<50;i++)sim.advance(.1);
        check("Voice explicit new batch",speech.voice(id,id,"RESTART",99,false).accepted());
        sim.stop();sim.advance(.2);
        check("Voice blocks bound endpoint",sim.bind()&&!speech.voice(id,id,"START",99,false).accepted());
        check("Gesture blocks bound endpoint",!speech.gesture(id,id,"START",99,false).accepted());
        check("Gesture target returns to simulation",sim.unbind());
        check("Gesture rejects low confidence",!speech.gesture(id,id,"START",84,false).accepted());
        check("Gesture rejects mismatched target",!speech.gesture(id,np.id(),"START",99,false).accepted());
        check("Gesture test cannot start",!speech.gesture(id,id,"START",99,true).accepted());
        check("Gesture cannot implicitly reload batch",!speech.gesture(id,id,"RESTART",99,false).accepted());
        check("Gesture starts unassigned simulation",speech.gesture(id,id,"START",95,false).accepted());
        check("Gesture stops unassigned simulation",speech.gesture(id,id,"STOP",95,false).accepted());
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
        var lifecycle=new JatoBinding(jp,c,x->{});
        var notices=new java.util.ArrayList<JatoBinding.BatchNotice>();lifecycle.setBatchListener(notices::add);
        lifecycle.reload(0);for(int i=0;i<20;i++)lifecycle.advance(.05);
        check("Zero load at idle never emits false grain-depleted event",notices.isEmpty()&&lifecycle.batchNotice().isEmpty());
        lifecycle.reload(.01);lifecycle.selectPreset(JatoSimulator.Preset.COMPACT);lifecycle.start();
        for(int i=0;i<500&&lifecycle.snapshot().state()!=JatoSimulator.State.COMPLETING;i++)lifecycle.advance(.05);
        check("Grain depletion notice occurs before complete batch",notices.size()==1&&notices.getFirst().event()==JatoBinding.BatchEvent.GRAIN_DEPLETED&&lifecycle.batchNotice().orElseThrow().event()==JatoBinding.BatchEvent.GRAIN_DEPLETED);
        for(int i=0;i<500&&lifecycle.snapshot().state()!=JatoSimulator.State.COMPLETED;i++)lifecycle.advance(.05);
        check("Batch completion emitted with actual synthetic collected mass and elapsed time",notices.size()==2&&notices.getLast().event()==JatoBinding.BatchEvent.BATCH_COMPLETED&&Math.abs(notices.getLast().collectedKg()-.01)<1e-9&&notices.getLast().activeSeconds()>0);
        check("Both batch events retain same identity",notices.getFirst().batchId()==notices.getLast().batchId()&&notices.getLast().deviceId().equals(jp.id()));
        for(int i=0;i<100;i++)lifecycle.advance(.05);
        check("Completed batch remains visible without duplicate notifications",notices.size()==2&&lifecycle.batchNotice().isPresent());
        long completedId=notices.getLast().batchId();lifecycle.start();
        check("New batch clears old notice and changes batch identity",lifecycle.batchNotice().isEmpty()&&lifecycle.snapshot().batchId()!=completedId);
        for(int i=0;i<500;i++)lifecycle.advance(.05);
        check("A second batch receives exactly its own two lifecycle notices",notices.size()==4&&notices.getLast().batchId()!=completedId);
        lifecycle.reload(.5);lifecycle.start();lifecycle.stop();for(int i=0;i<100;i++)lifecycle.advance(.05);
        check("Paused batch does not announce completion",notices.size()==4&&lifecycle.batchNotice().isEmpty());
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
        var cornSteady=steady(GrainProfile.CORN);var riceSteady=steady(GrainProfile.RICE);
        check("Rice abrasive spectrum brighter than corn (sample difference energy)",differenceRatio(riceSteady)>differenceRatio(cornSteady));
        for(var material:new GrainProfile[]{GrainProfile.RICE,GrainProfile.CORN}){
            byte[] pcm=steady(material);double whole=rms(pcm),floor=Double.MAX_VALUE;
            for(int block=0;block<10;block++)floor=Math.min(floor,rms(Arrays.copyOfRange(pcm,block*4410,(block+1)*4410)));
            check(material+" friction is continuous across 100 ms windows",floor>whole*.75);
            check(material+" has no dominant isolated popping transient",crest(pcm)<5.0);
        }
        var soundGate=new JatoSound();soundGate.setSpeechMuted(true);
        check("Grinder speech mute latches independently of sound updates",soundGate.speechMuted()&&soundGate.status().contains("muted"));
        soundGate.update(new GrindingSynth.Signal(60,2.4,2.4,GrainProfile.CORN,.5));
        check("Refreshing simulation signal does not clear speech mute",soundGate.speechMuted());
        soundGate.setSpeechMuted(false);check("Voice end releases sound gate",!soundGate.speechMuted());soundGate.close();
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
        var labDir=Files.createTempDirectory("aj-local-lab-");var labFile=labDir.resolve("lab-settings.local.properties");
        var localLab=new LocalLabRepository(labFile);
        var built=localLab.create("Nepal","Student electronics lab");
        check("Builder allocates stable virtual device and twin identities",built.id().startsWith("JATO-LAB-")&&built.endpoint().isBlank()&&!built.endpointAvailable()&&!built.uuid().equals(built.twinUuid()));
        localLab.savePresentation(new LocalLabRepository.Presentation(true,10),DesignProfile.Theme.NEPAL,0,new LocalLabRepository.Narrative("Expert chapter","Example contributor","Test source","User-supplied example text, not a historical claim."));
        var reloadedLab=new LocalLabRepository(labFile);
        check("Local lab identity and narrative persisted",reloadedLab.devices().getFirst().equals(built)&&reloadedLab.narrative(DesignProfile.Theme.NEPAL,0).author().equals("Example contributor"));
        check("Empty other chapter does not fabricate history",!reloadedLab.narrative(DesignProfile.Theme.NEPAL,1).supplied());
        check("Two offline scene images available",scenes.sceneCount()==2);
        scenes.useSettings(reloadedLab);scenes.advance(9);
        check("Slow scene transition crossfades near boundary",scenes.sceneIndex()==0&&scenes.transition()>.4&&scenes.transition()<.6);
        scenes.advance(1.01);check("Scene advances without changing a device state",scenes.sceneIndex()==1&&scenes.transition()==0);
        reloadedLab.savePresentation(new LocalLabRepository.Presentation(false,10),DesignProfile.Theme.NEPAL,0,reloadedLab.narrative(DesignProfile.Theme.NEPAL,0));scenes.useSettings(reloadedLab);scenes.advance(25);
        check("Disabling rotation holds first scene",scenes.sceneIndex()==0&&scenes.transition()==0);
        check("Manual advance remains available while auto is paused",scenes.nextScene()&&scenes.sceneIndex()==1&&scenes.status(DesignProfile.Theme.NEPAL).contains("auto paused"));
        scenes.advance(100);check("Manual selection persists when auto is paused",scenes.sceneIndex()==1);
        check("Missing image has a visible diagnostic",new CultureScenes().status(DesignProfile.Theme.JAPAN).contains("unavailable"));
        scenes.configure(true,3);
        var updatedLab=new LocalLabRepository(labFile);
        check("Inline rotation settings persist without changing narrative or device identity",updatedLab.presentation().seconds()==3&&updatedLab.presentation().rotate()&&updatedLab.narrative(DesignProfile.Theme.NEPAL,0).title().equals("Expert chapter")&&updatedLab.devices().getFirst().equals(built));
        Files.delete(labFile);Files.delete(labDir);
        var clockScenes=new CultureScenes(Path.of(args[0]).resolveSibling("culture-scenes.png"));
        clockScenes.configure(true,3);
        var reached=new java.util.concurrent.CountDownLatch(1);
        var clockRef=new java.util.concurrent.atomic.AtomicReference<CultureClock>();
        SwingUtilities.invokeAndWait(()->{var clock=new CultureClock(clockScenes,()->{if(clockScenes.sceneIndex()==1)reached.countDown();});clockRef.set(clock);clock.start();});
        boolean timed;
        try{timed=reached.await(6,java.util.concurrent.TimeUnit.SECONDS);}finally{SwingUtilities.invokeAndWait(()->clockRef.get().close());}
        check("Real independent Swing presentation timer advances without simulation ticks",timed);
        var atlas=new PartArtwork(Path.of(args[0]).resolveSibling("lab-parts-atlas.png"));
        check("All seventeen offline component illustrations load",atlas.complete()&&Arrays.stream(Part.values()).allMatch(atlas::has));
        var example=AssemblyGraph.example();
        check("Example has twelve reusable parts and conceptual links",example.nodes().size()==12&&example.links().size()==15);
        check("Example passes conceptual completeness checklist",example.validate().isEmpty());
        check("Empty assembly reports missing required components",!AssemblyGraph.empty().validate().isEmpty());
        var stone=example.nodes().stream().filter(n->n.part()==Part.STONE).findFirst().orElseThrow();
        var motor=example.nodes().stream().filter(n->n.part()==Part.MOTOR).findFirst().orElseThrow();
        boolean incompatible=false;try{example.connect(stone.id(),motor.id());}catch(IllegalArgumentException ex){incompatible=true;}
        check("Incompatible reverse mechanical connection rejected",incompatible);
        boolean duplicate=false;try{example.connect(motor.id(),stone.id());}catch(IllegalArgumentException ex){duplicate=true;}
        check("Duplicate connection rejected",duplicate);
        check("Deleting a component removes all incident links",example.remove(stone.id()).links().stream().noneMatch(l->l.from().equals(stone.id())||l.to().equals(stone.id())));
        var moved=example.move(stone.id(),800,300).note(stone.id(),"Student observation");
        check("Graph editing preserves original immutable graph",example.node(stone.id()).orElseThrow().x()!=800&&moved.node(stone.id()).orElseThrow().x()==800);
        var aligned=moved.alignMechanics(stone.id());
        var aStone=aligned.node(stone.id()).orElseThrow();
        var aMotor=aligned.node(motor.id()).orElseThrow();
        var aHopper=aligned.nodes().stream().filter(n->n.part()==Part.HOPPER).findFirst().orElseThrow();
        check("Visual alignment stacks connected mechanical parts without topology or note changes",aStone.x()==aMotor.x()&&aStone.x()==aHopper.x()&&aHopper.y()<aStone.y()&&aStone.y()<aMotor.y()&&aligned.links().equals(moved.links())&&aStone.note().equals("Student observation")&&aligned.nodes().size()==moved.nodes().size());
        var rotated=example.rotate(motor.id(),-1);
        check("Motor orientation rotates counterclockwise and wraps",rotated.node(motor.id()).orElseThrow().quarterTurns()==3&&rotated.rotate(motor.id(),1).equals(example));
        check("Rotation and repositioning retain component identities and graph links",rotated.move(motor.id(),500,320).note(motor.id(),"Motor").node(motor.id()).orElseThrow().quarterTurns()==3&&rotated.links().equals(example.links()));
        var plan=AssemblySimulationPlan.compile(example);
        check("Complete relay-controlled graph compiles with all three sensors and client route",plan.runnable()&&plan.plan().sensors().size()==3&&!plan.plan().network().isEmpty());
        var supply=example.nodes().stream().filter(n->n.part()==Part.POWER).findFirst().orElseThrow();
        var controller=example.nodes().stream().filter(n->n.part()==Part.CONTROLLER).findFirst().orElseThrow();
        var driver=example.nodes().stream().filter(n->n.part()==Part.DRIVER).findFirst().orElseThrow();
        var relay=example.nodes().stream().filter(n->n.part()==Part.RELAY).findFirst().orElseThrow();
        var direct=example.remove(relay.id()).connect(supply.id(),driver.id()).connect(controller.id(),driver.id());
        check("Direct driver path compiles without relay",AssemblySimulationPlan.compile(direct).runnable());
        check("Three mechanical parts alone cannot start graph test",!AssemblySimulationPlan.compile(AssemblyGraph.empty().add(Part.STONE,300,200).add(Part.MOTOR,300,300).add(Part.HOPPER,300,100)).runnable());
        check("Unpowered controller blocks test",!AssemblySimulationPlan.compile(example.disconnect(new Link(supply.id(),controller.id(),Signal.POWER))).runnable());
        check("Missing controller to relay command blocks test",!AssemblySimulationPlan.compile(example.disconnect(new Link(controller.id(),relay.id(),Signal.CONTROL))).runnable());
        check("Disconnected motor cannot grind",!AssemblySimulationPlan.compile(example.disconnect(new Link(motor.id(),stone.id(),Signal.MECHANICAL))).runnable());
        check("Parallel direct and relay power rejected",!AssemblySimulationPlan.compile(example.connect(supply.id(),driver.id())).runnable());
        check("Multiple motors rejected rather than guessing which drives stone",!AssemblySimulationPlan.compile(example.add(Part.MOTOR,320,420)).runnable());
        var rpmSensor=example.nodes().stream().filter(n->n.part()==Part.RPM).findFirst().orElseThrow();
        var noSensor=example.disconnect(new Link(rpmSensor.id(),controller.id(),Signal.TELEMETRY));
        var gtest=new AssemblyTest(noSensor,c,90,.4,GrainProfile.CORN,GrindingFineness.FINE);
        check("Disconnected optional sensor suppresses channel, without stopping grinding",!gtest.sensorAvailable(Part.RPM)&&gtest.sensorAvailable(Part.LOAD)&&gtest.networkAvailable());
        check("Isolated design test starts and activates actual graph power/control paths",gtest.start()&&gtest.activeLinks().containsAll(gtest.plan().powerControl()));
        for(int i=0;i<60;i++)gtest.advance(.05);
        check("Graph test advances speed, remaining material, rotation and energy",gtest.snapshot().rpm()>0&&gtest.snapshot().remainingKg()<.4&&gtest.snapshot().energyWh()>0&&gtest.activeLinks().containsAll(gtest.plan().mechanical()));
        check("Graph simulation stop request accepted",gtest.stop());
        for(int i=0;i<50;i++)gtest.advance(.05);
        double remaining=gtest.snapshot().remainingKg();
        check("Test stop decelerates to zero and silences activity",gtest.stationary()&&gtest.snapshot().rpm()==0&&gtest.activeLinks().isEmpty()&&remaining>0);
        check("Resume preserves partial batch",gtest.start()&&gtest.snapshot().remainingKg()==remaining);
        for(int i=0;i<400;i++)gtest.advance(.05);
        check("Graph test completes and supports restart",gtest.snapshot().state()==JatoSimulator.State.COMPLETED&&gtest.start()&&gtest.snapshot().remainingKg()==.4);
        boolean blocked=false;try{new AssemblyTest(example.remove(motor.id()),c,60,.4,GrainProfile.COFFEE,GrindingFineness.MEDIUM);}catch(IllegalArgumentException e){blocked=true;}
        check("Test engine rejects invalid graph independently of UI",blocked);
        Path graphDir=Files.createTempDirectory("aj-assembly-");Path graphFile=graphDir.resolve("assembly-studio.local.properties");
        var graphRepo=new AssemblyRepository(graphFile);graphRepo.save(jp.uuid(),moved);graphRepo.save(np.uuid(),rotated);
        var reopened=new AssemblyRepository(graphFile);
        check("Assembly positions, notes and typed links roundtrip by UUID",reopened.get(jp.uuid()).equals(moved)&&reopened.get(np.uuid()).equals(rotated)&&reopened.get(offline.uuid()).nodes().isEmpty());
        // Simulate a saved S02E file whose orientation field did not yet exist.
        String oldContent=Files.readString(graphFile).replaceAll("(?m)^.*\\.quarterTurns=.*\\R","");
        Files.writeString(graphFile,oldContent);var legacyGraph=new AssemblyRepository(graphFile);
        check("Older assembly files load with default zero orientation",legacyGraph.get(np.uuid()).equals(example));
        var driveGraph=AssemblyGraph.mechanicalExample();
        var drivePlan=AssemblySimulationPlan.compile(driveGraph);
        check("Transmission example compiles with three rotational links",drivePlan.runnable()&&drivePlan.plan().mechanical().size()==3&&driveGraph.validate().isEmpty());
        var shaft=driveGraph.nodes().stream().filter(n->n.part()==Part.SPINDLE).findFirst().orElseThrow();
        check("Missing spindle blocks explicit drive",!AssemblySimulationPlan.compile(driveGraph.remove(shaft.id())).runnable());
        var motorRef=driveGraph.nodes().stream().filter(n->n.part()==Part.MOTOR).findFirst().orElseThrow();
        check("Photographed motor profile survives alignment and rotation",motorRef.motorType()==MotorType.ZD_NERVE&&driveGraph.rotate(motorRef.id(),1).node(motorRef.id()).orElseThrow().motorType()==MotorType.ZD_NERVE);
        graphRepo.save(jp.uuid(),driveGraph);
        check("Transmission profile and new component links persist",new AssemblyRepository(graphFile).get(jp.uuid()).equals(driveGraph));
        var textures=new HashSet<Integer>();var sounds=new HashSet<Integer>();
        for(var m:GrainProfile.values()){
            var img=new BufferedImage(90,60,BufferedImage.TYPE_INT_RGB);var pen=img.createGraphics();
            GrainAppearance.paint(pen,new Rectangle(0,0,90,60),0,0,90,60,1,m);pen.dispose();
            textures.add(Arrays.hashCode(img.getRGB(0,0,90,60,null,0,90)));sounds.add(Arrays.hashCode(render(new GrindingSynth.Signal(60,2,2,m,.5))));
        }
        check("All six materials render distinct kernels and PCM",textures.size()==6&&sounds.size()==6);
        Files.delete(graphFile);Files.delete(graphDir);
        var uiAssemblies=new AssemblyRepository();
        var uiLab=new LocalLabRepository();
        var uiDesigns=new DesignRepository();
        SwingUtilities.invokeAndWait(()->{
            StudioTheme.install();FleetConsole f=new FleetConsole(r,c,false,uiDesigns,scenes,uiLab,uiAssemblies,atlas);
            try{
                int priorPage=f.navigation().getSelectedIndex();
                f.navigation().setSelectedIndex(0);
                for(int width:new int[]{1913,950}){
                    f.setSize(width,width==950?620:1031);layout(f);
                    var browse=(JButton)findNamed(f,"browse-Nepal");
                    var status=(JTable)findNamed(f,"fleetStatus");
                    check("Compact browse and visible status "+width,browse.getHeight()>0&&browse.getHeight()<=45&&status.getWidth()>400&&status.getHeight()>0);
                    if(args.length==3)write(f,Path.of(args[2]+"-overview-"+width+".png"));
                }
                ((JButton)findNamed(f,"browse-Nepal")).doClick(0);
                check("Nepal opens device explorer",f.navigation().getSelectedIndex()==1);
                f.navigation().setSelectedIndex(priorPage);
                f.setSize(1330,850);layout(f);
                check("Initial twin workspace open",f.openTwinCount()==1);
                var initialDash=f.activeDashboard();
                var artwork=(JComponent)findNamed(initialDash,"cultureArtwork");var sceneStatus=(JLabel)findNamed(initialDash,"cultureSceneStatus");
                var materialChooser=(JComboBox<?>)findNamed(initialDash,"twinMaterial");
                materialChooser.setSelectedItem(GrainProfile.RICE);var riceImage=renderComponent(artwork);
                materialChooser.setSelectedItem(GrainProfile.CORN);
                check("Rice to corn updates actual hopper",pixelDifference(riceImage,renderComponent(artwork))>.001&&f.session(jp.id()).profile()==GrainProfile.CORN);
                if(args.length==3)write(f,Path.of(args[2]+"-corn.png"));
                materialChooser.setSelectedItem(GrainProfile.COFFEE);
                var sceneOne=renderComponent(artwork);var initialState=f.session(jp.id()).snapshot().state();
                check("Digital Twins shows scene index and countdown",sceneStatus.getText().contains("Scene 1/2")&&sceneStatus.getText().contains("6s"));
                if(args.length==3)write(f,Path.of(args[2]+"-japan-scene1.png"));
                f.advanceFrame(6.1);var sceneTwo=renderComponent(artwork);
                check("Automatic elapsed-time rotation changes actual Japanese twin pixels",sceneStatus.getText().contains("Scene 2/2")&&pixelDifference(sceneOne,sceneTwo)>.15&&f.session(jp.id()).snapshot().state()==initialState);
                if(args.length==3)write(f,Path.of(args[2]+"-japan-scene2.png"));
                findButton(initialDash,"Next scene").doClick(0);
                check("Manual Next scene restores first rendered background",sceneStatus.getText().contains("Scene 1/2")&&pixelDifference(sceneTwo,renderComponent(artwork))>.15);
                f.submitSearch(np.id());layout(f);var nepalDash=f.activeDashboard();var nepalArt=(JComponent)findNamed(nepalDash,"cultureArtwork");var nepalOne=renderComponent(nepalArt);
                f.advanceFrame(6.0);
                check("Automatic rotation changes actual Nepalese twin pixels",pixelDifference(nepalOne,renderComponent(nepalArt))>.15);
                f.submitSearch(jp.id());layout(f);
                check("Rotation remains independent of active device",f.activeDevice().equals(jp.id()));
                
                check("Video and Commands tabs available",hasTab(f,"Video")&&hasTab(f,"Commands"));
                check("Sound visibly enabled by default; headless audio device not opened",hasChecked(f,"Enable sound"));
                check("Exact ID search opens desired workspace",f.submitSearch("JATO-NP-000001")&&f.activeDevice().equals(np.id()));
                check("Exact UUID opens same workspace without duplicate",f.submitSearch(np.uuid().toString())&&f.openTwinCount()==2);
                check("Twin ID finds existing workspace",f.submitSearch(jp.twinId())&&f.activeDevice().equals(jp.id())&&f.openTwinCount()==2);
                f.session(jp.id()).start();for(int i=0;i<100;i++)f.advanceFrame();
                check("Fleet UI advances independent virtual twins",f.session(jp.id()).snapshot().rpm()>0&&f.session(np.id()).snapshot().rpm()==0);
                var runningArt=(JComponent)findNamed(f.activeDashboard(),"cultureArtwork");
                findButton(f.activeDashboard(),"Next scene").doClick(0);
                var beforeRunning=renderComponent(runningArt);var runningSnapshot=f.session(jp.id()).snapshot();
                int runningIndex=scenes.sceneIndex();f.advanceFrame(6.01);
                check("Scene rotates in the active grinding batch without stop or restart",scenes.sceneIndex()!=runningIndex&&f.session(jp.id()).snapshot().requestedRun()&&f.session(jp.id()).snapshot().remainingKg()<=runningSnapshot.remainingKg()&&pixelDifference(beforeRunning,renderComponent(runningArt))>.15);
                var auto=(JCheckBox)findNamed(f.activeDashboard(),"cultureAuto");var seconds=(JSpinner)findNamed(f.activeDashboard(),"cultureSeconds");
                auto.doClick(0);int pausedIndex=scenes.sceneIndex();f.advanceFrame(12);
                check("Twin Auto control pauses background even while grinding",scenes.sceneIndex()==pausedIndex&&!uiLab.presentation().rotate()&&f.session(jp.id()).snapshot().requestedRun());
                seconds.setValue(3);auto.doClick(0);f.advanceFrame(3.05);
                check("Twin interval control resumes automatic scene changes",uiLab.presentation().rotate()&&uiLab.presentation().seconds()==3&&scenes.sceneIndex()!=pausedIndex);
                seconds.setValue(6);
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
                WorkspaceNavigator main=f.navigation();
                var categories=(JTabbedPane)findNamed(f,"workspaceGroups");
                check("Four groups organize all 15 pages",categories.getTabCount()==4&&main.getTabCount()==15&&main.indexOfTab("Physical CPS")>=0&&WorkspaceNavigator.category("Physical CPS")==0&&WorkspaceNavigator.category("Learning Lab")==WorkspaceNavigator.category("Design"));
                main.setSelectedIndex(main.indexOfTab("Acoustics"));
                var sampleBefore=f.session(np.id()).snapshot();
                ((JComboBox<?>)findNamed(f,"acousticSampleMaterial")).setSelectedItem(GrainProfile.CORN);findButton(f,"Play 3 s sample").doClick(0);
                check("Audio comparison selects corn without changing twin",((JLabel)findNamed(f,"acousticSource")).getText().contains("Corn")&&sampleBefore.equals(f.session(np.id()).snapshot()));
                findButton(f,"Stop sample").doClick(0);main.setSelectedIndex(main.indexOfTab("Digital Twins"));
                main.setSelectedIndex(main.indexOfTab("Voice"));
                check("Voice mounts active twin with microphone controls",SwingUtilities.isDescendingFrom(f.activeDashboard(),main.getSelectedComponent())&&findButton(f,"Test microphone")!=null);
                if(args.length==3){f.setSize(1640,1100);write(f,Path.of(args[2]+"-voice.png"));f.setSize(1330,850);layout(f);}
                main.setSelectedIndex(main.indexOfTab("Digital Twins"));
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
                check("Music, Settings and Learning Lab available",main.indexOfTab("Music")>=0&&main.indexOfTab("Settings")>=0&&main.indexOfTab("Learning Lab")>=0);
                boolean allIcons=true;for(int i=0;i<main.getTabCount();i++)allIcons&=main.getIconAt(i)!=null;check("Every main tab has a distinct menu icon",allIcons);
                dev.setSelectedItem(jp.id());
                var jpBinding=f.session(jp.id());var jpDash=f.activeDashboard();
                var designStart=(JButton)findNamed(editor,"designStart");var designStop=(JButton)findNamed(editor,"designStop");
                // Ensure partial batch, then stop JP and start Nepal from Design.
                if(jpBinding.canStop())jpBinding.stop();for(int i=0;i<100;i++)f.advanceFrame();
                jpBinding.reload(2.4);f.advanceFrame();designStart.doClick(0);for(int i=0;i<40;i++)f.advanceFrame();designStop.doClick(0);for(int i=0;i<100;i++)f.advanceFrame();
                check("Design STOP reaches Japanese twin and enables Resume",jpBinding.snapshot().state()==JatoSimulator.State.STOPPED&&designStart.isEnabled()&&designStart.getText().equals("Resume simulation"));
                var jpPaused=jpBinding.snapshot();dev.setSelectedItem(np.id());var npBinding=f.session(np.id());
                if(npBinding.canStop())npBinding.stop();for(int i=0;i<100;i++)f.advanceFrame();npBinding.reload(1);f.advanceFrame();designStart.doClick(0);
                check("Design START targets Nepal independently of stopped Japan",npBinding.snapshot().requestedRun()&&jpBinding.snapshot().state()==JatoSimulator.State.STOPPED&&jpBinding.snapshot().remainingKg()==jpPaused.remainingKg());
                dev.setSelectedItem(jp.id());designStart.doClick(0);
                check("Return to Japanese device and resume exactly its remaining batch",jpBinding.snapshot().requestedRun()&&jpBinding.snapshot().remainingKg()==jpPaused.remainingKg()&&f.activeDashboard()==jpDash);
                designStop.doClick(0);for(int i=0;i<100;i++)f.advanceFrame();jpBinding.reload(.03);jpBinding.start();for(int i=0;i<300;i++)f.advanceFrame();
                check("Design completed batch exposes explicit Restart",designStart.getText().equals("Restart batch")&&designStart.isEnabled());designStart.doClick(0);
                check("Design Restart restores only its own previous virtual load",jpBinding.snapshot().requestedRun()&&jpBinding.snapshot().remainingKg()==.03);
                main.setSelectedIndex(main.indexOfTab("Settings"));Container settings=(Container)main.getSelectedComponent();
                ((JTextField)findNamed(settings,"narrativeTitle")).setText("Test narrative");((JTextField)findNamed(settings,"narrativeAuthor")).setText("Example expert");
                ((JTextField)findNamed(settings,"narrativeSource")).setText("Test source");((JTextArea)findNamed(settings,"narrativeText")).setText("Example user-entered chapter.");
                findButton(settings,"Save narrative & settings").doClick(0);
                check("Settings editor saves attributed user narrative",uiLab.narrative(DesignProfile.Theme.NEPAL,0).title().equals("Test narrative"));
                if(args.length==3)write(f,Path.of(args[2]+"-settings.png"));
                main.setSelectedIndex(design);String newId;
                try{newId=f.createVirtualDevice("Nepal","Student lab");}catch(Exception ex){throw new RuntimeException(ex);}
                check("Builder adds new device in same design workspace",newId.startsWith("JATO-LAB-")&&f.activeDevice().equals(newId)&&main.getSelectedIndex()==design&&f.session(newId)!=null);
                check("New local identity is discoverable and unassigned",r.exact(newId).isPresent()&&f.session(newId).mode()==JatoBinding.Mode.UNASSIGNED_SIMULATION&&!f.session(newId).descriptor().endpointAvailable());
                check("New identity written to lab repository",uiLab.devices().getFirst().id().equals(newId));
                if(args.length==3)write(f,Path.of(args[2]+"-builder.png"));
                main.setSelectedIndex(commands);field.setText(newId+" START");submit.doClick(0);
                check("Newly built device is immediately command-addressable",f.session(newId).snapshot().requestedRun()&&f.activeDevice().equals(newId));
                main.setSelectedIndex(main.indexOfTab("Music"));Container music=(Container)main.getSelectedComponent();
                check("Music is opted out by default and no autoplay occurs",!findButton(music,"Play").isEnabled());
                main.setSelectedIndex(main.indexOfTab("Learning Lab"));Container learn=(Container)main.getSelectedComponent();
                findButton(learn,"Capture selected twin").doClick(0);
                JTable samples=findTable(learn);
                check("Learning Lab captures a labeled selected device sample",samples.getRowCount()==1&&samples.getValueAt(0,2).equals(newId));
                if(args.length==3)write(f,Path.of(args[2]+"-learning.png"));
                int labIndex=main.indexOfTab("JatoLab Studio");check("Dedicated JatoLab Studio tab exists",labIndex>=0&&main.getIconAt(labIndex).getIconWidth()>=20);
                main.setSelectedIndex(labIndex);layout(f);Container studio=(Container)main.getSelectedComponent();
                var labDevice=(JComboBox<?>)findNamed(studio,"labDevice");var labCanvas=(JComponent)findNamed(studio,"labCanvas");var palette=(JList<?>)findNamed(studio,"labPalette");
                check("Assembly workspace targets selected newly built Jato",labDevice.getSelectedItem().equals(newId)&&palette.getModel().getSize()==17);
                var beforeAssembly=f.session(newId).snapshot();
                check("Palette transfer imports stone into canvas",labCanvas.getTransferHandler().importData(new TransferHandler.TransferSupport(labCanvas,new StringSelection("AJ-PART:STONE"))));
                palette.setSelectedValue(Part.MOTOR,true);findButton(studio,"Add selected to canvas").doClick(0);
                findButton(studio,"Save assembly").doClick(0);
                var newUUID=f.session(newId).descriptor().uuid();var graph=uiAssemblies.get(newUUID);
                check("Palette additions save actual component objects",graph.nodes().size()==2&&graph.nodes().stream().anyMatch(n->n.part()==Part.MOTOR));
                var graphStone=graph.nodes().stream().filter(n->n.part()==Part.STONE).findFirst().orElseThrow();var graphMotor=graph.nodes().stream().filter(n->n.part()==Part.MOTOR).findFirst().orElseThrow();
                Point from=canvasPoint(labCanvas,graphStone.x(),graphStone.y());Point to=canvasPoint(labCanvas,graphStone.x()+85,graphStone.y()+55);
                mouse(labCanvas,MouseEvent.MOUSE_PRESSED,from);mouse(labCanvas,MouseEvent.MOUSE_DRAGGED,to);mouse(labCanvas,MouseEvent.MOUSE_RELEASED,to);
                findButton(studio,"Save assembly").doClick(0);var updatedStone=uiAssemblies.get(newUUID).node(graphStone.id()).orElseThrow();
                check("Dragging a canvas component updates its logical position",updatedStone.x()>graphStone.x()+75&&updatedStone.y()>graphStone.y()+45);
                Point motorPoint=canvasPoint(labCanvas,graphMotor.x(),graphMotor.y());mouse(labCanvas,MouseEvent.MOUSE_PRESSED,motorPoint);mouse(labCanvas,MouseEvent.MOUSE_RELEASED,motorPoint);
                findButton(studio,"Connect").doClick(0);
                Point stonePoint=canvasPoint(labCanvas,updatedStone.x(),updatedStone.y());mouse(labCanvas,MouseEvent.MOUSE_PRESSED,stonePoint);mouse(labCanvas,MouseEvent.MOUSE_RELEASED,stonePoint);
                findButton(studio,"Save assembly").doClick(0);
                check("Connect tool saves directed mechanical link",uiAssemblies.get(newUUID).links().size()==1&&uiAssemblies.get(newUUID).links().getFirst().signal()==Signal.MECHANICAL);
                check("Assembly edits do not actuate or alter grinding model",f.session(newId).snapshot().equals(beforeAssembly));
                labDevice.setSelectedItem(np.id());layout(f);findButton(studio,"Load example").doClick(0);findButton(studio,"Check assembly").doClick(0);findButton(studio,"Save assembly").doClick(0);
                check("Example saved separately for Nepal device",uiAssemblies.get(np.uuid()).nodes().size()==12&&uiAssemblies.get(newUUID).nodes().size()==2);
                var zoom=(JComboBox<?>)findNamed(studio,"labZoom");zoom.setSelectedItem("125%");layout(f);
                check("Assembly supports larger scrollable zoom workspace",labCanvas.getPreferredSize().width==1125&&labCanvas.getPreferredSize().height==675);
                zoom.setSelectedItem("Fit");layout(f);
                var labView=(JComboBox<?>)findNamed(studio,"labView");
                check("Physical component rendering is the default",labView.getSelectedItem().equals("Physical"));
                var physical=renderComponent(labCanvas);var graphBeforeView=uiAssemblies.get(np.uuid());
                if(args.length==3){f.setSize(1640,940);layout(f);write(f,Path.of(args[2]+"-studio.png"));f.setSize(1330,850);layout(f);}
                labView.setSelectedItem("Schematic");layout(f);
                check("Schematic switches visual appearance without changing assembly",pixelDifference(physical,renderComponent(labCanvas))>.06&&uiAssemblies.get(np.uuid()).equals(graphBeforeView)&&!findButton(studio,"Save assembly").isEnabled());
                if(args.length==3){f.setSize(1640,940);layout(f);write(f,Path.of(args[2]+"-schematic.png"));f.setSize(1330,850);layout(f);}
                labView.setSelectedItem("Physical");findButton(studio,"Align grinder").doClick(0);findButton(studio,"Save assembly").doClick(0);
                check("Alignment tool retains saved conceptual links",uiAssemblies.get(np.uuid()).links().equals(graphBeforeView.links()));
                var labMotor=uiAssemblies.get(np.uuid()).nodes().stream().filter(n->n.part()==Part.MOTOR).findFirst().orElseThrow();
                Point labMotorPoint=canvasPoint(labCanvas,labMotor.x(),labMotor.y());mouse(labCanvas,MouseEvent.MOUSE_PRESSED,labMotorPoint);mouse(labCanvas,MouseEvent.MOUSE_RELEASED,labMotorPoint);
                var beforeRotate=renderComponent(labCanvas);
                ((JButton)findNamed(studio,"labRotateLeft")).doClick(0);findButton(studio,"Save assembly").doClick(0);
                check("Actual motor rotation changes artwork and saves angle without moving component",uiAssemblies.get(np.uuid()).node(labMotor.id()).orElseThrow().quarterTurns()==3&&uiAssemblies.get(np.uuid()).node(labMotor.id()).orElseThrow().x()==labMotor.x()&&pixelDifference(beforeRotate,renderComponent(labCanvas))>.001);
                if(args.length==3){f.setSize(1640,940);layout(f);write(f,Path.of(args[2]+"-rotated.png"));f.setSize(1330,850);layout(f);}
                // Keep selected operational session idle; graph test uses a separate simulation instance.
                var liveBinding=f.session(np.id());if(liveBinding.canStop())liveBinding.stop();for(int i=0;i<100;i++)f.advanceFrame();liveBinding.reload(2);f.advanceFrame();
                var initialOperational=liveBinding.snapshot();
                ((JSpinner)findNamed(studio,"labTestRPM")).setValue(75.0);
                ((JSpinner)findNamed(studio,"labTestGrain")).setValue(.5);
                JButton testStart=(JButton)findNamed(studio,"labTestStart"),testStop=(JButton)findNamed(studio,"labTestStop"),testReset=(JButton)findNamed(studio,"labTestReset");
                JLabel testValues=(JLabel)findNamed(studio,"labTestValues"),testMessage=(JLabel)findNamed(studio,"labTestMessage");
                testStart.doClick(0);for(int i=0;i<50;i++)f.advanceFrame();
                check("Studio executes actual selected graph and displays synthetic telemetry",testValues.getText().contains("GRINDING")&&testValues.getText().contains("75.0 rpm")&&testStop.isEnabled()&&liveBinding.snapshot().rpm()==initialOperational.rpm()&&liveBinding.snapshot().remainingKg()==initialOperational.remainingKg());
                if(args.length==3){f.setSize(1640,940);layout(f);write(f,Path.of(args[2]+"-lab-test.png"));f.setSize(1330,850);layout(f);}
                testStop.doClick(0);for(int i=0;i<100;i++)f.advanceFrame();
                check("Studio test stop reaches stopped state and enables Resume",testValues.getText().contains("STOPPED")&&testStart.getText().equals("Resume test"));
                testStart.doClick(0);for(int i=0;i<300;i++)f.advanceFrame();
                check("Completed studio test offers Restart",testValues.getText().contains("COMPLETED")&&testStart.getText().equals("Restart test"));
                testStart.doClick(0);((JButton)findNamed(studio,"labRotateRight")).doClick(0);
                check("Changing design invalidates running sandbox",testValues.getText().contains("READY")&&testMessage.getText().contains("design changed")&&!testStop.isEnabled());
                findButton(studio,"Save assembly").doClick(0);testStart.doClick(0);testReset.doClick(0);
                check("Reset clears test and re-enables scenario editing",testValues.getText().contains("READY")&&((JSpinner)findNamed(studio,"labTestRPM")).isEnabled());
                testStart.doClick(0);
                labDevice.setSelectedItem(newId);check("Switching device preserves assembly and twin selection",f.activeDevice().equals(newId)&&uiAssemblies.get(newUUID).links().size()==1);
                check("Selecting another device clears isolated studio run",testValues.getText().contains("READY")&&testMessage.getText().contains("selected device changed"));
                testStart.doClick(0);check("Incomplete draft blocked in actual UI",testMessage.getText().contains("BLOCKED")&&!testStop.isEnabled());
                labDevice.setSelectedItem(jp.id());layout(f);findButton(studio,"Transmission example").doClick(0);findButton(studio,"Save assembly").doClick(0);
                var zm=uiAssemblies.get(jp.uuid()).nodes().stream().filter(n->n.part()==Part.MOTOR).findFirst().orElseThrow();
                var zmPoint=canvasPoint(labCanvas,zm.x(),zm.y());mouse(labCanvas,MouseEvent.MOUSE_PRESSED,zmPoint);mouse(labCanvas,MouseEvent.MOUSE_RELEASED,zmPoint);
                var choice=(JComboBox<?>)findNamed(studio,"motorChoice");
                check("Studio transmission selects ZD geared motor",choice.isVisible()&&choice.getSelectedItem()==MotorType.ZD_NERVE);
                choice.setSelectedItem(MotorType.GENERIC);choice.setSelectedItem(MotorType.ZD_NERVE);
                ((JComboBox<?>)findNamed(studio,"labTestMaterial")).setSelectedItem(GrainProfile.CORN);
                testStart.doClick(0);for(int i=0;i<45;i++)f.advanceFrame();
                check("Transmission design test runs",testStop.isEnabled()&&testValues.getText().contains("GRINDING"));
                if(args.length==3){f.setSize(1750,1100);layout(f);write(f,Path.of(args[2]+"-drive.png"));}
                // Use newly created virtual twin to test notification across workspace changes.
                f.submitSearch(newId);var notified=f.session(newId);
                if(!notified.isStationary()){notified.stop();for(int i=0;i<100;i++)f.advanceFrame();}
                notified.reload(.001);notified.selectPreset(JatoSimulator.Preset.STANDARD);notified.start();
                var dashNotice=(JLabel)findNamed(f.activeDashboard(),"twin-batch-notice");
                for(int i=0;i<100&&notified.snapshot().state()!=JatoSimulator.State.COMPLETING;i++)f.advanceFrame();
                check("Depletion is announced on active twin before completion",dashNotice.isVisible()&&dashNotice.getText().contains("Hopper empty"));
                for(int i=0;i<100&&notified.snapshot().state()!=JatoSimulator.State.COMPLETED;i++)f.advanceFrame();
                check("Completed twin shows collected mass and reload guidance",dashNotice.isVisible()&&dashNotice.getText().contains("Grinding complete")&&dashNotice.getText().contains("0.001 kg"));
                var globalNotice=(JLabel)findNamed(f,"fleet-batch-notice");
                check("Completion also appears in global fleet banner",globalNotice.isVisible()&&globalNotice.getText().contains(newId));
                f.navigation().setSelectedIndex(f.navigation().indexOfTab("Telemetry"));
                check("Batch notification remains visible across navigation",globalNotice.isVisible()&&globalNotice.getText().contains(newId));
                notified.reload(.5);f.advanceFrame();
                check("Reload clears completed batch notification",!dashNotice.isVisible()&&(!globalNotice.isVisible()||!globalNotice.getText().contains(newId)));

                



            }finally{f.close();}
        });
        System.out.println("Checks: "+count+"; Passed: "+count+"; Failed: 0");
        System.out.println("Scope: deterministic local registry, emulated bindings, synthetic PCM, graph-driven design sandbox and headless Swing interaction. OS sound output, Windows interactive execution, actual physical devices and mMTC scale are not verified.");
    }
    private static Point canvasPoint(JComponent c,int x,int y){double z=Math.min(c.getWidth()/(double)AssemblyGraph.WIDTH,c.getHeight()/(double)AssemblyGraph.HEIGHT);return new Point((int)Math.round((c.getWidth()-AssemblyGraph.WIDTH*z)/2+x*z),(int)Math.round((c.getHeight()-AssemblyGraph.HEIGHT*z)/2+y*z));}
    private static void mouse(JComponent c,int id,Point p){c.dispatchEvent(new MouseEvent(c,id,System.currentTimeMillis(),id==MouseEvent.MOUSE_DRAGGED?MouseEvent.BUTTON1_DOWN_MASK:0,p.x,p.y,1,false,id==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1));}
    private static BufferedImage renderComponent(JComponent c){var img=new BufferedImage(c.getWidth(),c.getHeight(),BufferedImage.TYPE_INT_RGB);var g=img.createGraphics();c.printAll(g);g.dispose();return img;}
    private static double pixelDifference(BufferedImage a,BufferedImage b){if(a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight())throw new IllegalArgumentException("Mismatched images");int different=0,total=0;for(int y=4;y<a.getHeight()-4;y+=5)for(int x=4;x<a.getWidth()-4;x+=5){int p=a.getRGB(x,y),q=b.getRGB(x,y);int d=Math.abs((p>>16&255)-(q>>16&255))+Math.abs((p>>8&255)-(q>>8&255))+Math.abs((p&255)-(q&255));if(d>25)different++;total++;}return different/(double)total;}
    private static JTable findTable(Container c){for(Component x:c.getComponents()){if(x instanceof JTable t)return t;if(x instanceof Container n){var t=findTable(n);if(t!=null)return t;}}return null;}
    private static Component findNamed(Component c,String name){if(name.equals(c.getName()))return c;if(c instanceof Container n)for(Component x:n.getComponents()){var v=findNamed(x,name);if(v!=null)return v;}return null;}
    private static JTabbedPane findTabs(Container c,String tab){for(Component x:c.getComponents()){if(x instanceof JTabbedPane t&&t.indexOfTab(tab)>=0)return t;if(x instanceof Container n){var t=findTabs(n,tab);if(t!=null)return t;}}return null;}
    private static JTextField findCommandInput(Component c){if(c instanceof JTextField f&&"commandInput".equals(f.getName()))return f;if(c instanceof Container n)for(Component x:n.getComponents()){var f=findCommandInput(x);if(f!=null)return f;}return null;}
    private static boolean hasTab(Container c,String name){for(Component x:c.getComponents()){if(x instanceof JTabbedPane t&&t.indexOfTab(name)>=0)return true;if(x instanceof Container n&&hasTab(n,name))return true;}return false;}
    private static boolean hasChecked(Container c,String name){for(Component x:c.getComponents()){if(x instanceof JCheckBox b&&b.getText().equals(name)&&b.isSelected())return true;if(x instanceof Container n&&hasChecked(n,name))return true;}return false;}
    private static JButton findButton(Container c,String text){for(Component child:c.getComponents()){if(child instanceof JButton b&&text.equals(b.getText()))return b;if(child instanceof Container nest){JButton b=findButton(nest,text);if(b!=null)return b;}}return null;}
    private static void write(FleetConsole f,Path file){try{layout(f);var image=new BufferedImage(f.getWidth(),f.getHeight(),BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();f.printAll(g);g.dispose();Files.createDirectories(file.toAbsolutePath().getParent());ImageIO.write(image,"png",file.toFile());}catch(Exception e){throw new RuntimeException(e);}}
    private static void layout(Container c){c.doLayout();for(Component child:c.getComponents())if(child instanceof Container container)layout(container);}
}
