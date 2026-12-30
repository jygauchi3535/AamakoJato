# AJ-CPS-M02A-S05A R1 — Physical CPS dashboard
Compatibility revision: exact uploaded dev.27 baseline, S02L4E.
Read-only monitoring for the existing Aamako Jato 2.0.0-dev.27 / JMI 0.3.4 application.
No new ESP8266 firmware. The deployed S04 UDP presence protocol and provisioning
profile remain unchanged. This release does not add remote command execution,
physical binding, motor or relay control, or measured telemetry. Virtual Start/
Stop, voice and gesture still operate only the simulator.

## Install (Windows PowerShell 5.1)

First commit the accepted S04 checkpoint, preserve any local edits and close
the existing JatoTwin application and S04 gateway (QUIT in its own terminal).
Keep the relay/motor and loads disconnected as in S04.

The --replace flag below deliberately replaces only the earlier incompatible S05A package directory; the old directory is backed up outside the checkout. It does not replace the app sources.
Save this package in the project's temp directory. From the v2.0 Git checkout:

```powershell
Set-Location "F:\data\projects\Research\Aamako-Jato\v2.0"
$Zip = "..\temp\AJ-CPS-M02A-S05A-R1.zip"
$Hash = Read-Host "Paste SHA256 from the trusted release message"
python .\cps\AJ-CPS-Tools\aj_cps.py install-update --milestone AJ-CPS-M02A-S05A --zip "$Zip" --sha256 "$Hash" --replace
python .\cps\AJ-CPS-M02A-S05A\install_dashboard.py
```

This validates the exact base hashes (ignoring CRLF/LF differences) against
the known dev.27 / S02L4E source. It also checks the patch via Git. All five supplied original files match the saved S02L4E archive after LF normalization. If any
source mismatch is reported, stop and send the error: do not force patch,
delete, replace or reset files to make it fit. The package includes just
the incremental code patch and a separate gateway, not the whole application.
After dry-run success:

```powershell
python .\cps\AJ-CPS-M02A-S05A\install_dashboard.py --apply
git status --short
```

The installer preserves exact prior files in the external private
backups/cps/dashboard-before-<timestamp> folder, applies the patch and validates
result hashes. It makes no Git commit/push. If already applied exactly, it
reports this rather than overwriting. It updates 5 existing source/test/runner
files and adds 2 new Java files. The existing S04 code is untouched.

## Verification (software only; stop running gateways before the tests)

```powershell
python .\cps\AJ-CPS-M02A-S05A\tests\verify_dashboard_gateway.py
python .\tools\python\run_jato_twin.py --verify-only
```

Expect 46/46 gateway checks (loopback UDP + HTTP) and the new 21/21
physical CPS parser/UI checks among the existing regression suite. The
gateway test temporarily uses localhost TCP 18004 so do not run alongside
a production/bench gateway. No hardware is written.

## Live dashboard

Terminal 1, from v2.0:
```powershell
java --add-modules jdk.httpserver .\cps\AJ-CPS-M02A-S05A\gateway\PresenceGateway.java --bind 192.168.116.69 --port 8000 --device jato-8caab504704a --allow-lan
```

Verify current PC address/device ID before using the example. Same UDP
8000 as S04; no S04 gateway simultaneously. Local status endpoint listens
only on 127.0.0.1 TCP 18004, exact GET /status. Other HTTP paths or methods
rejected. No new inbound LAN firewall opening for TCP 18004; never expose
it externally. The UDP listener retains S04's LAN restrictions. UDP and
the local status source are unauthenticated bench-only; same trusted
isolated LAN, no port forwarding. The UI and gateway must run on the
same host. The status endpoint carries observed ID/network status only,
no passwords, session tokens, measurements or commands.

Terminal 2, from v2.0 (existing reusable launcher):
```powershell
python .\tools\python\run_jato_twin.py
```

This compiles and verifies the app before launch; allow the ordinary
regression suite to finish. In Aamako Jato, open Fleet & Devices -> Physical CPS.
Status refreshes once per second in the background. UI shows:
- Separate Java gateway reachability and physical device ONLINE/OFFLINE/UNKNOWN.
- Actual observed UDP endpoint, device ID, DHCP peer address.
- Heartbeat sequence and reported update age (NOT round-trip latency).
- Freshness indicator normalized to the 6-second gateway timeout.
- Last dashboard refresh, actuation disabled, measured unavailable.
- Recent connection state transitions (up to 30, in memory only).

If the gateway is stopped, the UI marks it unreachable and clears the
device's live fields (device UNKNOWN, not OFFLINE). It is not an offline
gateway detector for the device itself: only a connected gateway can
report OFFLINE. No serial monitor is required. The current new
Physical CPS labels are English; existing multilingual pages are unchanged.
The gateway instance/sequence may change after reconnection, which is normal.
The UI is advisory, not a physical interlock/measurement.

Check these hardware observations after install:
1. The unchanged S04 ESP8266 automatically registers against the S05A gateway.
2. The panel shows live ONLINE and sequence increases.
3. While the gateway is running, power-cycle USB-only isolated board;
   observe device OFFLINE after timeout and ONLINE on reconnection.
4. QUIT gateway while app stays open; observe UNREACHABLE/UNKNOWN.
5. Start gateway again; observe automatic registration and ONLINE.
6. Verify Commands and Digital Twins remain simulation-only.

No firmware reflash or setup reprovisioning is required. If no UDP
heartbeat appears, check local IP, port, device ID and network policy.
Do not disable security settings to fix a test.
