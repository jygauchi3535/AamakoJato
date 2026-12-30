# JMI 0.3.4 additions

Local InteractionPanel supports service-opt-in CommandRegistry.setGesturePreparer.
GesturePlan carries a preview result, a commit/cancel callback, a side-effect-free
validity check, a bounded delay and configured cancellation command IDs. Without
a preparer, ordinary dispatch stays immediate. The arm/temporal/confidence gate
must approve before preparation. The EDT timer uses a monotonic clock, requires
fresh frames and revalidates job, target, arm and service state at commit. It
displays a pinned confirmation and non-modal countdown popup (GUI only);
the user may release the hand, and a configured cancel pose or Cancel button
withdraws the reservation. Disarm, job/target/mode change, camera gap and service
invalidation cancel the reservation. setGestureTrace supplies timing events to
the embedding service. The service still owns state validation, reservation
invalidation, action dispatch and all machinery safety. Remote protocol v3 and
native S02L4D voice sequence are unchanged.

# JMI 0.3.3 additions

Local InteractionPanel supports a service-opt-in CommandRegistry.setVoicePreparer
hook. The service returns a VoicePlan with a preview result, optional commit
supplier and cancellation callback. With spoken replies enabled a deferred plan
only commits on ordered SPEAKING then SPOKEN events for the active listening
session; cancellation, speaker failure/unavailability, missing completion and
a 20-second reply watchdog cancel the plan. A service must validate target and
state at preparation AND commit, keep previews non-actuating and invalidate
reservations on conflicting manual operations. If spoken replies are disabled,
normal dispatch remains immediate. The voice UI does not delay non-deferred
commands (e.g. STOP). setVoiceLifecycle supplies an audio-mute callback and
monotonic elapsed timing trace sink. The hooks run on the Swing EDT. Mic capture
is paused during native TTS; voice STOP cannot interrupt TTS, so an independent
stop control is required. This release does not change remote protocol v3 or
remote client's dispatch ordering.

# JMI 0.3.2 additions

VoiceFeedback is a reusable pinned Swing conversation card. VoiceEngine receives LISTENING, SPEAKING, SPOKEN and TTS_ERROR diagnostics; only HEARD consumes a reply and may dispatch. RemoteProtocol v3 includes a bounded service-generated reply distinct from diagnostic detail. RemoteVoiceReply maps the actual acknowledged outcome to spoken response with no inferred application execution. Both remote versions must match.

# JMI 0.3.1 additions

RemoteProtocol v2 supports PROFILE, VOICE and GESTURE. Authenticate with the existing target-pinned session key. PROFILE retrieves a bounded localized command catalog and thresholds; VOICE carries an exact phrase with confidence and GESTURE an exact category with window score. RemoteSession requires explicit multimodal authorization and rejects low scores; RemoteInput filters final voice and one-shot gated gesture evidence on the client. The medium itself stays local. The old wire version is not compatible.

# JMI 0.3.0 — distributed interaction foundation (S02L4A)

JMI stands for Jyaguchi Multimodal Interaction Framework. Remote interaction is a separate input-source mode, not a digital twin execution mode. Existing local voice, gesture and text controls remain available. New classes in org.jyaguchi.jmi.remote:

- RemoteSession: explicit, target-pinned, 30-minute bearer-capability session; 256-bit random key, 30-second request freshness, bounded replay cache, policy check per request on service execution thread. PING and exact TEXT phrases only in protocol v1. No claimed voice/gesture confidence is accepted over the wire.
- RemoteProtocol: length-prefixed bounded binary request/reply (4,096 bytes), version byte and UTF fields; no Java object deserialization. Client request UUID and wall-clock timestamp; synchronized clocks needed. Unknown operations rejected. 
- RemoteServer: IPv4 loopback only, single bounded connection/request, read timeout, service-supplied serialized executor; no background simulation changes. RemoteClient: loopback-only endpoint for an authenticated, encrypted external tunnel (e.g. SSH local forwarding). The protocol itself is NOT encrypted; do not expose it directly.
- RemoteReceiverPanel: explicit host start/revoke, target/policy callback, status and last response; key not persisted. Embed with the same CommandRegistry as local UI. Call revoke on target changes, exit, and when switching to local; dispose when owner closes.
- RemoteClientApp: connection test, exact text command, visible response and local microphone/camera diagnostics. Voice and gesture remote commands, streaming, automatic discovery, public endpoint and gateway federation are deferred. No host media devices are mounted or virtualized.

The key is a short-lived possession-based authorization capability, not identity proof. A tunnel must be established separately using an authorized access mechanism; do not send session keys through untrusted channels or expose the application port. Do not retry an uncertain command until checking the target state. No real actuator is authorized.

# JMI 0.2.3 — live speech feedback

The local Windows desktop speech adapter emits recognizer-level audio samples (level, 0–100, not recognition confidence), speech detection (speech), tentative and rejected hypotheses (partial, rejected), audio problems (audioProblem), silence/no-match (noMatch) and speech-without-match (noMatchSpeech). Keep the adjacent tools/powershell/WindowsVoice.ps1 and JmiSpeechTelemetry.cs sources together in deployments; PowerShell compiles the C# event bridge at runtime. Only the final heard event requires a reply and can proceed through command authorization. A hypothesis, rejection, level, or activity event must never be dispatched as an intent. The reusable registry policy and explicit test/live modes remain unchanged. Windows runtime validation is pending; Java event transport and UI behavior were verified with synthetic events.

# JMI 0.2.2 — temporal gesture policy and voice diagnostics

The default programmatic GestureGate() remains strict, including its update() API. Use GestureGate(true) for the bounded same-category smoothing used by InteractionPanel. Decision retains the original three-argument constructor and accessors, adding windowScore, qualified and samples; Stage adds RECOVERING, UNSTABLE and STREAM_GAP. Update exhaustive switches when upgrading. The smoothed approval score is the floored window mean, not the lowest individual frame score. The registry threshold is unchanged. See policy constants in GestureGate. Explicit arming, neutral release, fresh frames and application authorization are still required. No physical actuation is authorized. WindowsVoice may now emit a noMatch event on a listening timeout; it never requires a reply and is diagnostic only. Existing voice and text dispatch semantics are unchanged.

# JMI 0.2.1 — interaction policy update

For a local simulation, use `new CommandRegistry(65, handler)` and `setVoiceThreshold(65)` if the service chooses this policy. Defaults remain 85 gesture and 80 voice. The UI controls alter the registry session values within 60–95 and disarm/cancel before changes. Service handlers must apply the same current thresholds and enforce their own authorization. Use `GestureGate.evaluate(..., threshold)` for a stage, hold progress, and optional approved minimum score. The old gesture gate update method preserves its 85% behavior. The classifier confidence is not evidence of authentication.

# Jyaguchi Multimodal Interaction Framework 0.3.0

JMI is a Java 21+ library for reusable local multimodal interfaces. It does
not know about Aamako Jato, JyaPRaS, JyaQuaDB or any specific service.

## Components / dependencies

| Component JAR | Package | Dependencies |
|---|---|---|
| jmi-core | org.jyaguchi.jmi.core | JDK |
| jmi-i18n | org.jyaguchi.jmi.i18n | JDK |
| jmi-deployment | org.jyaguchi.jmi.deployment | JDK |
| jmi-media | org.jyaguchi.jmi.media | JDK; optional Python/OpenCV for camera |
| jmi-voice | org.jyaguchi.jmi.voice | core; optional Windows System.Speech |
| jmi-gesture | org.jyaguchi.jmi.gesture | JDK; optional MediaPipe/OpenCV backend |
| jmi-remote | org.jyaguchi.jmi.remote | core, i18n, media, Swing, JDK networking |
| jmi-ui | org.jyaguchi.jmi.ui | core, i18n, deployment, media, voice, gesture, Swing |
| jyaguchi-platform | org.jyaguchi.platform | JDK; fonts/app language packs for SwingLanguages |

Use the combined `jyaguchi-jmi-0.3.0.jar` OR the component jars, not both.
The deployment profile API from Jyaguchi Platform 0.1 is unchanged; its
SwingLanguages now exposes the selected locale via code(). JMI Preferences
is a separate cross-service store for interaction settings, not authorization.

## Minimal service integration

```java
import org.jyaguchi.jmi.core.CommandRegistry;
import org.jyaguchi.jmi.core.CommandRegistry.*;
import org.jyaguchi.jmi.i18n.Texts;
import org.jyaguchi.jmi.deployment.Preferences;
import org.jyaguchi.jmi.ui.InteractionPanel;
import java.nio.file.Path;
import java.util.Map;

Path jmiRoot = Path.of("jmi"); // resolve from your application configuration
var commands = new CommandRegistry(intent -> {
    // Validate service capability, target, authorization, modality,
    // confidence, and command state *here*, before doing anything.
    if (!"local-demo".equals(intent.target()) || intent.confidence() < 80)
        return new Result(false, "declined", "");
    if ("STATUS".equals(intent.command()))
        return new Result(true, "accepted", "Demo ready");
    return new Result(false, "declined", "");
});
commands.register(new Command("STATUS", Map.of(
    "en","Check status", "ja","状態確認", "ne","अवस्था बताऊ",
    "hi","स्थिति बताओ", "id","Periksa status", "zh-Hans","查看状态")));
var center = new InteractionPanel(jmiRoot,
    new Texts(jmiRoot.resolve("config/languages")),
    new Preferences(Preferences.defaultFile()), commands,
    () -> "en", () -> "local-demo", (component, text) -> {});
// On the Swing EDT, add center to a container; on exit call center.deactivate().
```

- Register intent IDs and locale phrases; English required. IDs are stable,
  independent of user-facing localized labels. Text matching normalizes
  case, outer whitespace and Unicode NFKC; no free-form NLP.
- Each service supplies a policy-aware handler. Registry validates known
  IDs, target presence and range, and never calls the handler for a dry run.
  It does not authorize physical actions. Jato adapter uses the existing
  LocalCommandRouter and blocks bound endpoints; mapped gestures are simulation-only.
- Intent carries target, command, modality, confidence, test and language.
  Result exposes localized status key, detail and optional spoken reply.
  Use status keys from the supplied packs, or extend all six with identical keys.
  Application detail and spoken reply are the service's responsibility.
- Call on EDT: translate() after language change, targetChanged() when
  target changes, deactivate() when hidden/closed. Voice worker and camera
  callbacks are generation-scoped; stale results are ignored.
- Inject VoiceEngine and CameraProbe through the second InteractionPanel
  constructor to add a local backend, mock tests or alternative OS support.
  CameraProbe only tests camera availability. The new GestureStream interface
  provides continuous preview and inference; GestureEngine is the legacy SPI.
- The default Windows adapter uses a service-supplied base64 UTF-8 exact
  grammar, no hardcoded Jato actions. OFF is reserved for stopping listening.
- Shared preferences use JMI_HOME or user home; optionally pass a service
  specific file. Do not put authentication secrets or sensitive content there.
  Applications should avoid concurrent writes to the same preferences file.

## Build and verify

Run `python tools/python/build_jmi.py` at the framework root. JDK 21+ and
Python 3, no Gradle or internet needed. Source (including platform) and binary
JARs are included. The script builds the jars and runs the headless test using
the combined JAR rather than application classes. Camera OpenCV is only
needed for real hardware testing, not for building or running the verifier.

## Live AI gesture adapter (v0.2.0)

`GestureStream` provides a sequence of image, category, confidence, FPS and AI
readiness frames. The default InteractionPanel constructor uses MediaPipeStream.
The older injectable CameraProbe constructor retains one-frame diagnostics for
compatibility. Inject a GestureStream as the final argument to the extended
constructor for a different local AI backend. This backend must deliver current,
ordered frames and expose a cancellable process to the host.

Register application mappings after intent registration:
```java
commands.registerGesture("Thumb_Up", "STATUS");
```
The library only dispatches mapped categories with an explicitly armed
session, ≥85 score, at least 5 samples over ≥850 ms, and neutral release between
commands. An application's handler must still authorize its target, modality
and state. No camera bytes are stored or networked. The default live stream
uses MediaPipe's trained gesture classifier. Configure the backend with
`python tools/python/setup_gesture.py` (from JMI root); it creates a local
virtual environment and downloads the official model. Then launch normally.
Without the optional AI dependencies, the library can still build and test.
The legacy GestureEngine interface is retained; new integrations should use
GestureStream for live video. Heads, swipes and body gestures are not supported.
