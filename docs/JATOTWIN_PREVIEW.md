# AJ-M02-S00 — Standalone JatoTwin Java preview

An early visual prototype requested ahead of the complete AJ-M02 architecture gate. AJ-M00 local commit is confirmed from user logs; AJ-M01 hardware requirements remain open. No physical device is connected or controllable by this release. It is a useful simulation candidate, not an operational live digital twin or proven model of a stone grinder.

## Launch
From the v2.0 repository root in PowerShell:

```powershell
python .\tools\python\run_jato_twin.py
```

This compiles the Java sources and runs deterministic model and headless UI verification first, then opens the standalone Swing window. It uses javac and java on PATH (a JDK 21+). Python is only the launcher/verifier; the application and simulation are Java. No dependencies are downloaded. Alternative with existing Gradle:

```powershell
gradle --offline verifyTwin
gradle --offline run
```

The Gradle build is provided for the existing development workflow; it has not been run in the Linux packaging environment, which does not have Gradle installed.

To run only the verification and render a synthetic preview image:

```powershell
python .\tools\python\run_jato_twin.py --verify-only --render
```

## Test
1. Confirm SIMULATION / NO HARDWARE CONNECTION banner.
2. Click Start simulation: simulated RPM ramps up, the upper stone animates, synthetic grain mass decreases.
3. Click Stop simulation: requested state switches to STOP; simulated RPM decreases to zero, then reports STOPPED.
4. Resume if grain remains. If grain reaches zero, automatic simulated completion decelerates to zero.
5. Choose a new grain mass and reload/reset while stationary. Zero grain cannot accept a start.
6. Confirm closing the application simply stops simulation. No networking, serial, GPIO, driver commands, live activation, OTO registration or replay backend are included.

All displayed RPM, current, energy, temperature and mass values are synthetic and use config/twin-simulation.properties. The simplified visual geometry is conceptual, not based on verified dimensions. The later digital twin will synchronize with measured device telemetry via validated interfaces, distinct from this simulation-only backend.
