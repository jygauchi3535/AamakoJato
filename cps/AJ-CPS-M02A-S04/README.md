# AJ-CPS-M02A-S04 — Gateway discovery, registration and heartbeat
Release 0.2.0 (development/bench only). Baseline: S02/S03 checkpoint 8c6caa1.

## Scope and compatibility

This is the immediate next CPS milestone, packaged as a NEW directory.
It retains the exact previous ProvisioningConfig.h schema, 512-byte EEPROM
buffer, NodeMCU target and setup workflow. Wi-Fi DHCP, configuration,
device ID and port should persist after a standard application upload:
this is expected, not hardware-verified for S04. No GPIO writes, physical
commands, relay operation, motor control or Twin/JMI binding.
The M01 LED HTTP gateway and existing virtual application are unchanged.
A separate Java 21+ UDP observer gateway uses the configured port (8000
by default). The same port number in M01 refers to TCP; do not confuse
the two gateways. Stop M01 for this experiment.

S04 uses directed subnet UDP broadcast, not mDNS and not internet
discovery. A saved, reachable private same-subnet numeric PC IPv4 is
preferred; otherwise the board discovers a gateway locally on the
configured UDP port. Hostname profiles are preserved but their hostname
is not resolved in S04; they use broadcast. One configured device is
allowlisted by ID per gateway process. On a trusted bench network,
registration binds a random session to boot ID and peer IPv4. Heartbeat
sequence and server instance tokens distinguish old sessions. Duplicate
heartbeats/registrations do not refresh server freshness. Gateway ONLINE
means a registration or new heartbeat within six seconds; OFFLINE means
the last accepted update expired; UNKNOWN means no registration yet.
No physical measurement is inferred from network status.

The gateway intentionally has no ON/OFF API; it cannot connect to
hardware outputs. The protocol is plaintext and device ID is not proof
of identity. Tokens prevent accidental stale messages, not adversarial
spoofing. The UDP LAN server receives on a wildcard IPv4 socket to allow
broadcast and filters by selected interface's source subnet and private
IPv4; this is not authentication or a substitute for a firewall.
Multiple discovered responders with distinct address/instance in the
550 ms discovery window cause retry, not automatic arbitrary selection.
This detection is best-effort; lost/delayed packets can hide responders.
Use an isolated authorized development LAN and only one intended gateway
on this port. No port-forwarding, WAN traffic or enterprise deployment.
Do not disable Windows firewall; if needed, authorize a narrowly scoped
UDP inbound exception for port 8000 on the trusted private bench network.
Wi-Fi client isolation, managed campus WLANs, or AP broadcast filtering
may prevent discovery; configured local IP is the preferred fallback.
Setup remains USB-initiated; all prior S02/S03 limitations still apply.

## 1. Installation and build only (home PC)

Download trusted release ZIP into:
  F:\data\projects\Research\Aamako-Jato\temp
Use the existing reusable installer (no existing CPS files replaced).

PowerShell 5.1, from the existing v2.0 checkout:

```powershell
Set-Location "F:\data\projects\Research\Aamako-Jato\v2.0"
$Zip = "..\temp\AJ-CPS-M02A-S04.zip"
$Hash = Read-Host "Paste release SHA256 from ChatGPT"
python .\cps\AJ-CPS-Tools\aj_cps.py install-update --milestone AJ-CPS-M02A-S04 --zip "$Zip" --sha256 "$Hash"
git status --short
python .\cps\AJ-CPS-M02A-S04\tests\verify_presence.py
python .\cps\AJ-CPS-Tools\aj_cps.py build --milestone AJ-CPS-M02A-S04
```

Send the complete RESULT and BUILD VERIFIED/SUCCESS lines. This does not
touch hardware. Firmware source was not compiled with PlatformIO in
the workspace (ESP8266 toolchain unavailable); do not assume the build
or hardware behavior has passed. Native helper tests exercise config
schema/CRC, token parsing, integer and subnet rules only. The Java test
emulates UDP devices over loopback, not LAN broadcast or ESP8266 timing.

## 2. Hardware gate (AFTER build succeeds and separate approval)

All relay control connections, motors and loads/power must remain
physically disconnected. A boot/reset can change GPIO behavior even
when an application contains no GPIO code. Do not skip isolation.
Close the serial monitor. Reconfirm the COM port and actual board ID.
Take a FRESH two-read backup of the CURRENT provisioning firmware and
saved profile using the existing tool (not just the original legacy
firmware backup). Use the already identified device on COM3 only if
confirmed:

```powershell
python .\cps\AJ-CPS-Tools\aj_cps.py backup --port COM3 --expected-mac 8c:aa:b5:04:70:4a --confirm-load-disconnected
```

Keep the new backup in the external private directory; never share the
contents or commit them. Record BACKUP_DIR. A backup digest verifies
read consistency, not restoration. Keep the board isolated in bootloader
until deployment is approved. The new release-specific deployment gate
uses existing tooling, checks the exact source hashes, revalidates the
fresh backup and board identity, and records deployment outside Git.
It defaults to dry run. Do not use old deploy_provisioning.py for S04.

```powershell
$Backup = Read-Host "Path to new verified S02/S03 backup"
python .\cps\AJ-CPS-M02A-S04\deploy_s04.py --backup-dir "$Backup" --port COM3 --expected-mac 8c:aa:b5:04:70:4a
```

Only after dry-run success, review/approval and physical isolation, use
the same command with --confirm-load-disconnected
--confirm-nodemcuv2-target --confirm-current-provisioning-backup --upload. No erase operation. Keep the device
on COM3, do not move or unplug during deployment.

## 3. Start the Java gateway (after accepted firmware build)

Use current LAN IPv4 from Get-NetIPConfiguration, not VMware/VirtualBox
addresses. Home example (verify it still applies):

```powershell
Set-Location "F:\data\projects\Research\Aamako-Jato\v2.0"
java .\cps\AJ-CPS-M02A-S04\gateway\PresenceGateway.java --bind 192.168.116.69 --port 8000 --device jato-8caab504704a --allow-lan
```

Use only the trusted test LAN. Expected initial console:
 READY UDP 192.168.116.69:8000 /24 device=jato-8caab504704a PRESENCE ONLY
 LOCAL COMMANDS: STATUS | QUIT

After approved flash, open VS Code terminal or PlatformIO monitor at
115200, confirm saved Wi-Fi profile and DHCP address. Expected messages:
 AJ-CPS-M02A-S04 NETWORK PRESENCE ONLY; NO GPIO CONTROL
 PROFILE=SAVED MODE=STATION WIFI=CONNECTED ACTUATION=DISABLED
 DHCP_IP=<assigned IP>
 CPS_REGISTERED gateway=<current PC IP>:8000 transport=UDP ACTUATION=DISABLED
 CPS_HEARTBEAT_ACK sequence=1

STATUS in Java reports presence=ONLINE, latest observed IP and sequence,
actuation=DISABLED, measured=UNAVAILABLE. STATUS in USB console reports
provisioning/network status. Quit the gateway and verify that ESP serial
shows SEARCHING (heartbeat timeout); restart gateway and check new
registration without reflashing or reconfiguration. Repeat by temporarily
disconnecting device Wi-Fi or power while isolated; running gateway
must show OFFLINE within approximately six seconds of last accepted
packet; after reconnection verify ONLINE. Check discovery fallback by
starting the gateway on a different authorized same-subnet PC address
with the same UDP port/allowlisted ID, ensure old preferred address is
not running a gateway, and observe new selected IP. Never add an unsafe
open firewall rule just to make discovery work.

## 4. Protocol

ASCII single-space datagrams, max 256 bytes, no newline; requests to
configured UDP port; responses to client's source IP and UDP port.
Format:
 AJ4 DISCOVER device nonce
 AJ4 OFFER device nonce gateway_instance
 AJ4 REGISTER device boot nonce gateway_instance
 AJ4 REGISTERED device boot nonce gateway_instance session last_sequence
 AJ4 HEARTBEAT device boot session sequence
 AJ4 ACK device boot session sequence

Device identifiers: 1-32 ASCII alnum/underscore/hyphen, first alnum.
Nonce/boot/session/instance tokens: 32 lowercase hex characters.
Sequence: canonical unsigned 32-bit integer, heartbeat >= 1.
A fresh conflicting boot/IP cannot replace a current session, but after
expiry may register. A device registering again from the same fresh
boot/IP gets the same session and last sequence. Gateway restart changes
instance and clears state. No credentials, measurements, remote ON/OFF,
or command delivery in these packets. Discovery tries preferred local
numeric address for 550 ms, then broadcast for 550 ms; registration and
ACK deadline 1200 ms; heartbeat interval 2000 ms from last result;
2 lost heartbeat replies initiate rediscovery. Retries after 2 seconds.
Timing is nominal, not a safety deadline.

## 5. Next integration stage

Acceptance of S04 on hardware precedes S05: connect the existing
Aamako Jato Commands/Digital Twin UI to a dedicated LED-only physical
device adapter. Keep simulation as the default; only explicit binding
selects a physical endpoint. Separate requested, acknowledged, measured,
stale and offline states. Preserve existing JMI interactions. S05 must
define authenticated authorization and bounded LED command semantics
before later physical motor review; S04 does not authorize actuation.
