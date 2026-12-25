package org.jyaguchi.jato.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Synthetic settings, intentionally separate from any physical-device profile. */
public record SimulationConfig(String deviceId, double initialGrainKg, double maxGrainKg,
        double targetRpm, double maxTargetRpm, double throughputKgPerSecondAt60Rpm,
        double accelerationRpmPerSecond, double decelerationRpmPerSecond,
        double illustrativeVoltageV, double ambientTemperatureC) {

    public SimulationConfig {
        if (deviceId == null || !deviceId.startsWith("JATO-SIM-")) {
            throw new IllegalArgumentException("Only a simulation identity is allowed.");
        }
        if (!Double.isFinite(initialGrainKg) || initialGrainKg < 0 || initialGrainKg > maxGrainKg
                || !positive(maxGrainKg) || !positive(targetRpm) || !positive(maxTargetRpm)
                || targetRpm > maxTargetRpm || !positive(throughputKgPerSecondAt60Rpm)
                || !positive(accelerationRpmPerSecond) || !positive(decelerationRpmPerSecond)
                || !positive(illustrativeVoltageV) || !Double.isFinite(ambientTemperatureC)) {
            throw new IllegalArgumentException("Invalid simulation settings.");
        }
    }

    private static boolean positive(double value) { return Double.isFinite(value) && value > 0; }

    public static SimulationConfig load(Path path) throws IOException {
        Properties p = new Properties();
        try (var reader = Files.newBufferedReader(path)) { p.load(reader); }
        return new SimulationConfig(p.getProperty("deviceId"), d(p,"initialGrainKg"),d(p,"maxGrainKg"),
                d(p,"targetRpm"),d(p,"maxTargetRpm"),d(p,"throughputKgPerSecondAt60Rpm"),
                d(p,"accelerationRpmPerSecond"),d(p,"decelerationRpmPerSecond"),
                d(p,"illustrativeVoltageV"),d(p,"ambientTemperatureC"));
    }
    private static double d(Properties p,String key) {
        return Double.parseDouble(p.getProperty(key, ""));
    }
}
