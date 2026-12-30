# AJ-M02-S02L4B / JMI 0.3.1 — remote voice and gesture
Aamako Jato 2.0.0-dev.24 | 2026-12-28 | Simulation only

This release supersedes S02L4A. Both sides require the updated version (wire v2).
The independent JMI client obtains a language-specific authenticated command
profile from the host; no Jato-specific application source is required on the
home PC. English/Japanese Windows System.Speech is supported, as before; other
locales support text and gesture only. All frames and audio stay on the client.
Only normalized command evidence, modality, confidence, target, timestamp,
request UUID and session credential cross the tunnel. The host still owns exact
command mapping, its confidence limits, authorization, and simulator state.
Confidence and gesture timing are client-supplied claims, not attestation;
a credential holder can construct requests. This is not a safety-rated system.

## Install (Windows PowerShell 5.1)
1. Close both applications. Save the release ZIP in the project's temp folder.
2. Check SHA-256 against S02L4B-SHA256SUMS.txt.
3. From the **actual project root** containing config/project.json, extract to
   a fresh temp staging directory, then run the included installer:
   ```powershell
   $root = (Get-Location).Path
   $stage = Join-Path $root ('temp\S02L4B-' + (Get-Date -Format yyyyMMddHHmmss))
   Expand-Archive -LiteralPath .\temp\AJ-M02-S02L4B-Interaction.zip -DestinationPath $stage
   & (Join-Path $stage 'Aamako-Jato-v2.0\tools\powershell\Install-S02L4B.ps1') -ProjectRoot $root
   python .\tools\python\verify_baseline.py
   python .\tools\python\run_jato_twin.py --verify-only
   python .\tools\python\run_jato_twin.py
   ```
   If restricted, follow your institution's PowerShell policy; do not globally
   disable execution policy. Installer requires exact unchanged S02L4A bytes
   for replaced paths, backs up only updated files, and preserves unrelated
   files, .git, private local config, .venv and models. Fresh installation:
   extract the complete archive to a new root and run the verification commands.
   On a baseline mismatch, stop and provide the filename/hash; don't overwrite
   local work. The installer was not executed on Windows in this environment.

## Lab host
1. Choose an unassigned simulation with grain loaded. In Voice, select
   Remote receiver.
2. Check Allow remote voice and gesture (simulation only), then Start remote session.
   Permission is locked for the session. Copy the shown target, port and key
   privately. Leave this tab open. Switching target, binding or leaving the tab
   revokes the session. The host listener remains IPv4 loopback only.
3. For a same-PC test, open a separate PowerShell **in project root**:
   ```powershell
   python .\tools\python\run_remote_client.py
   ```
   The previously missing root launcher now delegates to the reusable JMI module.
4. For the independent home PC, extract Jyaguchi-JMI-0.3.1.zip separately.
   For camera inference, run once on the computer with the webcam:
   ```powershell
   python .\tools\python\setup_gesture.py
   python .\tools\python\run_remote_client.py
   ```
   If using the root Jato checkout instead, camera setup is
   `python .\jmi\tools\python\setup_gesture.py`. The model/dependencies
   need Python 3.10–3.12; installation needs permitted Internet access.
   Do not open a public port. Use a separately approved encrypted tunnel as
   described in JMI-S02L4A-REMOTE.md. Chrome Remote Desktop alone does not
   transport this application's connection. If no approved path exists, test
   with both apps on the same computer first.

## Acceptance tests
- Paste receiver target, port and fresh key into client. Test connection.
- Send text Check status; check host. Select English or Japanese, then Open
  remote voice & gesture. Verify catalog and thresholds.
- Test recognition (no commands); say Start grinding or 運転開始. Confirm
  recognition and confidence, and that the simulation does not start.
- Stop capture, then Listen and send. Say the exact phrase. Host should accept
  and transition to STARTING. Say Stop grinding or 運転停止 and confirm STOPPING.
  Microphone diagnostics are local; no audio is transmitted.
- Stop voice capture. Start local camera and confirm AI ready. Preview only
  cannot send. Check Arm ONE remote gesture, lower hand until READY, hold
  Thumb_Up for at least 850 ms and stable confidence above host threshold;
  after one command the camera stops and you must restart it to perform another.
  Open_Palm or Closed_Fist stops; Victory resumes paused batch; Pointing_Up
  queries status. Confirm remote outcome, host state, and no repeated command.
- Low confidence, wrong target, missing authorization and replay are rejected.
  If no confirmed reply, inspect host state before retrying. Stop capture
  prevents further new client commands but cannot recall an in-flight request;
  revoke host session to deny subsequent dispatch.
- Revoking the session rejects later requests. No physical actuation enabled.

## Bounds and limitations
Wire version 2 is intentionally incompatible with 0.3.0. Existing 256-bit
bearer-session, freshness, replay and policy checks remain, profile response is
bounded, and only one capture operation is in flight in the dialog. Remote
gesture evidence uses the existing smoothed temporal gate and one-shot arming;
host checks mapping and confidence but cannot independently verify a physical
gesture. No remote streaming or automatic retry. Native Windows speech,
camera, actual network connectivity, and user-facing responsiveness require
target-PC testing. No new speech language or classifier model was introduced.
