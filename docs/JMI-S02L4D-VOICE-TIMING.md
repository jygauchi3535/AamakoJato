# AJ-M02-S02L4D — local voice action sequencing and grinding acoustics

Aamako Jato 2.0.0-dev.26 / JMI 0.3.3
Baseline: AJ-M02-S02L4C / dev.25

## Reproduction and correction

S02L4C dispatched an authorized local voice command from HEARD before sending
its spoken response. The native bridge then generated SPEAKING and SPOKEN.
Therefore START could advance the model while acknowledgement played. Grinding
PCM could mask speech. User confirmed Japanese speech recognition works.

S02L4D:
- START, RESUME, RESTART: preview eligibility and reserve the current simulated
  twin. Acknowledge upcoming action, leave motion unchanged, commit only on
  native SPEAKING followed by SPOKEN. Revalidate the selected twin, reservation,
  mode and command policy. Never start if TTS is unavailable/fails or capture
  ends; cancel if reply completion is missing or the 20 s watchdog expires.
- STOP: execute immediately on authorized final recognition; mute synthetic
  grinding during reply. Virtual deceleration proceeds naturally.
- STATUS: current state snapshot, mute while reply plays, then restore audio.
- A manual STOP while a start is pending cancels the reservation; changing
  target, leaving Smart Interaction, changing binding/recipe or manual reload
  also prevents stale execution. Stop listening cancels the pending operation.
- Without Speak replies selected, commands use immediate execution; text and
  gesture commands, remote v3 commands and existing confidence thresholds are
  unchanged. The local native recognizer cannot hear commands while synthesizing
  speech. Use Stop simulation or Stop test/listening to cancel a pending start.
  Real machinery requires independent physical stop/interlocks; none connected.
- Voice timing goes to Fleet & Devices > Events, using monotonic milliseconds
  measured since final recognition, not speech onset or audio-driver exit.
  Example order: RECOGNIZED, ACTION_PENDING, SPEECH_STARTED,
  SPEECH_COMPLETED, ACTION_DISPATCHED. STOP's ACTION_DISPATCHED comes before
  SPEECH_STARTED. No generated raw voice recording is stored.

## Sound model

Replace sparse resonant ticks with continuous, overlapping low/mid/high
friction bands, stone rotation/contact sweep, subtle motor hum and a continuous
grain bed dependent on RPM, grain loading and fineness. Corn has a low,
dense crushing texture; rice has a brighter abrasive rasp. These are
deterministic procedural sound effects, not recorded or measured stone-grinder
acoustics. The preview tool permits material A/B comparison. Mixer silences
synthetic grinder PCM during replies and flushes queued output best-effort;
OS/hardware latency and other sound sources may still affect audibility.

## Windows acceptance

1. Close the app, install the release using tools/powershell/Install-S02L4D.ps1
   from a staged archive. It verifies S02L4C hashes and backs up touched paths.
2. Run python tools/python/verify_baseline.py and python tools/python/run_jato_twin.py
   --verify-only; launch without --verify-only.
3. Select Smart Interaction > Local > Japanese; enable Speak replies, load
   grain, start simulation voice control, say 運転開始. Verify visible phrase,
   pending action, motion stationary until acknowledgement ends, then STARTING.
4. Say 状態確認 while grinding and verify synthetic grinder muted while speaking,
   restored afterwards. Say 運転停止; verify immediate STOPPING and clear reply.
5. Say 運転再開; verify delay. While acknowledgement plays press Stop simulation
   or Stop test / listening; confirm no delayed start. Confirm new batch
   (もう一度) only when prior batch complete.
6. Open Acoustics; audition Rice and Corn at identical volume and load; judge
   stone-like friction, relative texture, and no baking/popcorn effect.
7. Share the Events timing lines and your subjective audio observations.
   Native Japanese response was verified by user in S02L4C, but S02L4D live
   timing, actual Windows audio routing/quality and installer are unverified here.
