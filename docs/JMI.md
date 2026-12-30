# AJ-M02-S02L2 — Smart Interaction Center / JMI 0.1.0

Historical baseline. For the current live camera and AI implementation see [JMI-GESTURE.md](JMI-GESTURE.md).

Release: Aamako Jato 2.0.0-dev.18. Based on the exact S02L1 Voice ZIP.
Physical actuation remains disabled. All Jato commands require the active
unassigned simulated twin. Bound emulators cannot be started through JMI.

## Start and use

Run the established launcher from the v2.0 project directory:
`python tools/python/run_jato_twin.py` (JDK 21 or later and Python 3 required).

1. Choose **Operation & Simulation → Smart Interaction**. The target device ID
   and the existing synchronized digital twin are beside the JMI sidebar.
2. The application's Language menu changes the interface. Choose a separate
   command/speech language in JMI. The exact command phrases are always listed
   in Voice and Text. Use Text for Nepali, Hindi, Indonesian and Chinese until
   local speech engines for those languages are implemented.
3. Voice: Test microphone samples the default Java Sound recording input for
   three seconds and displays RMS level (not a calibrated dB meter). No file is
   saved and no command runs. Test speaker tone plays a short signal; click
   I heard the sound to confirm. Play sample speech uses a matching installed
   English/Japanese Windows desktop TTS voice. Test speech recognition without
   dispatch using Recognition test. Then explicitly click Listen for simulation
   control. The original phrases and safe routing thresholds are retained.
   The explicit language selection replaces the previous Auto recognizer mode.
4. Gesture: selecting the tab automatically opens a local camera test using
   the selected camera index, captures one frame and displays the preview.
   Change camera index and retry if needed. No frame is saved or transmitted.
   Gesture recognition and gesture-to-command mapping are not implemented.
   The GestureEngine interface is reserved for an offline future backend.
5. Text: type an exact listed phrase and click Send to simulation. The
   existing router rejects illegal state changes. No command is dispatched
   by the microphone or camera tests.
6. Changing targets, modalities, command language, leaving the workspace or
   closing the application ends the current test/listening session. This does
   not stop the existing simulated motor. Use the ordinary Stop simulation
   button. Never treat speech/gesture as a physical emergency stop.
7. The sidebar scrolls on smaller displays. The twin remains synchronized.

## Optional local dependencies

- Microphone/speaker tone: Java Sound default input/output (device support varies).
- Speech: Windows PowerShell 5.1 + System.Speech installed English or Japanese
  desktop speech recognizer. Matching desktop TTS voice optional. Voice engine
  status indicates platform support before activation; actual installed
  recognizer availability is checked when starting. The legacy S02L1 optional
  loopback remains in `voice/WindowsSpeech.ps1`.
- Camera: local Python with OpenCV. Explicitly install into a trusted Python
  environment if absent: `python -m pip install opencv-python`.
  Set `$env:JMI_PYTHON = (Get-Command python).Source` in PowerShell if necessary.
  Python executable is a configurable path, not bundled. The test times out
  after 12 seconds; the preview is a single resized frame, not live video.
  No external services are used at runtime.
- Shared non-sensitive preferences: `%USERPROFILE%\.jyaguchi\jmi\preferences.properties`
  by default, or a folder designated by JMI_HOME. Command language, camera index
  and previously successful device diagnostics are saved. Prior success is not
  evidence of current device availability. Interface language remains managed by
  each application. No recordings, camera images or command transcripts are saved
  to this preference file. Existing Jato event logging is retained.

## Reuse

See `jmi/JMI-API.md`; the JMI module is application-independent. Rebuild its
combined and component JARs with `python jmi/tools/python/build_jmi.py`.
The existing portable platform library (Deployment and SwingLanguages) is
retained and included with the independent framework distribution.

## Known limitations

Windows speech, actual microphones/speakers/cameras, live gesture recognition,
GPU/edge offload and physical operation were not tested in this Linux headless
environment. Six JMI languages and five command phrases are included; speech
recognition and synthesized speech are English/Japanese only, contingent on
installed resources. Existing Jato UI outside JMI retains the S02L1 language
coverage; remaining application-specific English labels are not all rewritten.
The interface is a Swing sidebar, not a new web UI.
