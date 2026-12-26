package org.jyaguchi.jato.twin;

import org.jyaguchi.jato.core.JatoRegistry.Descriptor;
import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.GrindingFineness;
import org.jyaguchi.jato.acoustics.GrainProfile;
import java.util.Objects;
import java.util.function.Consumer;

/** Mode and assignment boundary. Both backends are local simulators, never real hardware. */
public final class JatoBinding {
    public enum Mode { UNASSIGNED_SIMULATION, BOUND_EMULATED }
    private final Descriptor device;
    private final JatoSimulator local,endpoint;
    private final Consumer<String> events;
    private Mode mode=Mode.UNASSIGNED_SIMULATION;
    public JatoBinding(Descriptor d,SimulationConfig c,Consumer<String> events){
        this(d,new JatoSimulator(c),events);
    }
    public JatoBinding(Descriptor d,JatoSimulator simulation,Consumer<String> events){
        this.device=Objects.requireNonNull(d); local=Objects.requireNonNull(simulation);endpoint=new JatoSimulator(simulation.config());
        this.events=Objects.requireNonNull(events);
    }
    public Descriptor descriptor(){return device;}
    public Mode mode(){return mode;}
    private JatoSimulator backend(){return mode==Mode.BOUND_EMULATED?endpoint:local;}
    public JatoSimulator.Snapshot snapshot(){return backend().snapshot();}
    public SimulationConfig config(){return local.config();}
    public boolean canStart(){return backend().canStart();}
    public boolean canStop(){return backend().canStop();}
    public boolean isStationary(){return backend().isStationary();}
    public GrainProfile profile(){return backend().profile();}
    public GrindingFineness fineness(){return backend().fineness();}
    public boolean selectPreset(JatoSimulator.Preset p){
        if(!backend().selectPreset(p))return false;
        emit("Simulation model: "+p);return true;
    }
    public boolean selectProfile(GrainProfile g){if(!backend().selectProfile(g))return false;emit("Synthetic material: "+g);return true;}
    public boolean selectFineness(GrindingFineness f){if(!backend().selectFineness(f))return false;emit("Synthetic fineness: "+f);return true;}
    public boolean canBind(){return mode==Mode.UNASSIGNED_SIMULATION&&device.endpointAvailable()&&local.isStationary()&&endpoint.isStationary();}
    public boolean canUnbind(){return mode==Mode.BOUND_EMULATED&&endpoint.isStationary()&&local.isStationary();}
    public boolean bind(){
        if(!canBind())return false;
        mode=Mode.BOUND_EMULATED;emit("Bound stand-in "+device.endpoint()+"; no start requested");return true;
    }
    public boolean unbind(){
        if(!canUnbind())return false;
        mode=Mode.UNASSIGNED_SIMULATION;emit("Unbound demo endpoint; local simulation resumed idle/stopped");return true;
    }
    private void emit(String message){events.accept(device.id()+" | "+message);}
    public boolean start(){
        var prior=snapshot().state();
        if(!backend().start())return false;
        emit((prior==JatoSimulator.State.COMPLETED?"Virtual batch reloaded and restarted":prior==JatoSimulator.State.STOPPED?"Resume accepted":"Start accepted")+" ("+mode+")");return true;
    }
    public boolean stop(){if(!backend().stop())return false;emit("Stop accepted ("+mode+")");return true;}
    public boolean reload(double kg){if(!backend().reload(kg))return false;emit("Synthetic load reset: "+kg+" kg");return true;}
    public void advance(double dt){
        var previous=backend().snapshot().state();
        backend().advance(dt);
        var now=backend().snapshot().state();
        if(previous!=now&&(now==JatoSimulator.State.COMPLETED||now==JatoSimulator.State.STOPPED))emit("Reported synthetic state: "+now);
    }
}
