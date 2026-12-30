package org.jyaguchi.jato.twin;

import org.jyaguchi.jato.core.JatoRegistry.Descriptor;
import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.GrindingFineness;
import org.jyaguchi.jato.acoustics.GrainProfile;
import java.util.Objects;
import java.util.function.Consumer;

/** Mode and assignment boundary. Physical operation is separately scoped to an isolated relay bench. */
public final class JatoBinding {
    public enum Mode { UNASSIGNED_SIMULATION, BOUND_EMULATED }
    private final Descriptor device;
    private final JatoSimulator local,endpoint;
    private JatoSimulator benchView;
    private final Consumer<String> events;
    public enum BatchEvent { GRAIN_DEPLETED, BATCH_COMPLETED }
    public record BatchNotice(String deviceId,Mode mode,long batchId,BatchEvent event,double initialKg,double collectedKg,double activeSeconds){}
    private Consumer<BatchNotice> batchListener=notice->{};
    public void setBatchListener(Consumer<BatchNotice> listener){batchListener=Objects.requireNonNull(listener);}
    public java.util.Optional<BatchNotice> batchNotice(){
        if(isPhysicalMode())return java.util.Optional.empty();
        var s=snapshot();
        BatchEvent event=s.state()==JatoSimulator.State.COMPLETING?BatchEvent.GRAIN_DEPLETED:s.state()==JatoSimulator.State.COMPLETED?BatchEvent.BATCH_COMPLETED:null;
        return event==null?java.util.Optional.empty():java.util.Optional.of(new BatchNotice(device.id(),mode,s.batchId(),event,s.initialKg(),s.collectedKg(),s.elapsedSeconds()));
    }
    private Mode mode=Mode.UNASSIGNED_SIMULATION;
    public enum OperationMode {
        CYBER_ONLY("Cyber-Only Mode"), CYBER_PHYSICAL("Cyber-Physical Mode"), PHYSICAL_ONLY("Physical-Only Mode");
        private final String label; OperationMode(String label){this.label=label;}
        @Override public String toString(){return label;}
    }
    private OperationMode operation=OperationMode.CYBER_ONLY;
    private BenchControl bench;
    private boolean seenOn, syncBlocked;
    public OperationMode operationMode(){return operation;}
    public boolean isPhysicalMode(){return operation!=OperationMode.CYBER_ONLY;}
    public boolean isPhysicalOnly(){return operation==OperationMode.PHYSICAL_ONLY;}
    public String physicalStatus(){return bench==null?"No physical binding":bench.observation().status();}
    public boolean setOperationMode(OperationMode next,BenchControl link){
        Objects.requireNonNull(next);
        if(next==operation)return true;
        if(mode!=Mode.UNASSIGNED_SIMULATION||!backend().isStationary()||pendingStart)return false;
        if(bench!=null&&(!bench.observation().off()||bench.busy()))return false;
        if(next!=OperationMode.CYBER_ONLY&&(link==null||link.busy()||!link.observation().off()))return false;
        invalidatePendingStart();
        if(next!=OperationMode.CYBER_ONLY){
            // Dedicated unloaded animation preserves the user's cyber-only batch,
            // and doesn't invent a physical grain quantity or consume virtual grain.
            benchView=new JatoSimulator(local.config());
            benchView.reload(0);benchView.selectPreset(local.snapshot().preset());
            benchView.selectProfile(local.profile());benchView.selectFineness(local.fineness());
        }else benchView=null;
        operation=next;bench=next==OperationMode.CYBER_ONLY?null:link;
        seenOn=false;syncBlocked=false;
        emit("Operation mode "+next+"; no ON requested");return true;
    }
    private long revision;
    private boolean pendingStart;
    public boolean hasPendingStart(){return pendingStart;}
    public long reservePendingStart(){invalidatePendingStart();pendingStart=true;return revision;}
    public boolean pendingStartValid(long token){return pendingStart&&token==revision;}
    public void clearPendingStart(long token){if(pendingStartValid(token))invalidatePendingStart();}
    // Retain the S02L4D voice API.
    public boolean hasPendingVoiceStart(){return hasPendingStart();}
    public long reserveVoiceStart(){return reservePendingStart();}
    public boolean voiceStartValid(long token){return pendingStartValid(token);}
    public void clearVoiceStart(long token){clearPendingStart(token);}
    private void invalidatePendingStart(){revision++;pendingStart=false;}
    public JatoBinding(Descriptor d,SimulationConfig c,Consumer<String> events){
        this(d,new JatoSimulator(c),events);
    }
    public JatoBinding(Descriptor d,JatoSimulator simulation,Consumer<String> events){
        this.device=Objects.requireNonNull(d); local=Objects.requireNonNull(simulation);endpoint=new JatoSimulator(simulation.config());
        this.events=Objects.requireNonNull(events);
    }
    public Descriptor descriptor(){return device;}
    public Mode mode(){return mode;}
    private JatoSimulator backend(){return isPhysicalMode()?benchView:mode==Mode.BOUND_EMULATED?endpoint:local;}
    public JatoSimulator.Snapshot snapshot(){return backend().snapshot();}
    public SimulationConfig config(){return local.config();}
    public boolean canStart(){return !isPhysicalMode()?backend().canStart():!bench.busy()&&bench.observation().ready()&&backend().isStationary();}
    public boolean canStop(){return isPhysicalMode()||pendingStart||backend().canStop();}
    public boolean isStationary(){return backend().isStationary()&&(!isPhysicalMode()||(!bench.busy()&&bench.observation().off()));}
    public GrainProfile profile(){return backend().profile();}
    public GrindingFineness fineness(){return backend().fineness();}
    public boolean selectPreset(JatoSimulator.Preset p){
        if(isPhysicalMode()||!backend().selectPreset(p))return false;invalidatePendingStart();
        emit("Simulation model: "+p);return true;
    }
    public boolean selectProfile(GrainProfile g){if(isPhysicalMode()||!backend().selectProfile(g))return false;invalidatePendingStart();emit("Synthetic material: "+g);return true;}
    public boolean selectFineness(GrindingFineness f){if(isPhysicalMode()||!backend().selectFineness(f))return false;invalidatePendingStart();emit("Synthetic fineness: "+f);return true;}
    public boolean canBind(){return !isPhysicalMode()&&mode==Mode.UNASSIGNED_SIMULATION&&device.endpointAvailable()&&local.isStationary()&&endpoint.isStationary();}
    public boolean canUnbind(){return mode==Mode.BOUND_EMULATED&&endpoint.isStationary()&&local.isStationary();}
    public boolean bind(){
        if(!canBind())return false;
        invalidatePendingStart();mode=Mode.BOUND_EMULATED;emit("Bound stand-in "+device.endpoint()+"; no start requested");return true;
    }
    public boolean unbind(){
        if(!canUnbind())return false;
        invalidatePendingStart();mode=Mode.UNASSIGNED_SIMULATION;emit("Unbound demo endpoint; local simulation resumed idle/stopped");return true;
    }
    private void emit(String message){events.accept(device.id()+" | "+message);}
    public boolean start(){
        invalidatePendingStart();
        if(isPhysicalMode()){
            if(!canStart())return false;
            boolean accepted=bench.request(true);if(accepted)emit("Relay ON queued; awaiting acknowledged output");return accepted;
        }
        var prior=snapshot().state();
        if(!backend().start())return false;
        emit((prior==JatoSimulator.State.COMPLETED?"Virtual batch reloaded and restarted":prior==JatoSimulator.State.STOPPED?"Resume accepted":"Start accepted")+" ("+mode+")");return true;
    }
    public boolean stop(){
        boolean pending=pendingStart;invalidatePendingStart();
        if(isPhysicalMode()){
            syncBlocked=true;boolean accepted=bench.request(false);if(accepted)emit("Relay OFF queued; awaiting acknowledged output");
            return accepted||pending;
        }
        if(!backend().stop()){if(pending)emit("Pending interaction start cancelled by STOP");return pending;}
        emit("Stop accepted ("+mode+")");return true;
    }
    public boolean reload(double kg){if(isPhysicalMode()||!backend().reload(kg))return false;invalidatePendingStart();emit("Synthetic load reset: "+kg+" kg");return true;}
    public void advance(double dt){
        if(isPhysicalMode()){
            var observed=bench.observation();
            if(isPhysicalOnly())return; // no virtual material or rotation progression
            if(!observed.fresh()){syncBlocked=true;backend().haltBenchAnimation();}
            else if(!observed.on()){
                backend().haltBenchAnimation();
                if(observed.off()){seenOn=false;syncBlocked=false;}
            }else if(!seenOn&&!syncBlocked&&"ON".equals(observed.requested())){
                seenOn=true;backend().startBenchAnimation();
            }
            backend().advanceBenchAnimation(dt);
            return;
        }
        var previous=backend().snapshot().state();
        backend().advance(dt);
        var now=backend().snapshot().state();
        if(previous!=now){
            if(now==JatoSimulator.State.COMPLETED||now==JatoSimulator.State.STOPPED)emit("Reported synthetic state: "+now);
            batchNotice().ifPresent(notice->{
                emit(String.format(java.util.Locale.ROOT,"Batch %d | %s | %.3f kg input | %.3f kg collected | %.2f s active (%s)",
                    notice.batchId(),notice.event(),notice.initialKg(),notice.collectedKg(),notice.activeSeconds(),notice.mode()));
                batchListener.accept(notice);
            });
        }
    }
}
