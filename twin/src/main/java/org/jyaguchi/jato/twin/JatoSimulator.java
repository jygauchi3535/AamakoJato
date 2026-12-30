package org.jyaguchi.jato.twin;

import org.jyaguchi.jato.core.SimulationConfig;
import org.jyaguchi.jato.core.GrindingFineness;
import org.jyaguchi.jato.acoustics.GrainProfile;
import java.util.Objects;

/**
 * Deterministic, local-only preview model. No GPIO, network, serial, API or live device binding.
 * Model values are synthetic, not calibrated to a physical grinder.
 */
public final class JatoSimulator {
    public enum Preset {
        STANDARD("Standard"), COMPACT("Aamako Compact"), LARGE("Aamako Large"), TRADITIONAL("Traditional Nepali");
        private final String title;
        Preset(String title){this.title=title;}
        public String toString(){return title;}
        public boolean brush(){return this==COMPACT||this==LARGE;}
    }
    private Preset preset=Preset.STANDARD;
    private double collected, dischargeAge=1;
    public boolean selectPreset(Preset next){
        if(state!=State.IDLE && state!=State.COMPLETED)return false;
        preset=Objects.requireNonNull(next);
        return true;
    }
    public enum State { IDLE, STARTING, GRINDING, STOPPING, STOPPED, COMPLETING, COMPLETED }
    public record Snapshot(State state, boolean requestedRun, double rpm, double remainingKg,
            double initialKg, double currentA, double voltageV, double temperatureC,
            double elapsedSeconds, double energyWh, double angleDegrees, long batchId, Preset preset, double collectedKg, double dischargeAge) {
        public double trayKg(){return Math.max(0,initialKg-remainingKg-collectedKg);}
        public boolean sweeping(){return preset.brush() && trayKg()>1e-10 && rpm>0;}
        public double progress() { return initialKg > 0 ? Math.max(0, Math.min(1, 1-remainingKg/initialKg)) : 0; }
        public double powerW() { return currentA*voltageV; }
    }
    private final SimulationConfig c;
    private State state = State.IDLE;
    private GrainProfile grain=GrainProfile.COFFEE;
    private GrindingFineness fineness=GrindingFineness.MEDIUM;
    private long batchId=1;
    private double rpm, initialKg, remainingKg, currentA, temperatureC, elapsedSeconds, energyWh, angle;
    public JatoSimulator(SimulationConfig config) {
        c = config;
        initialKg = remainingKg = c.initialGrainKg();
        temperatureC = c.ambientTemperatureC();
    }
    public SimulationConfig config() { return c; }
    public Snapshot snapshot() {
        return new Snapshot(state, state == State.STARTING || state == State.GRINDING,
                rpm, remainingKg, initialKg, currentA, c.illustrativeVoltageV(),
                temperatureC, elapsedSeconds, energyWh, angle, batchId, preset, collected, dischargeAge);
    }
    public GrainProfile profile(){return grain;}
    public GrindingFineness fineness(){return fineness;}
    public boolean selectProfile(GrainProfile value){if(!isStationary())return false;grain=Objects.requireNonNull(value);return true;}
    public boolean selectFineness(GrindingFineness value){if(!isStationary())return false;fineness=Objects.requireNonNull(value);return true;}
    public boolean canStart() { return ((state == State.IDLE || state == State.STOPPED) && remainingKg > 1e-9) || (state==State.COMPLETED && initialKg>1e-9); }
    public boolean canStop() { return state == State.STARTING || state == State.GRINDING; }
    public boolean isStationary() { return state == State.IDLE || state == State.STOPPED || state == State.COMPLETED; }
    public boolean start() {
        if (!canStart()) return false;
        if(state==State.COMPLETED)reload(initialKg); // explicit virtual restart only
        state = State.STARTING; return true;
    }
    public boolean stop() {
        if (!canStop()) return false;
        state = State.STOPPING; return true;
    }
    // A separate, grain-free animation for isolated relay testing. No inferred
    // physical mass, current, temperature or motor-shaft measurement.
    void startBenchAnimation(){
        if(isStationary()){rpm=0;currentA=0;state=State.STARTING;}
    }
    void advanceBenchAnimation(double dt){
        if(!Double.isFinite(dt)||dt<=0||dt>0.25)throw new IllegalArgumentException("Invalid time step");
        if(state==State.STARTING||state==State.GRINDING){
            double speed=preset==Preset.TRADITIONAL?Math.min(32,c.targetRpm()):c.targetRpm();
            rpm=Math.min(speed,rpm+c.accelerationRpmPerSecond()*dt);
            if(rpm>=speed)state=State.GRINDING;
            elapsedSeconds+=dt;angle=(angle+rpm*6*dt)%360;
        }
    }
    // Relay demo visualisation: no spindle sensor, so stop the synthetic motion
    // when the GPIO report is OFF or unavailable, without inventing coast-down.
    void haltBenchAnimation(){
        if(isStationary())return;
        rpm=0;currentA=0;state=State.STOPPED;
    }
    public boolean reload(double massKg) {
        if (!isStationary() || !Double.isFinite(massKg) || massKg < 0 || massKg > c.maxGrainKg()) return false;
        state = State.IDLE;
        batchId++;dischargeAge=1;
        initialKg = remainingKg = massKg;
        rpm = currentA = elapsedSeconds = energyWh = angle = collected = 0;
        temperatureC = c.ambientTemperatureC();
        return true;
    }
    /** Updates simulated time in bounded, deterministic increments; no wall-clock dependency. */
    public void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0 || dt > 0.25) throw new IllegalArgumentException("Invalid time step");
        if (state == State.STARTING || state == State.GRINDING) {
            double speed=preset==Preset.TRADITIONAL?Math.min(32,c.targetRpm()):c.targetRpm();
            rpm = Math.min(speed, rpm + c.accelerationRpmPerSecond()*dt);
            if (rpm >= speed) state = State.GRINDING;
            remainingKg = Math.max(0, remainingKg-c.throughputKgPerSecondAt60Rpm()*grain.throughputFactor()*fineness.throughputFactor()*(rpm/60.0)*dt);
            if (remainingKg <= 1e-9) { remainingKg=0; state=State.COMPLETING; }
        } else if (state==State.COMPLETING && preset.brush() && collected<initialKg) {
            // Continue sweeping at the current speed through the last pass.
        } else if (state == State.STOPPING || state == State.COMPLETING) {
            rpm = Math.max(0, rpm-c.decelerationRpmPerSecond()*dt);
            if (rpm < 1e-9) {
                rpm=0;
                state = state == State.COMPLETING ? State.COMPLETED : State.STOPPED;
            }
        }
        dischargeAge+=dt;
        double ground=initialKg-remainingKg;
        if(!preset.brush()) collected=ground;
        else if(rpm>0){
            // One discharge per revolution, aligned with the chute in the renderer.
            double outlet=preset==Preset.LARGE?0:90;
            if((angle-outlet+360)%360+rpm*6*dt>=360 && ground>collected){collected=ground;dischargeAge=0;}
        }
        currentA = preset!=Preset.TRADITIONAL && rpm > 0 ? 0.5 + 2.5*(rpm/c.targetRpm())*(remainingKg>0 ? grain.loadFactor()*fineness.loadFactor() : 0.4) : 0;
        if (rpm > 0 || state == State.STARTING) elapsedSeconds += dt;
        energyWh += currentA*c.illustrativeVoltageV()*dt/3600;
        double targetTemp = c.ambientTemperatureC() + (preset==Preset.TRADITIONAL?0:12)*(rpm/c.targetRpm());
        temperatureC += (targetTemp-temperatureC)*Math.min(1,dt/15.0);
        angle = (angle + rpm*6.0*dt)%360;
    }
}
