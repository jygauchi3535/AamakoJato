# AJ-CPS-M01 — LED Gateway compatibility baseline
Release 0.1.0 | Aamako Jato 2.0.0-dev.28 / Jyaguchi-JMI 0.3.5

This standalone Java laboratory gateway is compatible with the collaborator's
IICP_Heartbeat ESP8266 prototype (commit exported as
440f5f2d1de746f76d9834e658fe84b0905b5ea9). It does not modify or install over
Aamako Jato, JMI, or the collaborator’s firmware. It does not bind an actual
Twin yet. It provides an isolated LED-only protocol bridge to test the
network before physical device binding (M02/M03).

## Safety and scope

Keep the motor electrically disconnected/de-energized and any actuator or
relay control disconnected from the ESP8266 during this milestone.
Use only the already verified LED test circuit. Do not substitute the motor
for the LED even if the existing motor circuit has worked before.
This is experimental plaintext HTTP, not authenticated machinery control.
Use loopback for automated tests, and a trusted isolated bench network for
the LED test; never expose port 8000 to the Internet or port-forward it.
IP filtering limits accidental peers; it is not authentication.
A gateway OFF intent, firmware acknowledgement, or network timeout is NOT
proof that an output or motor has actually stopped.
The firmware's nominal timeout is 7 seconds; blocking networking or a
hardware fault can change physical timing. The gateway requests OFF after
a bounded lease; physical output changes only when the firmware processes
it or independently shuts down. Verify the physical LED.
No physical emergency stop, interlocks, PWM, measured RPM or motor controls
are implemented here. Any later motor test requires a separate hardware
review. An existing working circuit does not establish its suitability for
network-based unattended operation.

## 1. Stage and extract (Windows PowerShell 5.1)

Save AJ-CPS-M01-LED-Gateway.zip in your existing temp directory.

```powershell
$RepoRoot = 'E:\projects\research\dev\Aamako-Jato'
$Zip = Join-Path $RepoRoot 'temp\AJ-CPS-M01-LED-Gateway.zip'
$CpsRoot = Join-Path $RepoRoot 'cps'
if (!(Test-Path -LiteralPath $Zip)) { throw "Missing ZIP: $Zip" }
if (Test-Path -LiteralPath (Join-Path $CpsRoot 'AJ-CPS-M01')) { throw "Existing M01 folder; preserve it before extracting a new release." }
New-Item -ItemType Directory -Force -Path $CpsRoot | Out-Null
Expand-Archive -LiteralPath $Zip -DestinationPath $CpsRoot
Set-Location (Join-Path $CpsRoot 'AJ-CPS-M01')
java -version
python --version
```

Requires Java 21+ with the source-file launcher and jdk.httpserver module.
Java 26 should work but is not locally tested in this release. Python 3.10+
is optional for the automated test (standard library only).

## 2. Software-only verification

```powershell
python .\tests\verify_gateway.py
```

No hardware dependency. A loopback server selects a free port; the Python
test behaves like the collaborator's firmware. Allow around 20 seconds.
The tests exercise JSON compatibility, unknown inputs, boot handshake,
OFF/ON acknowledgements, stale commands, reboot, heartbeat loss and lease
expiry. Compare with tests/verification.txt.

## 3. LED-only bench acceptance

A. Identify which firmware is currently installed. Do not overwrite a
working original mill controller just to run this test. Use a spare
ESP8266 or the already backed-up, approved LED test board. The collaborator's
IICP_Heartbeat (not firmware/ serial experiment) is the compatible firmware.

B. Connect the PC and ESP8266 to the isolated test network. On Windows,
find the IPv4 address of the relevant adapter using:

```powershell
Get-NetIPConfiguration
```

On the approved LED board, obtain the ESP8266 IPv4 address from its serial
diagnostics (115200 baud). If the LED firmware is not installed, preserve
the existing firmware and settings and confirm the approved LED-only test
board before flashing anything.

C. In a PRIVATE local copy of IICP_Heartbeat/include/Config.h, set
SYNC_URL to http://<PC_IP>:8000/led/sync and retain the matching device ID
(default jato-esp8266-01). Use appropriate local test-network credentials;
never commit credentials. No code changes to the ESP8266 protocol needed.
Keep historical sources and backups intact. Verify the approved board
really has only the LED output connected. Do not assume previous pin
assignments are safe for the motor.

D. Start the Java gateway in its own PowerShell from the package root,
substituting the actual PC and ESP8266 IPv4 addresses:

```powershell
java --add-modules jdk.httpserver .\src\LedGateway.java --bind <PC_IP> --port 8000 --allow-lan --device-ip <ESP_IP>
```

The angle-bracket strings are placeholders, not literal PowerShell syntax.
The exact bind address must exist on the PC; both addresses must be distinct
private IPv4s. If the Windows firewall blocks connections, do not disable
it; use a narrowly scoped, authorized exception limited to the isolated
test network and this peer/port, or ask the lab's IT administrator.

E. In the gateway console (not a second PowerShell), type STATUS, then
after the first successful OFF handshake and acknowledgement observe:

    STATUS device=jato-esp8266-01 session=FRESH requested=OFF acknowledged=OFF currentAck=true measured=UNAVAILABLE

Type ON and observe the LED. Type STATUS promptly: the request appears ON,
then the acknowledgement should become ON on a subsequent poll. The ON
request automatically expires after 10 seconds at the gateway. Type OFF
to request OFF sooner. Wait for fresh currentAck=true, acknowledged=OFF,
and visually confirm LED OFF.

F. Controlled loss test: with only the LED connected, initiate another
brief ON and interrupt the network. Verify that the LED goes out under the
existing firmware's timeout behavior; record measured delay, not an
assumption. Reconnect and confirm no automatic restart, OFF handshake,
then fresh OFF acknowledgement. Stop if any behavior is unexpected.

G. Always request OFF, confirm acknowledgement AND visually verify OFF
before QUIT. QUIT stops the server immediately and cannot guarantee delivery
of an OFF command; the embedded timeout is not a substitute for verification.

## 4. Protocol and next stage

POST /led/sync, Content-Type: application/json.
- Clear request: {"device_id":"jato-esp8266-01","clear_command":true}
- Acknowledgement request: {"device_id":"jato-esp8266-01","applied_id":"<returned-command-id>"}
- Success response (compact for the original string parser):
  {"command_id":"<identifier>","on":false}

Only the two exact flat legacy request shapes are accepted (whitespace
allowed, fields in firmware order). A clear request cancels prior ON
intent. Wrong device returns 403, malformed body 400, stale ack 409.
Freshness window: 5 seconds at the gateway. ON lease: 10 seconds at the
gateway, no renewal via repeating ON or heartbeats. Server state is
volatile; restart starts UNKNOWN and requires a clear handshake.
No remote HTTP endpoint for operator ON/OFF; the local stdin console owns
operator intent. Physical output acknowledgement is NOT measured state.
This compatibility adapter does not add authentication or telemetry to
the protocol; IP filtering and a simple parser are laboratory constraints,
not production security. Request reading can block on a slow peer;
there is no hardened public HTTP deployment in this milestone.

M02/M03: test the real LED, then integrate the adapter into JatoBinding /
JatoRegistry / LocalCommandRouter through a distinct physical-device
backend that separates requested, acknowledged, measured, stale and
offline states. Preserve simulation and JMI regression behavior.
Later motor operation requires a different approved hardware/firmware
profile, safeguards, authorization, and measured telemetry. The LED
gateway must not be repurposed as a motor controller.

## Validation record to send back

- Java version / PC IPv4 / ESP8266 IPv4 (no Wi-Fi credentials):
- Software test summary:
- Firmware identity and LED circuit only:
- Initial STATUS:
- ON / OFF behavior and measured response delays:
- After network interruption: measured LED-off delay:
- Reconnect STATUS (no unsolicited ON):
- Unexpected observations:

Source provenance: compatibility implementation based on inspected
IICP_Heartbeat/Config.h, Sync.cpp, Network.cpp and Outputs.cpp. This package
contains new Java and Python code only, not collaborator firmware, secrets,
firmware binaries or Vosk assets.
