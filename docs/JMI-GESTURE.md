# AJ-M02-S02L3 / JMI v0.2.0 — Live camera and local AI hand gestures

This release upgrades the one-frame S02L2 preview to a continuous local
camera and MediaPipe Gesture Recognizer pipeline. Java retains all simulation
and authorization logic. The shared Python process captures camera frames,
runs the official trained MediaPipe gesture task with CPU inference, overlays
hand landmarks and sends a bounded JPEG plus category, confidence and measured
FPS to Java using local process pipes. No frames are saved, uploaded or streamed
over a network. The 320x180 preview is letterboxed to preserve the aspect ratio.

## Windows: install the local backend once

From the installed Aamako Jato v2.0 directory:
```powershell
python .\jmi\tools\python\setup_gesture.py
```
Use Python 3.12 (3.10 or 3.11 also accepted). The explicit setup creates
jmi/.venv, installs pinned MediaPipe/OpenCV and NumPy 1.x dependencies,
downloads the Google gesture_recognizer.task model (version 1) to jmi/models,
and runs three actual model inference calls on a blank frame. It reports the
model SHA-256, not an independently authenticated reference hash. Internet
access is needed only for this one-time step. The model and wheels are not
bundled. If JMI_PYTHON is set to another interpreter, remove it for this
session or point it to jmi/.venv/Scripts/python.exe. Optional model override:
JMI_GESTURE_MODEL. Normal launch automatically uses the project-relative venv.
If the model fails to load, preview stays available with AI disabled.

Official API: https://developers.google.com/edge/mediapipe/solutions/vision/gesture_recognizer
Model download: https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/1/gesture_recognizer.task

## Operation

1. Start via python tools/python/run_jato_twin.py.
2. Operation & Simulation → Smart Interaction → Gesture. Camera 0 opens
   automatically, continuous frames and FPS appear. Click Stop device test /
   listening to release the camera. Choose another camera index and retry if
   necessary. Camera numbers are not OS device names.
3. Check that AI hand recognition active and FPS are displayed. Show one
   hand clearly. Landmark overlays and category/confidence should update.
   Multiple hands or unclear detections never trigger commands.
4. Initially the checkbox Enable simulation commands is OFF. All gesture
   recognition is test-only. Verify the recognized categories first.
5. Select the intended unassigned simulation, enable commands, lower your
   hand for at least 400 ms, then hold the chosen gesture for about a second.
   The gate requires at least five samples, 850 ms sustained duration and 85%
   score; a frame gap above 500 ms resets it. After dispatch, lower your hand
   again to release the latch. Held poses do not repeat.
6. To disarm, uncheck Enable simulation commands, change modality/target,
   leave Smart Interaction, close the window or stop the stream. Stream loss
   disarms and clears the preview. Existing virtual grinding is not stopped
   automatically. Use the ordinary dashboard Stop control when desired.

| Hand pose | Jato simulation action |
|---|---|
| Thumb up | Start |
| Open palm | Stop |
| Closed fist | Stop/pause (existing STOP state) |
| Victory (V sign) | Resume a paused batch |
| Index finger pointing up | Check status |
| Other poses | Display only, no command |

No gesture can reload a completed batch, operate a bound endpoint, or control
physical hardware. Never use vision recognition as a physical safety stop.
Actual accuracy depends on lighting, camera, distance, occlusion and device.

## Reuse and limitations

The shared GestureStream interface, MediaPipeStream transport, GestureGate
and CommandRegistry.registerGesture APIs are application-independent. Each
service chooses mappings and authorizes the target itself. Hand gestures use
a pretrained AI classifier; they are not invented rule-only detections.
Head nods, swipes, two-hand commands and full body gesture recognition remain
future work. Runtime AI is CPU-based. Voice and text behavior is retained.
No real camera or MediaPipe dependency was available in the Linux validation
environment: actual Windows camera, model retrieval, model inference, and
recognition accuracy must be verified by the setup script and user testing.
