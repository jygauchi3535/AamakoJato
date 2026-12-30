# AJ-M02-S02L4C / responsive voice
Aamako Jato 2.0.0-dev.25 · JMI 0.3.2 · 2026-12-28

## Regression (Linux Java 21/Python 3.12)
| Suite | Passed |
|---|---:|
| AJ-M00/M01 baseline | 15/15 |
| Existing JMI | 89/89 |
| Remote protocol | 31/31 |
| Remote multimodal | 31/31 |
| New voice feedback and pipe fixture | 16/16 |
| Python gesture contract | 9/9 |
| Local application multimodal | 23/23 |
| Remote actual Jato adapter | 20/20 |
| Simulator/UI | 67/67 |
| Fleet/UI | 213/213 |
| Total | 514/514 |

Independent JMI build: 176/176, not counted twice. All combined and
component JARs match the embedded build byte-for-byte.
Headless rendered conversation card at 340 px width inspected.
The tests verify final phrase/confidence display, precise visible
START and STOP responses returned to the recognizer pipe, preservation
of the reply through no-match, rejection of wrong phrase or empty grain
with truthful feedback, Japanese STOP and response over actual loopback
TCP, already-running refusal, bounded wire reply, diagnostic-only
SPEAKING/SPOKEN/TTS_ERROR events, text-only fallback and test-mode safety.
All old local, remote, gesture, simulation, design and fleet tests retained.
The new protocol v3 reply field requires matching v0.3.2 client and host.
Physical actuation disabled.

## Baseline
Exact S02L4B archive SHA256:
0479f9bdf088e444a0c778cacbc614ef12f945251ae4ae8451596601f465c6ea
Independent JMI 0.3.1 archive SHA256:
29b7e101567af2858394a8bab6289b15fceaca5a5f31683fad26b3768fdcfcb4

## Limitations
Native Windows PowerShell System.Speech, output-device routing, speech
recognition in a live room, actual audible playback, simultaneous
simulation sound, real Windows interactive GUI, and installer execution
were not tested here. Tests simulate recognizer and TTS events and
exercise the actual Java command/outcome logic and subprocess pipe.
Playback completed means the speech synthesis API reported completion;
it cannot guarantee the user physically heard output. Desktop voice
availability must be checked on the user PC. No physical hardware, raw
speech streaming, real network across sites, or mMTC scaling verified.
