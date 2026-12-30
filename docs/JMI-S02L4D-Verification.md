# AJ-M02-S02L4D — voice-action synchronization and grinding acoustics
Aamako Jato 2.0.0-dev.26 · JMI 0.3.3 · 2026-12-28

## Regression results (Linux Java 21 / Python 3.12)
| Suite | Passed |
|---|---:|
| AJ-M00/M01 baseline (structure/configuration) | 15/15 |
| JMI core, gesture, headless UI | 89/89 |
| Remote protocol | 31/31 |
| Remote multimodal | 31/31 |
| Voice feedback and service preparation | 20/20 |
| Python gesture result contract | 9/9 |
| Actual local application multimodal | 38/38 |
| Remote actual application adapter | 20/20 |
| Simulator / Swing | 67/67 |
| Fleet, acoustic PCM and UI | 221/221 |
| Total counted checks | 541/541 |

Independent JMI source and combined-JAR regression: 180/180 (included once
in the total). Host and standalone component/combined JARs verified identical.
Language, media, portable profiles and Java compilation also passed.

## Confirmed source order and new test evidence
S02L4C acted first and then produced its response. S02L4D verifies final
recognition at 65% stays IDLE during synthetic SPEAKING; actual JatoSimulator
START occurs after ordered SPOKEN; trace reports playback completion before
dispatch completion. STOPPING occurs before speech starts. Verify the PCM gate
persists across signal updates and releases at completion. Manual STOP,
missing playback confirmation, TTS failure, unavailable speaker and
cancelled capture prevent pending start; late completion cannot start it.
Japanese START preview, paused RESUME and completed-batch RESTART are
non-actuating before commit. Existing gesture and remote workflows regress.

Continuous synthetic rice/corn friction is verified across 100 ms windows;
crest factor below 5 and relative sample-difference energy (rice > corn)
provide objective PCM proxies, NOT proof of perceived or measured realism.
The Acoustics material audition provides an A/B listening test.

## Baseline and boundaries
Exact S02L4C archive SHA-256:
1f8cab1db1f19418d42a58a39cb8aebf4f927fbfada879868f3e37f4cc801a85
Exact JMI 0.3.2 archive SHA-256:
e3cf5bc21e689ff8361fa74c667d66553bd7c6ef74c46c0e2f41385fcc31051d
Installer checks every modified file against the delivered S02L4C hashes;
unchanged original archive files are byte-identical. Native installer has
not been executed on Windows in this environment.

User verified Japanese recognition in S02L4C. S02L4D ordering is verified
with scripted recognizer and TTS events; live Windows TTS, sound device
latency, audible output and subjective sound realism are not tested here.
SPOKEN means System.Speech reported completion, not that physical output was
independently measured. Event timing is measured since final recognition
at the Java UI boundary. The existing local microphone pauses during TTS;
a manual stop/cancel remains required. Synthetic grinder audio alone is muted;
other audio sources are unaffected. Remote protocol v3 and remote timing remain
unchanged. Physical actuation disabled. No hardware or mMTC validation.
