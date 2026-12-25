# AJ-M01 — Preliminary historical assessment

Static inspection of supplied firmware and historical October 2019 whiteboard circuit photographs. No firmware compiled, flashed or deployed; no hardware energized or tested.

The ZIP contains coffee_no_1, coffee_no_2, chamal_1, chamal_2; two separate sketches were also supplied. All six use ESP8266 Arduino libraries, D2 trigger, D3 echo and D5 output. Five use 9 cm threshold; archive chamal_2 uses 16 cm. They contain Wi-Fi configuration, Blynk initialization, HTTP control, ultrasonic distance measurement and distance-triggered stop. Blynk application behaviour cannot be fully reconstructed from these sketches alone. Original voice chain was described as Google voice client plus IFTTT webhook.

Static findings: direct HTTP ON/OFF actions, unbounded client waiting, blocking sensor reads, fixed thresholds, hard-coded credentials, incomplete distinction between command and confirmed motor state, possible ON after sensor stop in the same processing loop. No published safety guarantee. Remove cloud dependencies; protect credentials and do not copy historical plaintext tokens into code or logs.

Historical sketch appears to show D5, 10 kΩ resistor, NPN transistor, relay and flyback diode; a motor supply note appears to say 24 V, but this is not verified. Solar specification notes are historical, not a current power-system design. The actual board, GPIO levels, driver, relay rating, motor nameplate and sensor model remain unknown. Keep them as unknowns in the example profile.

The manifest holds only identifiers and SHA-256 fingerprints of original files. Keep the original bytes private, outside tracked Git content. Review earlier papers when supplied to discriminate original research from new work.
