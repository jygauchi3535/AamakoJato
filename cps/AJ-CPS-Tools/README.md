# AJ-CPS-Tools 0.1.0
Reusable source-controlled PowerShell 5.1/Python firmware development tools.
Python 3.10+, PlatformIO Core installed through VS Code. Python helper
runs the tooling, while the .ps1 wrapper provides a convenient Windows
entry point. It does not change any existing CPS milestone or firmware.
It has no command capable of writing or erasing flash.

## Installation
Save AJ-CPS-Tools-0.1.0.zip under the project's temp directory, separate
from the existing Git checkout. At home:
```powershell
$ProjectRoot = "F:\data\projects\Research\Aamako-Jato"
$RepoRoot = "$ProjectRoot\v2.0"
$Zip = "$ProjectRoot\temp\AJ-CPS-Tools-0.1.0.zip"
if (!(Test-Path -LiteralPath $Zip)) { throw "Missing ZIP: $Zip" }
if (Test-Path "$RepoRoot\cps\AJ-CPS-Tools") { throw "Tool version already exists. Preserve before installing another version." }
Expand-Archive -LiteralPath $Zip -DestinationPath "$RepoRoot\cps"
Set-Location $RepoRoot
python .\cps\AJ-CPS-Tools\tests\test_tools.py
```
Use the corresponding laboratory root to install there. The default Git root
is derived from the helper's relative location, not hardcoded. Direct
Python calls avoid changing PowerShell's script execution policy.
The wrapper is optional; e.g. `& .\cps\AJ-CPS-Tools\AJ-CPS.ps1 --help`
delegates to the same Python program.

## Board backup before first firmware deployment
Use only the identified ESP8266EX 4 MB board. Confirm its current printed
model, keep every load/relay/motor and its power disconnected, close the
serial monitor and confirm the current COM port. Backup commands reset the
MCU into the bootloader temporarily and upload an esptool stub to RAM,
not to persistent flash. Do not connect the motor while experimenting
with bootloader, firmware or resets.

From the repo root, for the identified device on COM3:
```powershell
python .\cps\AJ-CPS-Tools\aj_cps.py backup --port COM3 --expected-mac 8c:aa:b5:04:70:4a --confirm-load-disconnected
```
The expected MAC is based on this device's flash_id result, not hardcoded
in the implementation. Change the argument for a different verified board.
The backup operation first re-identifies the chip, MAC and flash capacity,
then reads all 4,194,304 bytes twice using esptool v3 style commands.
Both independent read files must match in byte count and SHA-256. Only then
is a VERIFIED manifest emitted. If the command fails or the hashes differ,
preserve the incomplete directory, do not flash, and investigate. If a
serial speed problem occurs, repeat the complete backup with --baud 115200
or --baud 230400. Default is 460800 bps. The reads use --after no_reset so
the old firmware should not run between reads; after backup the device
may be left in a bootloader/stub. Manually reset only with loads isolated.
Expected output: BACKUP VERIFIED and BACKUP_DIR.

Backups are created OUTSIDE the Git root:
  <project-root>/backups/cps/firmware-<timestamp>/
    original.bin, verification.bin, manifest.json, probe.log, read-1.log, read-2.log

Those binaries can contain Wi-Fi credentials and other sensitive firmware
data. Keep them private; do not upload them to GitHub or chat. The two
identical hashes verify consistency, not a tested restore. We have not
tested restoring the original firmware. Further deployment requires a
separate guarded upload/rollback step and approved hardware profile.
Verify again later:
```powershell
$BackupDir = Read-Host "Paste the BACKUP_DIR path from the backup result"
python .\cps\AJ-CPS-Tools\aj_cps.py verify-backup --directory "$BackupDir" --expected-mac 8c:aa:b5:04:70:4a
```

To probe only:
```powershell
python .\cps\AJ-CPS-Tools\aj_cps.py probe --port COM3 --confirm-load-disconnected
```
No flash write. Default tool paths use the existing VS Code-managed
PlatformIO installation; if needed, use --esptool-python and --esptool
with the full executable and script paths.

## Firmware build
```powershell
python .\cps\AJ-CPS-Tools\aj_cps.py build --milestone AJ-CPS-M02A
```
Build only, uses espressif8266/nodemcuv2 project configuration. Logs are
stored outside Git. Reports firmware.bin size and digest. This does not
perform an upload. For a non-default tool location add --pio with its path.

## Staged milestone updates
Download the new trusted ZIP into temp, and obtain its expected SHA-256
from the release message, not only from the same downloaded file.
The ZIP must have exactly one milestone directory root (e.g. AJ-CPS-M02A).
This is a generic installer, not a source authenticity verifier.
```powershell
$ProjectRoot = "F:\data\projects\Research\Aamako-Jato"
$Zip = Read-Host "Full path of staged milestone ZIP"
$Hash = Read-Host "Expected SHA256 from trusted release"
python .\cps\AJ-CPS-Tools\aj_cps.py install-update --milestone AJ-CPS-M02A --zip "$Zip" --sha256 "$Hash"
```
If target already exists, the default action refuses replacement. Only
after confirming you want the new version, use --replace on the same
command. The installer validates archive paths and SHA-256, stages the
new directory, moves the old directory outside the repository to a
timestamped backup, then moves the staged directory into place. It does
not merge uncommitted edits; the original folder and any edits remain in
the backup. Review git status after installation. Ensure active builds,
editors holding files, and monitors are stopped before replacement.
An invalid archive must not replace the previous milestone. No automatic
Git add/commit/push, firmware build, write or upload.

## Verification
15 mock/unit tests executed successfully under Python in the workspace.
See tests/verification.txt. Tests cover accepted flash metadata, rejected
chip/size/MAC, consent gate, matching and mismatched readbacks, tampering,
ZIP path/hashes, existing target protection, safe replace and Windows
name collision checks. Actual Windows PowerShell and COM3 operations have
not been run in the development workspace. The user's verified hardware
backup is the next acceptance gate.
