# S05C relay-only acceptance (hardware checks pending)

Prerequisites: approved local build and deployment, relay coil/control circuit
only connected, all relay contacts isolated from loads and power, 24 V motor
controller disconnected. Do not treat software OFF as electrical isolation.
Do not share gateway key, setup Wi-Fi password, or firmware backup.

1. Gateway terminal (stop old gateway first):
   ```powershell
   java --add-modules jdk.httpserver .\cps\AJ-CPS-M02A-S05C\gateway\BenchGateway.java --bind 192.168.116.69 --port 8000 --device jato-8caab504704a --allow-lan --confirm-load-isolated
   ```
   Home host IP is the current known address; use Get-NetIPConfiguration if it
   changes, or the corresponding lab host IP. The ESP8266 retains DHCP and S04
   gateway selection. Keep the new gateway's private 64-hex BENCH KEY on your
   own screen only.
2. Serial terminal:
   ```powershell
   $Py = "$env:USERPROFILE\.platformio\penv\Scripts\python.exe"
   & $Py .\cps\AJ-CPS-M02A-S05C\quiet_serial.py --port COM3 --clipboard
   ```
   Copy the private key alone to Windows clipboard before executing;
   omit --clipboard to use the hidden key prompt. The console authenticates
   on startup and then accepts STATUS/OFF/ARM/FORGET/EXIT.
   Wait for S05C banner and DHCP. The quiet console sends the private
   key from the gateway; never share it in chat. Wait for authenticated OFF; STATUS on
   the ESP8266 reports BENCH_KEY=SET AUTH=FRESH OUTPUT=OFF. Gateway STATUS
   should show auth=READY, acknowledged=OFF, requested=OFF and equal IDs.
   If needed wait at least six seconds for previous presence instance expiry.
   If there is any unexpected click or mismatch, stop, unplug USB with all
   loads isolated, and inspect. Never connect motor to verify.
3. App terminal:
   ```powershell
   python .\tools\python\run_jato_twin.py
   ```
   Open intended virtual twin. Physical CPS displays its current mode and the
   detected actual device. Verify Cyber-Only START/STOP never clicks relay.
   Stop virtual Jato and wait for stationary before switching.
4. Select Cyber-Physical Mode and Apply. Confirm no click or virtual rotation
   on changing mode. On USB serial terminal enter ARM (if rejected, wait for
   fresh authenticated OFF and retry once). On Physical CPS panel wait for
   armed=true before clicking Relay ON. Compare relay click, requested=ON,
   acknowledged=ON, and the virtual Jato animation. Then test from Twin view:
   re-arm only after acknowledged OFF, use Request relay ON, observe visual
   rotation for at least 15 seconds, then press Request relay OFF. Verify both clicks, acknowledged
   OFF and stopped animation. In a separate run, let the 60 s lease expire.
   The relay should then request OFF and animation stop. Physical grain
   remains unavailable; the original cyber-only batch must not be modified.
5. Repeat from the selected twin's Start control, then local JMI Voice
   ("Start grinding" / "運転開始" / "जाँतो चलाऊ"), then local gesture
   Thumb_Up. Re-arm at USB for every independent ON test. JMI speech reply and
   gesture countdown remain from dev.27; the 60-second maximum begins at the ON
   request, not at speech/countdown. STOP ("Stop grinding"/"運転停止"/
   "जाँतो रोक", Open_Palm or Closed_Fist) requests OFF. Victory/Resume uses a stopped
   animation in CPS bench mode; Pointing_Up/Check status does not actuate.
   Voice/gesture test mode never sends a command. If arm expires before speech
   or countdown completes, the request is rejected. Speech output does not
   assert physical motion.
6. After acknowledged OFF, switch to Physical-Only Mode. Re-arm, request ON
   and confirm the relay clicks but virtual dynamics do not advance. Request
   OFF or allow lease expiry. Change back to Cyber-Only after reconciliation.
7. Fail-safe checks on isolated relay only: with relay ON, stop the gateway or
   disconnect Wi-Fi. The software should request LOW after lost authenticated
   replies or local lease. Reconnect: status may be unknown until authenticated
   OFF, and no automatic ON. Reboot: key and arm lost, new key entry and local
   arm required. App exit sends best-effort OFF; check serial OFF independently.
8. Finish with USB OFF, verify reported OFF and click if previously energized,
   enter FORGET (clears key), then gateway QUIT and exit serial monitor. Report
   the results as relay-only, not as motor verification. Keep all loads isolated.

Evidence to return: build success, screenshot of current mode/ACK display with
no key/password, observed relay clicks ON and OFF, response to timeout,
and observed virtual animation in each mode. No credentials or backup files.
