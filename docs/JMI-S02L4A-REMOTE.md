# AJ-M02-S02L4A · Distributed JMI interaction foundation

Aamako Jato 2.0.0-dev.23 · JMI 0.3.0 · 2026-12-27

JMI = Jyaguchi Multimodal Interaction Framework. This release introduces a separate local vs remote interaction source; it does not alter the existing digital twin execution modes. It is the first development stage, **not yet remote voice/gesture control**.

## Architecture and safety

Home PC (RemoteClientApp → local input diagnostics and exact text phrase) → trusted encrypted tunnel → 127.0.0.1:47328 on lab PC → RemoteServer → RemoteSession → CommandRegistry → Jato adapter → unassigned JatoTwin simulation.

- Local mode preserves existing voice, gesture, text and native Windows speech behavior.
- Remote receiver must be deliberately started for an unassigned simulated twin, from the Voice tab. The selected target is pinned. Switching to Local, leaving the Voice tab, changing target, expiry or closing the app revokes the key and closes the listener. Binding a target is not authorized; it is checked at each command and periodically.
- Only PING and exact TEXT operations are implemented; final voice/gesture evidence is a future milestone. The home client can test the home microphone and capture a local camera frame without sending either medium.
- Every request uses a random 256-bit session key, request UUID and timestamp. Session lifetime 30 minutes; timestamps must be within 30 seconds of host time. Replay cache retains up to 4,096 IDs per session; restart when exhausted. Session key is not persisted, and is regenerated each session. An authenticated user with the key can issue allowed simulation text commands; this is not independent human/user authentication.
- Socket listener is bound exclusively to IPv4 localhost and the client connects exclusively to IPv4 localhost. A separate authenticated and encrypted tunnel is required across networks. The JMI wire protocol is not itself encrypted. Never bind it publicly, forward it on a router, or bypass university security.
- Receive failures are not proof that a command failed. Check simulation state before retrying.

## Lab PC installation

Install AJ-M02-S02L4A-Interaction.zip into v2.0 using the established backup and staging workflow. Validate SHA-256, run:

```powershell
python .\tools\python\verify_baseline.py
python .\tools\python\run_jato_twin.py
```

Open Voice, choose Remote receiver instead of Local. Select an **unassigned simulation** with grain, and click Start remote session. Keep the Voice tab open. Copy the target ID, configured port and fresh session key privately. Stop/revoke when done.

## Home client installation

Extract Jyaguchi-JMI-0.3.0.zip separately on the home PC. This independent package contains no family imagery or Jato simulation. Java 21+ and Python are required for launcher. The prebuilt combined JAR includes the client.

```powershell
cd <extracted Jyaguchi-JMI-0.3.0 directory>
python .\tools\python\run_remote_client.py
```

Alternatively (no Python needed for text/connection and Java mic test):

```powershell
java -cp .\lib\jyaguchi-jmi-0.3.0.jar org.jyaguchi.jmi.remote.RemoteClientApp .
```

Home camera test requires Python with OpenCV. If the existing JMI gesture setup is installed in a virtual environment, configure JMI_PYTHON to point to its Python executable on the home PC. This diagnostic only opens a short local camera preview; no image or recording is stored or sent. The microphone button uses Java Sound for a three-second local capture test, not Windows live speech recognition.

## First test (no network configuration)

On the lab PC open the standalone client alongside the app. Use receiver port 47328 and target shown in host panel, paste session key. Click Test connection, then enter "Check status", "Start grinding", "Stop grinding" and click Send text command individually. Observe the host and client response. You do not need to press simulation Start manually. The client uses the same loopback address so no tunnel is required for this same-PC test. 
Using Chrome Remote Desktop to run this test confirms only the host's local transport, not the home PC's microphone/camera.

## Actual home-to-lab connection

Chrome Remote Desktop alone does not establish a network path for our separate JMI client. Use an approved existing SSH service, reached through an authorized university VPN or known approved SSH gateway. Do not enable services or network access without institutional permission.

If SSH access to the lab workstation already exists, run this on the home PC in a terminal, replacing LAB_HOST and USER with your authorized settings:

```powershell
ssh -N -o ExitOnForwardFailure=yes -L 127.0.0.1:47328:127.0.0.1:47328 USER@LAB_HOST
```

Verify the SSH host key against trusted administrative information; keep the terminal open. For a different receiver port, change the second port to the host port (and set the first port in the client). If the home port is occupied, choose another unused home port. This is an example, not a claim that the user's campus firewall permits it.

Open the client on the **home PC, not in the remote desktop**, supply the local tunnel port, target and session key. Test connection, Check status, Start grinding and Stop grinding. Then test home microphone and camera. If access is unavailable, confirm same-PC test first and arrange an authorized network path or a subsequent Jyaguchi-Next Gateway integration. Never expose the JMI application socket on the public Internet.

## Planned stages

S02L4B: authenticated final voice events and live feedback; reuse home recognizer and preserve confidence/authorization. S02L4C: local gesture inference and explicit temporal arming. S02L4D: device discovery, identity and session management. S02L4E: latency, bandwidth and reliability evaluation. S02L4F: Gateway integration. Remote media streaming remains deferred.

The automated test exercises real localhost TCP and application simulator on Linux. Windows live UI, Windows native speech, actual home/lab network, SSH tunnel, home microphone/camera and physical equipment remain unverified. No physical actuation.
