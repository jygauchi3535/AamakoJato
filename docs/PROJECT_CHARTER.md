# AJ-M00 — Project charter

Date: 2026-12-25 | Baseline: v2.0 design draft 1 | Status: working baseline.

## Confirmed decisions

- Parent: Jyaguchi-Next v3.0. Research focus: Object Transfer-Oriented (OTO) architecture supporting mMTC at application and service layers.
- Aamako Jato is the first intended physical OTO-CPS reference implementation. Build and verify the independent standalone CPS before integrating the service provider.
- Preserve the original mechanical grinder, DC motor, driver and relay where inspection supports safe reuse.
- Introduce JatoTwin: synchronized digital representation, bidirectional requests/telemetry, functional 2D visualization, isolated simulation and historical replay. 3D is optional.
- Local-first, self-hosted and offline-capable. No Blynk, IFTTT, Google Assistant dependency, hosted speech recognition API or mandatory commercial SaaS.
- Local multilingual JatoVoice: Nepali, Japanese, English; evaluate offline speech recognition and noise robustness. Models are candidates until benchmarked.
- JatoCore owns application-level service logic; embedded control owns timely local decisions. Independent physical protection and local interlocks are required.
- Reuse existing lab workstations; dedicated edge computer is conditional on procurement and suitability. Focus sensors and nodes on scalable heterogeneous management; AE sensors deferred.
- Initial budget JPY 100,000; additional JPY 20,000–30,000 proposed for transportability. These are ceilings/planning allocations, not quotations.
- Transportable platform and detachable electronics. Do not operate on an unverified wheeled base.
- Integrate IoOT, IoT, JUMR and JCO in Phase II. Exact interfaces/definitions and compatibility need confirmation from Jyaguchi-Next sources.
- No hard-coded host paths or secrets. Central settings, portable root resolution, reusable scripts, local Git, documented milestones, PASS/FAIL logs, reproducible experiments and preserved legacy baseline.

## Research question
Can verified on-demand delivery and reuse of device-management application objects, alongside scalable device/twin registration and synchronization, improve deployment effort and management efficiency under massive heterogeneous device workloads?

OTO is not a substitute for telemetry protocols, nor a claim of cellular radio-access conformance. The physical prototype is evidence of feasibility, not evidence of massive-scale performance. Validate both independently.
