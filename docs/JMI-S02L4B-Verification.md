# AJ-M02-S02L4B — remote multimodal interaction
Aamako Jato 2.0.0-dev.24 · Jyaguchi-JMI 0.3.1 · 2026-12-28

## Verified results (Linux, Java 21 and Python 3.12)
| Suite | Passed |
|---|---:|
| AJ-M00/M01 baseline | 15/15 |
| Existing JMI Java | 89/89 |
| Existing remote Java | 31/31 |
| New remote multimodal Java | 31/31 |
| Python gesture contract | 9/9 |
| Existing Jato local multimodal integration | 18/18 |
| Remote Jato integration | 15/15 |
| Simulator/UI | 67/67 |
| Fleet/UI | 213/213 |
| Total | 488/488 |

Independent JMI 0.3.1 build: 160/160 (not counted twice). Combined and
component JARs were byte-identical across the two builds.

Actual loopback TCP tests exercise receiver authorization, final speech
filtering, dynamic host command catalog and localized grammar, explicit
gesture arming, fresh neutral release and sustained gesture, one-shot
dispatch, rejection of low confidence, unknown mappings and exact-target
mismatch, and replay protection. A real application simulation START
was accepted via remote VOICE at 66%; remote GESTURE Open_Palm STOP at
66% changed it to STOPPING. Local voice/gesture and text regressions
retained. Existing safety and revocation checks passed. All physical
actuation configuration remains disabled.

## Baseline and decisions
Exact original L4A application ZIP SHA-256:
038de37014e97327e64d2c3f2ca1a072d1ba3654087bfd3144e0040b794be490
Exact original JMI 0.3.0 ZIP SHA-256:
3da43cfb31a6e23658e4c6a600399d0f06b29af26295a86cbacd24318f787733

L4B combines the earlier planned remote voice and remote gesture phases;
host opt-in and single-action gesture arming were selected for this
simulation iteration. Wire version bumped to 2; update both sides together.
Existing Jato catalog is downloaded per language, not hard-coded in JMI.
Host confidence is checked independently; client claims are not attested.

## Not verified
Windows native System.Speech and microphone/camera, recognition accuracy,
interactive Windows GUI, actual home/lab connectivity, SSH tunnel, PowerShell
installer execution and real hardware are not tested. No spoken remote
reply audio or media streaming; only command/feedback messages. Speech still
English/Japanese on Windows; no new native language or classifier. The host
and client run against a simulation-only policy. No safety certification
or mMTC scalability claim. Historical firmware bytes were not supplied.
