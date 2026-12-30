# AJ-CPS-M02A-S02/S03 — configurable network provisioning
Version 0.1.0 | Firmware source and build gate

## Scope
This release implements a separate, non-actuating ESP8266 configuration
prototype. The board target is the collaborator's declared PlatformIO
environment nodemcuv2 (NodeMCU 1.0 ESP-12E), not a confirmed physical model.
It does not change AJ-CPS-M01, JatoTwin, JMI, the collaborator's source,
or the existing synchronization server. The firmware does not configure
or write control GPIOs, send commands, announce registration, or send
legacy zero-state acknowledgements. It intentionally does not connect
to the CPS Gateway yet. Old controller operation will be interrupted if
the firmware replaces it; preserve the original and use a spare
board if possible.

Implemented: local USB-authorized setup mode, password-protected temporary
Wi-Fi access point, browser-based Wi-Fi scan and manual entry, persistent
single network profile, configurable persistent device ID and gateway
host/port, DHCP, network diagnostics, and reconnect attempts.
Not implemented: multiple saved profiles, mDNS discovery, registration,
LED control, motor control, physical safety, encrypted CPS protocol.
The next stage adds mDNS and registration plus explicit LED-only testing.

Only a trusted, private bench network and an authorized WPA/WPA2
password-based SSID are in scope. Enterprise Wi-Fi, captive portal networks,
open Wi-Fi, IPv6 and encrypted production provisioning are not supported.

## 1. Stage package on Windows (home PC)
Save the ZIP to F:\data\projects\Research\Aamako-Jato\temp.
The package adds one new CPS directory; it does not overwrite M01.

```powershell
$ProjectRoot = "F:\data\projects\Research\Aamako-Jato"
$RepoRoot = "$ProjectRoot\v2.0"
$Zip = "$ProjectRoot\temp\AJ-CPS-M02A-S02S03-Provisioning.zip"
if (!(Test-Path -LiteralPath $Zip)) { throw "ZIP not found: $Zip" }
if (Test-Path "$RepoRoot\cps\AJ-CPS-M02A") { throw "Existing M02A folder: preserve it before extraction." }
Expand-Archive -LiteralPath $Zip -DestinationPath "$RepoRoot\cps"
Set-Location "$RepoRoot\cps\AJ-CPS-M02A\firmware"
$Pio = "$env:USERPROFILE\.platformio\penv\Scripts\pio.exe"
& $Pio --version
& $Pio run -e nodemcuv2
```

RUN means BUILD only; do not use an upload target. The first build
downloads the pinned espressif8266 4.2.1 platform, toolchains and Arduino
framework using PlatformIO. No additional Arduino libraries are needed.
Submit the full build summary or errors. The .pio directory is local
generated data and must not be committed. Do not flash firmware until
the board type and flash size are confirmed and the existing board image
has been backed up and independently verified. A previous collaborator
backup is useful but may not equal the currently installed version.

## 2. Hardware acceptance (only AFTER a separate backup and upload approval)
The following is a test plan, not authorization to flash.
Keep motor/relay/load and associated power disconnected. GPIO behavior
during MCU boot is outside this firmware's control. Use a spare board if
available. Open the serial monitor after an approved deployment:
`pio device monitor --port COM3 --baud 115200`.
The true COM port may change; confirm it using pio device list.
Type SETUP followed by Enter. The device creates AJ-SETUP-<chip-id>,
a random temporary WPA2-style access password and a setup URL.
Do not share the temporary password or network password in screenshots,
GitHub, or chat. A serial monitor with a local line ending can send the
commands SETUP, STATUS and CANCEL. If the console is set to no line
ending, select a newline or carriage return.

Use a Wi-Fi-capable phone/PC to join the setup SSID using the one-time
password shown only in the local USB console. Disconnect other unnecessary
network interfaces on that setup client if there is routing ambiguity.
The board will not offer Internet access in setup mode. Visit
http://192.168.4.1 directly in the browser (no captive-portal redirect).
Choose an SSID from the scan or enter it manually. If the scan has not
completed, refresh the setup page. Enter the Wi-Fi password locally;
enter a unique device ID (default derived from the station MAC); store
preferred gateway host and port (currently home PC 192.168.116.69:8000
for later gateway tests). DHCP is automatic. Click Save and restart.

Expected serial messages after a successful save and connection:
  CONFIG_SAVED; restarting. Credentials not printed.
  AJ-CPS-M02A-S02/S03 PROVISIONING ONLY; NO GPIO CONTROL
  PROFILE=SAVED MODE=STATION WIFI=CONNECTED ACTUATION=DISABLED
  DHCP_IP=<DHCP assigned address>
  ROUTER=<DHCP assigned router>
  SUBNET=<DHCP assigned subnet>
  DNS=<DHCP assigned resolver>
  DEVICE_ID=<configured ID> PREFERRED_GATEWAY=<configured host>:<port> (not contacted by this release)

The device's address may differ from the old 192.168.116.75. Do not
assume the old number. STATUS shows current configuration without Wi-Fi
password. Normal Wi-Fi disconnect does not open the access point;
SETUP must be explicitly invoked via USB. CANCEL cancels unsaved
changes and returns to the saved station profile; setup expires after
five minutes. Saving commits flash and restarts the controller. If
profile connection fails, re-enter SETUP and correct settings.
After successful connection, reboot and confirm the device remembers
its configuration. Repeat on another authorized Wi-Fi network when
practical. A new network may require provisioning again; only one
profile is stored in this release. For the new gateway, status UNKNOWN
is expected in S02/S03: no heartbeat control request is sent.

## 3. Security and durability limitations
Setup AP is protected by a randomly generated per-session password,
requires local serial initiation, is limited to a single associated
client and expires. Its HTTP page has a form token and is bound to the
setup AP IP; this is still plain HTTP over the protected Wi-Fi link, not
an audited provisioning protocol. No cloud access or LAN control server.
Stored credentials reside in EEPROM-emulated flash without encryption:
keep the ESP and flash images private. Do not publish credentials or
full flashed backups. EEPROM writes occur only on a valid explicit Save.
The integrity checksum detects accidental corruption but is not
authentication. A power loss while committing flash can invalidate the
profile; invalid records require re-provisioning. An original EEPROM
sector may be changed by a successful Save; complete board backup is
required before installing this firmware. Do not erase the board.

## 4. Verification
Native C++11 config tests: tests/config_test.cpp (no hardware needed).
Linux g++ command used:
  g++ -std=c++11 -Wall -Wextra -Werror -pedantic tests/config_test.cpp -o config_test
  ./config_test
Result: 32/32 PASS, see tests/verification.txt.
Actual ESP8266 compilation, upload, AP, DHCP, persistence and browser
behavior have NOT been verified in the execution environment. Native
tests cover record behavior only, not Arduino API/runtime compatibility.
The user-side PlatformIO build is the next gate. Do not commit an
unvalidated build or interpret the native pass count as hardware tests.

## 5. Source provenance
New original provisioning firmware for the collaborator's declared build
target and Aamako Jato CPS. Does not contain collaborator Wi-Fi passwords,
legacy binaries or bundled externally protected assets. API choices
based on ESP8266 Arduino Core station, scan, EEPROM, WebServer and
ESP.random documentation; PlatformIO nodemcuv2 configuration.
