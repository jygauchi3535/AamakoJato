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
    public enum State { IDLE, STARTING, GRINDING, STOPPING, STOPPED, COMPLETING, COMPLETED }
    public record Snapshot(State state, boolean requestedRun, double rpm, double remainingKg,
            double initialKg, double currentA, double voltageV, double temperatureC,
            double elapsedSeconds, double energyWh, double angleDegrees, long batchId) {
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
                temperatureC, elapsedSeconds, energyWh, angle, batchId);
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
    public boolean reload(double massKg) {
        if (!isStationary() || !Double.isFinite(massKg) || massKg < 0 || massKg > c.maxGrainKg()) return false;
        state = State.IDLE;
        batchId++;
        initialKg = remainingKg = massKg;
        rpm = currentA = elapsedSeconds = energyWh = angle = 0;
        temperatureC = c.ambientTemperatureC();
        return true;
    }
    /** Updates simulated time in bounded, deterministic increments; no wall-clock dependency. */
    public void advance(double dt) {
        if (!Double.isFinite(dt) || dt <= 0 || dt > 0.25) throw new IllegalArgumentException("Invalid time step");
        if (state == State.STARTING || state == State.GRINDING) {
            rpm = Math.min(c.targetRpm(), rpm + c.accelerationRpmPerSecond()*dt);
            if (rpm >= c.targetRpm()) state = State.GRINDING;
            remainingKg = Math.max(0, remainingKg-c.throughputKgPerSecondAt60Rpm()*grain.throughputFactor()*fineness.throughputFactor()*(rpm/60.0)*dt);
            if (remainingKg <= 1e-9) { remainingKg=0; state=State.COMPLETING; }
        } else if (state == State.STOPPING || state == State.COMPLETING) {
            rpm = Math.max(0, rpm-c.decelerationRpmPerSecond()*dt);
            if (rpm < 1e-9) {
                rpm=0;
                state = state == State.COMPLETING ? State.COMPLETED : State.STOPPED;
            }
        }
        currentA = rpm > 0 ? 0.5 + 2.5*(rpm/c.targetRpm())*(remainingKg>0 ? grain.loadFactor()*fineness.loadFactor() : 0.4) : 0;
        if (rpm > 0 || state == State.STARTING) elapsedSeconds += dt;
        energyWh += currentA*c.illustrativeVoltageV()*dt/3600;
        double targetTemp = c.ambientTemperatureC() + 12*(rpm/c.targetRpm());
        temperatureC += (targetTemp-temperatureC)*Math.min(1,dt/15.0);
        angle = (angle + rpm*6.0*dt)%360;
    }
}
