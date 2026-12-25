# AJ-M02-S02A — Synchronized Commands and Digital Twins
Release: 2.0.0-dev.4.

## Change
Both top-level tabs now mount the same Swing workspace. Every open device has one dashboard instance, one JatoBinding, and one current simulator backend (unassigned virtual or bound local emulated). The shared fleet timer advances each device exactly once per frame; command submission refreshes views without advancing simulated time. Switching tabs preserves the device selection, recipe controls, chart history, remaining grain and counters. Audio continues to follow the selected device. Closing a dashboard does not reset the device; an exact command can reopen it.

Commands displays the existing full dashboard below a command toolbar. Selecting an open device prefills its exact ID and STATUS, with no automatic execution. Enter or Send command accepts the existing exact device ID or UUID plus START, STOP, RESTART or STATUS. A recognized command for a different device automatically selects/opens that device in the Commands tab (subject to the open-workspace limit; feedback explicitly states when the view could not be opened). Unknown/ambiguous targets are rejected without switching. Result text is the last command result, not the current running state; current state is displayed in the live dashboard.

Press GUI Start/Stop or submit typed commands interchangeably. START resumes a partial stopped batch; RESTART refills a completed synthetic batch only; use Reload grain/reset only when actually intending a new load. Switching tabs never requires reloading grain or restarting simulation.

## Verification
Run from v2.0:
    python tools/python/run_jato_twin.py --verify-only --render
    python tools/python/run_jato_twin.py

Manual acceptance:
1. In Digital Twins choose a device, recipe and mass. Switch to Commands and verify identical twin and recipe.
2. Enter exact selected ID START and verify animation, RPM, remaining grain and sound while staying on Commands.
3. Switch repeatedly between Digital Twins and Commands. No state reset, device switch or new batch should occur.
4. Issue STOP or use the existing graphical Stop control. Wait for STOPPED; use Resume or START to continue remaining mass.
5. After completion use RESTART or Restart batch. Only this explicit action reloads previous virtual grain.
6. Type a different registered exact ID or UUID and STATUS/START; target opens in the same Commands workspace. Invalid ID or fuzzy location does not issue a command.
7. Review logs and Git changes before checkpointing.

See AJ-M02-S02A_VERIFICATION.txt and JatoFleet_S02A_Commands.png. Tests use Java 21 headless Swing, synthetic state and local emulated endpoints. Windows desktop playback/appearance and physical hardware remain unverified. No new speech recognition, network service or physical control is included; voice integration remains the next milestone.
