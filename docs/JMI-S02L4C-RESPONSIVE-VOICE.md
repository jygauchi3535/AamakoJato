# AJ-M02-S02L4C — responsive voice interaction
Aamako Jato 2.0.0-dev.25 | Jyaguchi-JMI 0.3.2 | 2026-12-28

## What's new
The JMI conversation card remains pinned above scrollable controls. It keeps
the latest final phrase and confidence separate from the system response,
including during subsequent silence, microphone events and partial recognition.
The same card is used in Remote voice & gesture. The local and remote spoken
reply checkbox is enabled by default. Windows System.Speech speaks the
application's actual response in the selected supported language (English or
Japanese). The recognition input is detached during synthesis; it is
reattached after synthesis returns. Speaker readiness, speaking, playback
completion, failure (text-only fallback) are separate from recognition and
command outcome. Playback completion indicates the synthesis API returned,
not that an audible sound was physically heard.

JMI protocol version 3 adds a separate, bounded service response field to the
authenticated remote result (voice, gesture, text). It is not compatible with
v2; both remote sides need v0.3.2. Registry, authorization, confidence, gesture
hold/release, target pinning, replay/time limits, and simulation policy remain.
The response is service-owned, not fabricated on the client. In an uncertain
network case the client reports uncertainty and exits voice capture before
accepting another command; check the host state before any retry.
No recorded/raw audio or images travel across the network. Native voice
rendering occurs on the PC running the recognizer.

## Example exchanges
- Start grinding → "Understood. I am starting the simulated stone grinder now."
- Stop grinding → "Understood. I am stopping the simulated stone grinder now."
- Resume grinding → "I am resuming the simulated stone grinder."
- Check status → the actual snapshot's remaining mass and RPM.
- Empty batch → "I cannot start. Please reload the grain first."
- Already running → "The simulated grinder is already running."
- New batch before completion → truthful rejection.
- Low confidence / mismatched exact phrase → no dispatch, repeat guidance.
- Test recognition → no dispatch, test-only response.
- No match / tentative phrase → visible diagnostic, no success response,
  no false dispatch, no repeated spoken prompts on silence.

Commands are applied (or rejected) first and the reply describes the confirmed
result. These are simulated operations, not physical actuation.

## Upgrade from S02L4B
Close both apps. Download the host ZIP to
E:\projects\research\dev\Aamako-Jato\temp, not v2.0\temp.
From PowerShell in E:\projects\research\dev\Aamako-Jato\v2.0:
```powershell
$root = (Get-Location).Path
$temp = (Resolve-Path ..\temp).Path
$zip = Join-Path $temp 'AJ-M02-S02L4C-Interaction.zip'
if (!(Test-Path -LiteralPath $zip)) { throw "ZIP not found: $zip" }
$stage = Join-Path $temp ('S02L4C-' + (Get-Date -Format yyyyMMddHHmmss))
Expand-Archive -LiteralPath $zip -DestinationPath $stage -ErrorAction Stop
& (Join-Path $stage 'Aamako-Jato-v2.0\tools\powershell\Install-S02L4C.ps1') -ProjectRoot $root
python .\tools\python\verify_baseline.py
python .\tools\python\run_jato_twin.py
```
The installer requires unchanged S02L4B hashes for replaced files. It creates
backups, only updates paths in its manifest, and aborts on a mismatch. It is
not run on real Windows in the cloud. Follow institutional PS policy.
Independent remote client: extract Jyaguchi-JMI-0.3.2.zip on the client,
then run `python .\tools\python\run_remote_client.py`. If using host
project root launcher, simply run that command from v2.0.

## Local acceptance procedure
1. In Voice, select Local and Voice. Select English (or Japanese) and an
   unassigned simulated twin. Keep Spoken replies enabled.
2. First choose the speaker sample test to confirm playback on the Windows
   default audio output. If unavailable, check installed System.Speech desktop
   voice and Windows audio routing. Optional: disable synthetic grinder sound
   using Enable sound while verifying the microphone and spoken replies.
3. Start voice control (simulation), not recognition test. Say Start grinding.
   The pinned YOU SAID card shows the exact recognized phrase and confidence.
   SYSTEM RESPONSE shows the actual natural-language outcome; audio indicator
   changes from reply ready to speaking and playback completed if available.
4. Say Stop grinding after listening resumes. Confirm STOPPING. Check status.
5. Test empty batch and low confidence; no success is falsely announced.
6. For remote, start an authorized host session and test on loopback first.
   In remote dialog leave Speak system replies on this PC checked. Approved
   encrypted tunnel required for actual home-lab communication (L4B guide).
   Check both the remote client's spoken response and host simulator state.

Do not use these confidence or speech controls to drive real motors. Hardware
actuation is disabled by design. Windows live TTS, audio routing, speech engine
and camera behavior require validation on actual target PCs. Automated tests use
deterministic voice subprocess fixtures and headless Swing.
