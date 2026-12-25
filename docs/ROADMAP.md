# AJ-M00–AJ-M13 working roadmap

This reconciles discussion in this thread. The exact separately authored roadmap from the other thread was not supplied; supersede this mapping only after explicit reconciliation.

| Milestone | Deliverable | Exit gate |
|---|---|---|
| AJ-M00 | Charter, repo skeleton, policies, baseline verifier | Local structure check passes; user initializes Git and reviews charter |
| AJ-M01 | Legacy evidence, as-built hardware assessment, procurement | Board, motor, driver, relay, power supply, sensor, enclosure dimensions and prior publications confirmed; budget reviewed |
| AJ-M02 | Layered architecture, state/command contracts, simulation boundaries | Interface and fault requirements reviewed; no hardware assumptions buried in code |
| AJ-M03 | Embedded firmware with state machine | Compile, mock and isolated bench tests; hardware safety review before live motor |
| AJ-M04 | Device abstraction and local communication | Authentication, timeout and reconnect tests; simulated backend |
| AJ-M05 | JatoCore, standalone UI, functional JatoTwin | Read-only telemetry and isolated simulation; requested vs reported state |
| AJ-M06 | Local multilingual JatoVoice | Offline evaluation in three languages; false accepts/rejects, latency, noisy conditions |
| AJ-M07 | Intelligent sensing, twin synchronization and analytics | Sensor calibration, feedback freshness and missing/invalid data tests |
| AJ-M08 | Standalone CPS verification | Safety gate, physical test authorization, reproducible measured results |
| AJ-M09 | Jyaguchi-Next provider and OTO twin delivery | Verified delivery/cache and compatible local execution; scoped device connection |
| AJ-M10 | IoOT/IoT/JUMR/JCO integration | Confirm real interfaces; integration tests and authorization |
| AJ-M11 | mMTC device/twin management and emulation | Physical and virtual workloads measured separately |
| AJ-M12 | Comparative performance, robustness and scalability | Fair baselines; documented settings, seeds, repeats and uncertainties |
| AJ-M13 | Reproducible release and manuscript preparation | Verified source/config/test artifacts, limitations and evidence |
