# Architecture baseline

## Layers (working design, to refine at AJ-M02)

| Layer | Responsibility |
|---|---|
| L1 Physical | Grinder, grain, motor, physical sensing |
| L2 Electrical | Driver, relay, wiring, protection, transducers |
| L3 Embedded | Acquisition, control state machine, watchdog, fail-safe handling |
| L4 Communication | Authenticated commands, telemetry, bounded timeouts, secure local API |
| L5 Services/intelligence | JatoCore, local device manager, automation, analytics, JatoTwin state/synchronization |
| L6 Human interaction | Standalone UI, JatoTwin visual, JatoVoice; preview and confirm commands |
| L7 OTO provisioning | Optional Jyaguchi-Next service registration, discovery, verified executable object delivery |

L7 is not in the time-critical physical control loop. The existing Gateway/Connector/Reggie/Universal Browser integration must be verified against the actual v3.0 interfaces. Java for core and Swing UI, Python for local voice/analytics and Arduino C++ for embedded firmware are working selections. Keep the interface independent of the particular board and transport.

## Twin modes

- LIVE: reported state is authoritative for visualization; requested state is separate. Commands have IDs, freshness limits, validation, authorization and explicit results. Reconnection reconciles reported state; no implicit replay of stale start requests.
- SIMULATION: simulated backend only, no live device connection, clear mode indication. Do not represent synthetic results as measured telemetry.
- REPLAY: recorded telemetry only; read-only, no actuation.
- UNKNOWN/STALE/OFFLINE must be distinct from STOPPED. Display last update and data provenance. Never infer actual rotation merely from requested or relay state.
- Emergency stop, guards, independent electrical protection and embedded stop policy are not implemented by JatoTwin and must not depend on the dashboard, Internet or voice recognition.
- Initial live command contract is a design draft: device identity, command ID, intent, requested timestamp, expiry, scoped authorization, acceptance/rejection and confirmed physical state from measured telemetry. It is not a live endpoint specification.

## mMTC experiments (targets)
Use one physical Jato plus additional sensor/IoT nodes (approximately ten ESP32 boards planned). Separate actual measured hardware results from emulated device loads. Target 100, 1,000, 10,000 and, if infrastructure allows, 100,000 virtual nodes. Evaluate discovery/registration success and latency, object delivery and cache reuse, telemetry throughput, bytes transferred, synchronization staleness, recovery, CPU/RAM and per-device overhead. Compare equivalent workloads with a conventional preinstalled control client and MQTT/REST-based management, including fair baseline caching. No claim of IMT-2020 radio density or cellular conformance based on local Wi-Fi or host emulation.

## Integration boundaries
IoOT/JUMR/JCO are named integration points; do not invent their protocols or APIs. Confirm against existing Jyaguchi-Next design before AJ-M10. Use portable configuration and authenticated device bindings. No deployed application receives unrestricted physical control privileges.
