# AJ-M02-S02L3B — Aamako Jato 2.0.0-dev.21 / JMI 0.2.2

## Gesture refinement

In S02L3A the user reported Thumb Up above 65% without start. Inspection
and an end-to-end synthetic Swing test confirmed that START itself worked;
the original gate cleared all evidence after each sub-threshold sample.
The actual Windows camera sequence is not available, so the cause of the
user's particular failure remains unconfirmed.

S02L3B introduces a bounded same-category evidence window for the Smart
Interaction Center, not a new recognition model. Default Jato threshold
remains 65%; generic registry defaults remain 85 (gesture) and 80 (voice).
The library's old default GestureGate constructor continues strict scoring.

- Select an **unassigned simulated twin**, then Operation & Simulation →
  Smart Interaction → Gesture. Enable simulation commands is now above the
  preview. After arming, move the hand completely outside the camera until
  Ready (at least 400 ms of no-hand frames).
- Hold thumbs up, usually about 1–2 seconds depending on the stream.
  No manual Start click is required. The gate requires at least 850 ms
  spanning recent same-pose evidence, at least five qualifying frames,
  at least 75% qualifying frames, floor of mean score at or above the
  selected threshold, and a qualifying final frame.
- A brief dip of up to 8 points below the threshold for up to 250 ms is
  tolerated ONLY within the same mapped category. Low frames do not count
  as qualifying. Prolonged/deep dips, different category, multiple hands,
  unknown classification or invalid scores reset evidence. The evidence
  window is limited to 2.4 seconds and 128 samples. A gap exceeding 500 ms
  requires a new neutral release. Only a genuine no-hand observation can
  release the latch; MediaPipe's None category with landmarks is Unknown.
- The UI shows raw score, window mean, qualifying/total frames, arm state,
  hold progress, specific blocking stage and actual route result including
  the reason for rejection. After evaluation, hold remains latched until
  release. A command never reloads a completed batch via gesture.
- These numbers are initial engineered simulation settings, not measured
  calibrated error rates. Do not use them to control physical machinery.

## Voice recognition troubleshooting

Speaker output and speech input are independent. "Speak replies" is optional
and can be disabled while investigating. Choose English or Japanese and
the corresponding installed Windows desktop speech recognizer. Click Test
microphone and verify a changing level. Stop the test, click Start voice
control (simulation), wait for Listening, and say "Start grinding" or the
exact listed phrase in the selected language. Alternatively choose Test
speech only to verify recognition without movement. Stop that session to
switch to live control. Never press the manual Start button to enable voice.

The previous backend provided no feedback when System.Speech Recognize
returned null. JMI 0.2.2 reports NO_MATCH with the recognizer culture. It
does not send a command or speak an artificial reply; the last command
outcome stays visible. This does not distinguish silence from an unmatched
or rejected phrase, nor repair a missing microphone/recognizer. Successful
recognition continues to display the phrase and confidence. A recognized
score below the threshold is a separate rejection. A speaker test passing
alone is not evidence that recognition is available.

If no phrase is recognized, verify Windows recording input and privacy
permission, language Speech components, and installed desktop recognizers:
```powershell
Add-Type -AssemblyName System.Speech
[System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers() |
    Select-Object Name, Culture, Id
```
If READY does not appear or no English/Japanese recognizer is listed,
send the exact diagnostic. Use the text modality to independently verify
command routing. S02L3B does not switch recognizer, add speech languages,
download drivers, or send any audio to a network.

## Installation

Stage AJ-M02-S02L3B-Interaction.zip under the existing temp directory, verify
against the supplied SHA256SUMS, back up the previous repository and overlay
the release. Preserve .git, local configs, family recording, jmi/.venv and
jmi/models. No gesture backend rebuild is required unless it fails to load.
Run python tools/python/verify_baseline.py, then
python tools/python/run_jato_twin.py. All execution remains local simulation.
