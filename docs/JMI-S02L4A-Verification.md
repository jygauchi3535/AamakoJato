# AJ-M02-S02L4A — Distributed interaction foundation

Aamako Jato 2.0.0-dev.23 · JMI 0.3.0 · 2026-12-27

| Suite | Passed |
|---|---:|
| Baseline | 15/15 |
| Existing JMI | 89/89 |
| New remote JMI | 31/31 |
| Python gesture contract | 9/9 |
| Existing multimodal integration | 18/18 |
| Remote Jato integration | 10/10 |
| Simulator | 67/67 |
| Fleet/UI | 213/213 |
| Total | 452/452 |

New regression checks cover real loopback TCP PING and text dispatch, exact target and registered phrase validation, independent 256-bit session keys, unknown operations, Unicode transport, malformed/oversized/incomplete wire frames, request freshness, replay rejection, 30-minute expiry, target policy, queued command revocation, local binding, receiver lifecycle and actual Jato adapter Start/Stop without manual Start. Bound emulated endpoints cannot authorize a remote session. Existing local interaction regressions remain unchanged.

Independent JMI 0.3.0 build passed 129/129 (89 Java existing + 31 Java remote + 9 Python). Component/combined JARs are byte-identical to the JMI build in the application.

Limitations: tests on Linux with local TCP and headless Swing. The actual home-to-lab path, SSH tunnel, Windows GUI and native System.Speech, home microphone/camera and physical devices were not tested. Home client supports local microphone/camera diagnostics, but **remote voice and gesture commands and remote media streaming are not implemented in this milestone**. A separate authorized encrypted network path is required (Chrome Remote Desktop does not carry the JMI application protocol). The JMI protocol is not independently encrypted and binds exclusively to localhost. No physical actuation is enabled.
