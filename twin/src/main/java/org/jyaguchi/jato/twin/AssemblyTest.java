package org.jyaguchi.jato.twin;

import java.util.*;
import org.jyaguchi.jato.core.*;
import org.jyaguchi.jato.core.lab.*;
import org.jyaguchi.jato.core.lab.AssemblyGraph.*;
import org.jyaguchi.jato.acoustics.GrainProfile;

/** Deterministic sandbox tied to one immutable compiled design. Never calls JatoBinding. */
public final class AssemblyTest {
    private final AssemblyGraph graph;
    private final AssemblySimulationPlan plan;
    private final JatoSimulator simulator;
    public AssemblyTest(AssemblyGraph graph,SimulationConfig base,double targetRpm,double grainKg,GrainProfile material,GrindingFineness fineness){
        var result=AssemblySimulationPlan.compile(graph);
        if(!result.runnable())throw new IllegalArgumentException(String.join("; ",result.errors()));
        if(!Double.isFinite(grainKg)||grainKg<=0)throw new IllegalArgumentException("Positive grain load required");
        this.graph=graph;plan=result.plan();
        var config=new SimulationConfig("JATO-SIM-LAB",grainKg,base.maxGrainKg(),targetRpm,base.maxTargetRpm(),base.throughputKgPerSecondAt60Rpm(),base.accelerationRpmPerSecond(),base.decelerationRpmPerSecond(),base.illustrativeVoltageV(),base.ambientTemperatureC());
        simulator=new JatoSimulator(config);simulator.selectProfile(material);simulator.selectFineness(fineness);
    }
    public boolean selectPreset(JatoSimulator.Preset p){
        return p!=JatoSimulator.Preset.TRADITIONAL && simulator.selectPreset(p);
    }
    public AssemblyGraph graph(){return graph;}
    public AssemblySimulationPlan plan(){return plan;}
    public GrainProfile profile(){return simulator.profile();}
    public GrindingFineness fineness(){return simulator.fineness();}
    public JatoSimulator.Snapshot snapshot(){return simulator.snapshot();}
    public boolean start(){return simulator.start();}
    public boolean stop(){return simulator.stop();}
    public boolean canStart(){return simulator.canStart();}
    public boolean canStop(){return simulator.canStop();}
    public boolean stationary(){return simulator.isStationary();}
    public void advance(double dt){simulator.advance(dt);}
    public boolean sensorAvailable(Part part){return plan.sensors().containsKey(part);}
    public boolean networkAvailable(){return !plan.network().isEmpty();}
    public Set<Link> activeLinks(){
        var s=snapshot();Set<Link> active=new HashSet<>();
        if(s.requestedRun()){active.addAll(plan.powerControl());active.addAll(plan.material());}
        if(s.rpm()>0)active.addAll(plan.mechanical());
        if(s.requestedRun()||s.rpm()>0){plan.sensors().values().forEach(active::addAll);active.addAll(plan.network());}
        return Set.copyOf(active);
    }
}
