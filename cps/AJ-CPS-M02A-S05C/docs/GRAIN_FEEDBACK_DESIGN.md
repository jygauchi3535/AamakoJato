# Next milestone — AJ-CPS-M03A: measured grain telemetry and process stop

Status: design specification, sensor not purchased/connected. The S05C
firmware is still isolated relay-only and does not perform real grain
depletion detection. Do not connect the motor to this release.

## Sensor topology

- A separately supported hopper, weighed by an appropriately rated load cell.
  Choose rating after measuring the empty hopper, maximum intended grain load,
  mounting forces and worst-case dynamic loads; do not select an exact load
  cell capacity yet. Keep grinder vibration and other mechanical load paths
  from corrupting the weight measurement. Do not mount on a rotating stone.
- HX711 bridge-sensor ADC module (or equivalent) and a compatible ESP8266
  measurement interface. Inspect the module's operating levels and board
  pin mapping before final wiring; D5/GPIO14 remains the existing relay
  output. No pin allocation is approved in advance of the actual sensor.
- Optional separated output-bin weighing for collected flour and mass balance.
  A hopper scale alone measures remaining hopper mass, not all material in
  the stone or tray, and cannot establish exact collected output.
- Independent speed/rotation feedback (shaft encoder or suitably mounted
  sensor) for real RPM and motor stopping verification. An acknowledged GPIO
  state is not contact closure, measured motion, or a safety function.

## Channel contract (proposed, not live)

Each authenticated sample binds to a physical device ID, boot/session,
sample sequence, source timestamp/age, calibration ID, batch ID, sensor
quality, units and net hopper mass in grams. Use a distinct measurement
channel; never place fictional samples in a channel named MEASURED.
A missing reading is null/UNAVAILABLE, not zero. Reject NaN, out-of-range,
stale, duplicate, or wrong-device samples. The UI shows measured mass and
age separately from any model prediction. Define sensor throughput and
freshness empirically, including vibration and network delays.

Device-local processing:
1. Tare with known empty hopper; calibrate against traceable known masses
   over intended operating range; record calibration revision.
2. Filter/validate real readings, characterize noise and settling under
   safe, isolated tests. Derive empty threshold, hysteresis and dwell from
   results and retained-grain behavior, not an arbitrary mass.
3. Require valid non-empty sensor state before a future commissioned START.
   A persistent empty signal makes the process request OFF locally, without
   waiting for the PC/network. A lost, invalid, saturated or stale sensor
   causes a stop/fault; unknown is not interpreted as empty or safe.
4. Refill updates the measured quantity but never automatically restarts.
   Reconciliation, explicit new batch/start and all applicable independent
   protective functions must be satisfied.
5. Report STOP reason separately: USER, GRAIN_DEPLETED, SENSOR_FAULT,
   LINK_LOST, PROTECTIVE_STOP, and BENCH_LIMIT (test only). Require motor
   stop feedback for claims of physically stopped motion.

## Mode semantics

Cyber-Only: entirely synthetic state, no hardware commands.
Cyber-Physical: physical measured hopper mass is authoritative; the digital
twin mirrors it. User-entered target amount is distinct, not measured mass.
Virtual rotation derives from validated physical motion telemetry when
available; until then the isolated relay animation is labelled as such.
Physical-Only: same device-local measurement and stop authority without
twin dynamics.

The application does not push simulated remaining mass into the physical
sensor or use it for a real empty-hopper decision. Voice and gesture STOP
route through the same operational command authority. No delayed stop after
a fault or grain depletion; notifications can follow the request to stop.

## Acceptance plan

1. Static tare/calibration: zero, known test masses, repeatability,
   drift, saturation, disconnected sensor; no motor.
2. Isolated relay integration: change known hopper test masses; validate
   correct measured telemetry, no invented data, explicit start with valid
   mass, empty/fault OFF and no automatic restart after refill/reconnect.
3. Validate under safe representative vibration without exposing people to
   motion. Establish threshold, accuracy, latency and failure behavior.
4. Independent review of mechanical guarding, emergency stop, motor-driver
   interface, relay suitability, electrical protection and fault behavior
   before commissioning the real grinder. Software controls are not a
   safety-rated independent stop system.
5. Optional separate input/output bin mass and actual shaft RPM; validate
   against independent reference measurements before using those metrics
   in research results.

References:
- Avia Semiconductor HX711 datasheet:
  https://m5stack.oss-cn-shenzhen.aliyuncs.com/resource/docs/datasheet/unit/HX711_en.pdf
- UK HSE general machinery safety design guidance:
  https://www.hse.gov.uk/work-equipment-machinery/introduction.htm
  (general design guidance, not an assessment of Japanese legal compliance).
