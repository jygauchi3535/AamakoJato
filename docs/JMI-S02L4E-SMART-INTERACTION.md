# AJ-M02-S02L4E — Smart interaction and lifecycle notifications

Aamako Jato 2.0.0-dev.27 / JMI 0.3.4.
Baseline S02L4D 2.0.0-dev.26. User-confirmed Japanese speech acknowledgement
finishes before simulation start in S02L4D. No physical actuation.

## Gesture acceptance

- Arm local camera gesture control for the selected unassigned virtual twin.
  Existing confidence threshold and stable 850 ms evidence gate remain.
- Thumb-up START or Victory RESUME prepare a non-actuating reservation.
  The UI acknowledges recognition, tells the user they can lower their hand,
  and displays a non-modal popup with a 2.5-second monotonic countdown.
  The delay is measured from approval/preparation, NOT first frame appearance.
  Lowering the hand does not cancel. Camera must remain active and AI-ready.
- Cancel button (popup or pinned card), close popup, open-palm or closed-fist
  cancel pose, manual STOP, disarm, leaving interaction, target/recipe/binding
  change, or a camera frame gap over 500 ms cancels the pending start. A
  configured cancel pose at confidence threshold withdraws the pending request
  without needing a second full hold. An approved STOP for a running grinder
  follows the existing gate and dispatches immediately, without a countdown.
- At deadline, recheck active job, pinned target, arm, camera freshness and
  service reservation. Dispatch once; current pose need not be held.
- Text acknowledgement is intentional; it works without Windows TTS and never
  interferes with S02L4D voice playback. Gesture notifications use UI language.
  Remote gestures and remote voice retain existing semantics. 
- Fleet & Devices > Events logs recognition, cancellation or action dispatch
  with elapsed monotonic milliseconds from the local pending reservation.

## Batch notifications

The simulation has separate states COMPLETING (hopper empty, collection and/or
slowdown ongoing) and COMPLETED (finite simulated batch finished). JatoBinding
emits exactly one GRAIN_DEPLETED and one BATCH_COMPLETED per successful batch
as state transitions occur; identifies device, backend mode, batch ID, input
mass, collected mass and active seconds. No batch-complete event for zero grain
at initial idle or paused unfinished work. New batch/reload clears displayed
notice and creates a new batch ID. A per-twin notice and latest fleet-wide
banner remain visible through navigation; Events keeps the bounded local
history. No repetitive popups across background virtual twins, no automatic
reload or uncommanded movement. Batch notifications are text-only in this
release and do not share/interrupt native speech.

## Windows acceptance

1. Close the old console and install using staged Install-S02L4E.ps1.
2. Run verify_baseline.py, run_jato_twin.py --verify-only; launch normally.
3. Smart Interaction > Local > Gesture; arm. Show neutral then thumbs-up.
   Once recognized, popup should appear with a large countdown and hand-release
   instruction. Lower hand, keep camera on: no rotation during countdown; start
   only after approximately 2.5 s. Close/cancel popup on an additional attempt;
   confirm no start. Repeat cancel with open palm or manual STOP, and test
   disarm/camera disable during countdown.
4. While running, neutral then sustained open palm STOP; no countdown.
   Victory RESUME uses the same 2.5 s countdown.
5. Reload a small grain amount (e.g. 0.1 kg), start, wait for depletion and
   completed batch. Verify the two distinct notices and event log entries,
   collected kg and active time; do not confuse empty hopper with finished
   collection. Reload: previous notice must clear.
6. Confirm Japanese voice START still waits for reply and STOP remains immediate.
   No live Windows popup rendering, camera throughput or audio tests were
   performed in the development environment.
