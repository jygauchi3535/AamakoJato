# Jyaguchi Multimodal Interaction Framework 0.1.0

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
| jmi-gesture | org.jyaguchi.jmi.gesture | JDK (SPI only) |
| jmi-ui | org.jyaguchi.jmi.ui | core, i18n, deployment, media, voice, Swing |
| jyaguchi-platform | org.jyaguchi.platform | JDK; fonts/app language packs for SwingLanguages |

Use the combined `jyaguchi-jmi-0.1.0.jar` OR the component jars, not both.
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
  LocalCommandRouter and blocks bound endpoints and gesture dispatch.
- Intent carries target, command, modality, confidence, test and language.
  Result exposes localized status key, detail and optional spoken reply.
  Use status keys from the supplied packs, or extend all six with identical keys.
  Application detail and spoken reply are the service's responsibility.
- Call on EDT: translate() after language change, targetChanged() when
  target changes, deactivate() when hidden/closed. Voice worker and camera
  callbacks are generation-scoped; stale results are ignored.
- Inject VoiceEngine and CameraProbe through the second InteractionPanel
  constructor to add a local backend, mock tests or alternative OS support.
  CameraProbe only tests camera availability. GestureEngine is a future
  detection SPI and is not connected to dispatch.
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
