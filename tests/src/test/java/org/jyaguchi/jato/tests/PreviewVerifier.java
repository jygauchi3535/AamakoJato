package org.jyaguchi.jato.tests;

import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.GrindingFineness;
import org.jyaguchi.jato.acoustics.GrainProfile;
import org.jyaguchi.jato.twin.JatoSimulator;
import org.jyaguchi.jato.twin.JatoSimulator.State;
import org.jyaguchi.jato.ui.TwinDashboard;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

public final class PreviewVerifier {
    private static int count;
    private static void check(String label, boolean ok) {
        if (!ok) throw new AssertionError("[FAIL] "+label);
        count++;
        System.out.println("[PASS] "+label);
    }
    private static void advance(JatoSimulator sim,int n) {for(int i=0;i<n;i++)sim.advance(.05);}
    public static void main(String[] args) throws Exception {
        if(args.length<1||args.length>2)throw new IllegalArgumentException("config path [render output path]");
        var c=SimulationConfig.load(Path.of(args[0]));
        var s=new JatoSimulator(c);
        check("Simulation identity",c.deviceId().startsWith("JATO-SIM-"));
        check("Initial state idle; RPM zero",s.snapshot().state()==State.IDLE&&s.snapshot().rpm()==0);
        check("Initial grain loaded",s.snapshot().remainingKg()==c.initialGrainKg());
        check("No stop accepted while idle",!s.stop());
        check("Start request accepted",s.start()&&s.snapshot().state()==State.STARTING&&s.snapshot().rpm()==0);
        check("Duplicate start rejected",!s.start());
        check("Reload rejected during motion request",!s.reload(1));
        advance(s,100);
        check("Simulated RPM reaches configured target",s.snapshot().state()==State.GRINDING&&Math.abs(s.snapshot().rpm()-c.targetRpm())<1e-9);
        check("Grain consumed and rotation animated",s.snapshot().remainingKg()<c.initialGrainKg()&&s.snapshot().remainingKg()>=0&&s.snapshot().angleDegrees()>=0);
        check("Synthetic power and energy recorded",s.snapshot().currentA()>0&&s.snapshot().energyWh()>0);
        check("Stop request accepted",s.stop()&&s.snapshot().state()==State.STOPPING&&!s.snapshot().requestedRun());
        check("Start rejected while slowing",!s.start());
        advance(s,100);
        check("Deceleration completes; reported state stopped",s.snapshot().state()==State.STOPPED&&s.snapshot().rpm()==0&&s.snapshot().currentA()==0);
        double previous=s.snapshot().remainingKg(); advance(s,100);
        check("No grain loss while stationary",s.snapshot().remainingKg()==previous);
        check("Manual resume preserves remaining load and batch counters",s.start()&&s.snapshot().remainingKg()==previous&&s.snapshot().elapsedSeconds()>0);
        s.stop();advance(s,100);
        check("Empty reload; start blocked",s.reload(0)&&!s.start());
        check("Invalid load rejected",!s.reload(-1)&&!s.reload(c.maxGrainKg()+1)&&!s.reload(Double.NaN));
        check("Small synthetic load ready",s.reload(.03)&&s.start());
        advance(s,300);
        check("Automatically completes when grain depleted",s.snapshot().state()==State.COMPLETED&&s.snapshot().remainingKg()==0&&s.snapshot().rpm()==0);
        long batch=s.snapshot().batchId();
        check("Explicit restart reloads prior virtual quantity and resets counters",s.canStart()&&s.start()&&s.snapshot().remainingKg()==.03&&s.snapshot().energyWh()==0&&s.snapshot().elapsedSeconds()==0&&s.snapshot().batchId()==batch+1);
        advance(s,300);
        check("Restarted batch can complete again",s.snapshot().state()==State.COMPLETED);
        check("Reset returns to idle and clears counters",s.reload(c.initialGrainKg())&&s.snapshot().state()==State.IDLE&&s.snapshot().elapsedSeconds()==0&&s.snapshot().energyWh()==0);
        boolean badStep=false; try{s.advance(Double.NaN);}catch(IllegalArgumentException ex){badStep=true;}
        check("Invalid simulation time step rejected",badStep);
        var fine=new JatoSimulator(c);var coarse=new JatoSimulator(c);var corn=new JatoSimulator(c);
        check("Six material profiles include corn, masala and others",GrainProfile.values().length==6&&GrainProfile.CORN!=null&&GrainProfile.MASALA!=null&&GrainProfile.OTHER!=null);
        check("Five synthetic fineness choices",GrindingFineness.values().length==5);
        fine.selectFineness(GrindingFineness.EXTRA_FINE);coarse.selectFineness(GrindingFineness.EXTRA_COARSE);
        corn.selectProfile(GrainProfile.CORN);
        fine.start();coarse.start();corn.start();advance(fine,100);advance(coarse,100);advance(corn,100);
        check("Finer recipe reduces synthetic throughput and increases energy",fine.snapshot().remainingKg()>coarse.snapshot().remainingKg()&&fine.snapshot().energyWh()>coarse.snapshot().energyWh());
        check("Recipe changes blocked during motion",!fine.selectProfile(GrainProfile.MASALA)&&!fine.selectFineness(GrindingFineness.COARSE));
        var coffee=new JatoSimulator(c);coffee.start();advance(coffee,100);
        check("Corn material alters synthetic throughput and current",corn.snapshot().remainingKg()>coffee.snapshot().remainingKg()&&corn.snapshot().currentA()>coffee.snapshot().currentA());
        check("Recipe is independent per simulator",coffee.profile()==GrainProfile.COFFEE&&fine.fineness()==GrindingFineness.EXTRA_FINE);
        for(var preset:JatoSimulator.Preset.values()){
            var run=new JatoSimulator(c);
            check(preset+" selectable",run.selectPreset(preset)&&run.reload(.27)&&run.start());
            advance(run,6);
            check(preset+" locks during run",!run.selectPreset(preset)&&run.stop());
            advance(run,20);
            var paused=run.snapshot();
            advance(run,10);
            check(preset+" pause preserves output",paused.state()==State.STOPPED&&paused.collectedKg()==run.snapshot().collectedKg()&&paused.trayKg()==run.snapshot().trayKg()&&run.start());
            boolean swept=false,balanced=true,finishing=false;
            for(int i=0;i<600&&!run.isStationary();i++){
                run.advance(.05);var v=run.snapshot();
                swept|=v.sweeping();finishing|=v.remainingKg()==0&&v.trayKg()>0;
                balanced&=Math.abs(v.remainingKg()+v.collectedKg()+v.trayKg()-.27)<1e-9;
            }
            var end=run.snapshot();
            check(preset+" material balance and outlet",balanced&&swept==preset.brush()&&(!preset.brush()||finishing)&&end.state()==State.COMPLETED&&end.collectedKg()==.27);
            check(preset+" electric drive accounting",(end.energyWh()==0)==(preset==JatoSimulator.Preset.TRADITIONAL));
            check(preset+" clean restart",run.start()&&run.snapshot().collectedKg()==0&&run.snapshot().trayKg()==0);
        }
        SwingUtilities.invokeAndWait(()->{
            for(var preset:JatoSimulator.Preset.values()){
                var sim=new JatoSimulator(c);sim.selectPreset(preset);sim.selectProfile(GrainProfile.CORN);
                var dashboard=new TwinDashboard(sim,false);sim.start();advance(sim,preset==JatoSimulator.Preset.COMPACT?223:218);
                dashboard.displayFrame();dashboard.setSize(1420,820);layout(dashboard);
                var frame=new BufferedImage(1420,820,BufferedImage.TYPE_INT_RGB);
                var painter=frame.createGraphics();dashboard.printAll(painter);painter.dispose();
                check(preset+" dashboard rendered",sim.snapshot().preset()==preset&&sim.snapshot().collectedKg()>0);
                if(args.length==2)try{ImageIO.write(frame,"png",Path.of(args[1]).resolveSibling(preset.name()+".png").toFile());}
                catch(Exception ex){throw new RuntimeException(ex);}
            }
            var demo=new JatoSimulator(c);
            TwinDashboard panel=new TwinDashboard(demo,false);
            JButton start=findButton(panel,"Start simulation");
            JButton stop=findButton(panel,"Stop simulation");
            JButton reload=findButton(panel,"Reload grain / reset");
            check("UI start enabled and stop disabled at idle",start.isEnabled()&&!stop.isEnabled());
            start.doClick(0);
            check("UI start request reaches simulation model",demo.snapshot().state()==State.STARTING&&!start.isEnabled()&&stop.isEnabled());
            double angle0=demo.snapshot().angleDegrees();
            for(int i=0;i<100;i++) panel.advanceFrame();
            check("UI frames advance virtual rotation and grain telemetry",demo.snapshot().angleDegrees()!=angle0&&demo.snapshot().remainingKg()<c.initialGrainKg());
            panel.setSize(1180,760);layout(panel);
            BufferedImage image=new BufferedImage(1180,760,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();panel.printAll(g);g.dispose();
            check("Headless Swing dashboard constructed and painted",image.getRGB(10,10)!=0);
            if(args.length==2){
                try{Path output=Path.of(args[1]); Files.createDirectories(output.toAbsolutePath().getParent());ImageIO.write(image,"png",output.toFile());}
                catch(Exception e){throw new RuntimeException(e);}
            }
            stop.doClick(0);
            check("UI stop request reaches simulation model",demo.snapshot().state()==State.STOPPING);
            for(int i=0;i<100;i++) panel.advanceFrame();
            check("UI shows resume enabled after simulated stop",demo.snapshot().state()==State.STOPPED&&start.isEnabled()&&start.getText().equals("Resume simulation")&&!stop.isEnabled()&&reload.isEnabled());
            double remainder=demo.snapshot().remainingKg();start.doClick(0);
            check("UI resume preserves remaining grain",demo.snapshot().state()==State.STARTING&&demo.snapshot().remainingKg()==remainder);
            stop.doClick(0);for(int i=0;i<100;i++)panel.advanceFrame();
            demo.reload(.03);panel.displayFrame();start.doClick(0);for(int i=0;i<300;i++)panel.advanceFrame();
            check("UI completed state offers Restart batch",demo.snapshot().state()==State.COMPLETED&&start.isEnabled()&&start.getText().equals("Restart batch"));
            start.doClick(0);
            check("UI restart begins new virtual batch",demo.snapshot().state()==State.STARTING&&demo.snapshot().remainingKg()==.03&&demo.snapshot().elapsedSeconds()==0);
            stop.doClick(0);for(int i=0;i<100;i++)panel.advanceFrame();
            reload.doClick(0);
            check("UI reload resets simulated state",demo.snapshot().state()==State.IDLE&&demo.snapshot().energyWh()==0);
        });
        System.out.println("Checks: "+count+"; Passed: "+count+"; Failed: 0");
        System.out.println("Scope: deterministic simulated state and headless Swing rendering only; no physical connection.");
    }
    private static JButton findButton(Container container,String text){
        for(Component child:container.getComponents()){
            if(child instanceof JButton b && text.equals(b.getText())) return b;
            if(child instanceof Container c){ JButton b=findButton(c,text);if(b!=null)return b; }
        }
        return null;
    }
    private static void layout(Container container){
        container.doLayout();
        for(Component c:container.getComponents())if(c instanceof Container child)layout(child);
    }
}
