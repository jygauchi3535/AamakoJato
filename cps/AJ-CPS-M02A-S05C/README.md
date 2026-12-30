# AJ-CPS-M02A-S05C — operational modes + isolated relay bench

Prerequisite: existing dev.27 / AJ-M02-S02L4E with S05A-R1 and exact installed S05B patch.
This is a bench candidate, not a commissioned motor/grinder controller. The
intentional limits are one local USB arm per ON, 30 seconds to use the arm, and a
60-second maximum requested ON interval (gateway and device enforce their own
software timers). Neither timer is an independent safety function. Network loss,
reboot, session expiry, OFF and lease expiry invalidate actuation or request OFF.
The relay's reported GPIO state is not measured contact closure or measured
motor motion. Keep the 24 V supply disconnected and all relay contacts/loads
isolated. A relay click is the bench acceptance evidence; it does not prove that
the 24 V 120 W controller and stone grinder will operate safely.

## Modes

- Cyber-Only Mode (virtual simulation): default, no hardware command.
- Cyber-Physical Mode (synchronized digital twin): virtual rotation begins only
  when the current authenticated firmware reports ON. OFF or unavailable report
  stops virtual rotation; no automatic start after lost observation.
- Physical-Only Mode (direct device operation): same relay request path, no
  advancement of virtual grinding dynamics. Physical RPM/current/temperature
  remain unmeasured. Virtual recipe controls are disabled in physical modes.

Select the intended twin and apply the desired mode under Physical CPS. Only one
twin at a time may own the local bench binding. Mode changes require stationary
virtual dynamics and a fresh reconciled OFF report; no ON is sent by changing
modes. The dev.27 JMI command catalog and local voice/gesture preparation remain
in place; remote JMI is prohibited in both physical modes for this release.

## New in S05C
- The operator can request OFF manually throughout the longer 60-second
  isolated relay demonstration; no ON can renew the lease. A new local ARM
  is required for each run. AJ6 and BENCH-2 prevent mixing S05B with S05C.
- Cyber-Physical Mode uses a separate, grain-free animation based on fresh
  acknowledged GPIO state. No fabricated mass, current, temperature or
  energy data and no fake grain-depletion stop. Returning to Cyber-Only
  restores the original simulation batch, unmodified by the bench.
- Grain-feedback integration is designed in docs/GRAIN_FEEDBACK_DESIGN.md;
  no sensor exists yet. Motor and all load-side power remain disconnected.
- Reusable quiet Arduino serial console: quiet_serial.py.

## 1. Install and verify; no firmware upload

Use the existing AJ-CPS-Tools installer with the ZIP SHA-256 shown at delivery.
From v2.0, then:
```powershell
python .\cps\AJ-CPS-M02A-S05C\install_extended.py
python .\cps\AJ-CPS-M02A-S05C\install_extended.py --apply
python .\tools\python\run_jato_twin.py --verify-only
python .\cps\AJ-CPS-M02A-S05C\tests\test_gateway.py
python .\cps\AJ-CPS-Tools\aj_cps.py build --milestone AJ-CPS-M02A-S05C
```
Stop the existing S05B gateway first (QUIT); loopback test uses port 18004.
The installer rejects edited/mismatched preimages, preserves previous files
outside v2.0, and does not touch the ESP8266. Do not proceed if any check fails.
Actual PlatformIO build and ESP8266 hardware are not available to the release
author; return the local build result before deploying.

## 2. After firmware build succeeds, retain fresh S05B backup

Close all serial monitors (COM3 must be free). Keep motor, power and relay
contacts isolated; during flash preferably disconnect relay input as well.
Use the reusable script exactly as for S05B:
```powershell
python .\cps\AJ-CPS-Tools\aj_cps.py backup --port COM3 --expected-mac 8c:aa:b5:04:70:4a --confirm-load-disconnected
```
Set $Backup to the new BACKUP_DIR from the verified output. Deployment gate
checks hashes, matching MAC, 4 MB verified backup and (for upload) freshness.
Do not substitute a previous S04/provisioning backup or commit the binary.
```powershell
python .\cps\AJ-CPS-M02A-S05C\deploy_s05c.py --port COM3 --expected-mac 8c:aa:b5:04:70:4a --backup-dir "$Backup"
```
This is a dry run. After review of local build and backup evidence, the upload
gate requires --upload --confirm-load-disconnected
--confirm-current-s05b-backup --confirm-nodemcuv2-target. Do not erase flash.
The existing EEPROM Wi-Fi profile should persist, but re-provision if required
using the existing five-minute protected setup portal. Keep private backups
and credentials outside Git.

## 3. Bench runtime acceptance (after deployment approval)

See docs/ACCEPTANCE.md for isolated relay test sequence, local authentication,
and validation of all three modes. No motor-controller supply or load power.

## Design limits

Presence uses existing unauthenticated AJ4 signalling on trusted isolated LAN.
Actuation uses HMAC-SHA256 AJ6 poll/command messages tied to device, boot, session,
sequence and single-use local arm; keys are ephemeral RAM only. Gateway HTTP
control binds to loopback 127.0.0.1:18004, not the LAN. Local processes can issue
requests during a local arm; no general user authentication or safety-rated
interlock is provided. Never port-forward or use on untrusted LAN. A separate
verified motor commissioning milestone must review electrical wiring, driver
interface, safe startup, motor isolation, load rating, independent emergency
stop/guarding, sensor feedback and operational hazards.
