# AJ-M02-S02L4E — smart gesture feedback and batch lifecycle notifications
Aamako Jato 2.0.0-dev.27 · JMI 0.3.4 · 2026-12-28

## Regression results (Linux Java 21 / Python 3.12)
| Suite | Passed |
|---|---:|
| AJ-M00/M01 baseline | 15/15 |
| JMI core, gesture and UI | 89/89 |
| Remote JMI protocol | 31/31 |
| Remote multimodal | 31/31 |
| Voice/gesture feedback and plan policy | 24/24 |
| Python gesture result contract | 9/9 |
| Local actual application interaction | 49/49 |
| Remote actual application adapter | 20/20 |
| Simulator/UI | 67/67 |
| Fleet, PCM and batch notifications | 234/234 |
| Total counted checks | 569/569 |

Independent JMI source/JAR regression: 184/184 (included once in
total). Component and combined JARs from standalone and embedded builds match
byte-for-byte. Java compilation, language/media and portable profiles also passed.

## Behaviour verified
Stable gesture approval reserves the selected twin without moving. Headless
Swing fixture verifies countdown text, hand-release instruction, no actuation
before deadline, and actual start with hand lowered and camera still sending
neutral frames. Observed recognition/reservation-to-dispatch-return time:
2533 ms in one local scripted frame fixture (configured 2500 ms, NOT an
on-device measurement). Cancel pose, visible cancel button, camera loss,
manual STOP, disarming and interaction mode change cancel a pending start;
gesture RESUME uses the same delay. Approved running STOP has no countdown.
S02L4D voice speech-completion sequencing and gesture/voice/remote regression
remain covered.

JatoBinding emits distinct GRAIN_DEPLETED and BATCH_COMPLETED events once per
batch. Tests verified collection mass and activity duration, identity, repeated
batches, no false notification on empty idle or stopped unfinished batch.
Headless Swing verifies persistent twin and fleet text notices on depletion,
completion, navigation and reload. All values are synthetic.

## Baseline / limitations
Exact S02L4D host archive:
29e85cbaa6ca7c9d630d9e36718f06189bb96c14921b0bec02e3ae7eba9f08ad
Exact JMI 0.3.3 archive:
1e828bff5e445c03ae6b59037ca1f5230c6fc6df63da098d17e5efebe4692aed
Overlay installer verifies baseline and payload hashes, backs up modified
paths; no native PowerShell installer execution in this environment.
New non-modal Swing popup is implemented for visible graphical sessions;
headless regression exercises its shared countdown/cancel logic and pinned
card, not native window presentation. User must verify popup size/placement,
actual camera recognition/frame continuity and timing on Windows. Gesture
acknowledgement and batch notifications are text-only: no new TTS or audio
interference. Native S02L4D spoken voice control was confirmed by user before
this upgrade. Remote protocol v3 and remote invocation timing unchanged.
No production physical motion, hardware safety, mMTC scale or network
deployment verified. Live actuation remains disabled.
