# JMI 0.1.0 / AJ-M02-S02L2 verification

Baseline: AJ-M02-S02L1-Voice.zip

SHA-256: a34d497cdffa319160c13a46275465a12dd1066f4143aabe651af1ba96a04eae

All 136 baseline files retained; 16 modified. No baseline files removed.

Private family recording still image SHA-256 (unchanged): 131489b9320fab0a1f2e9de2faa369ac16b399acab98ef563134fb34efa0c475

Changed baseline files:
- README.md
- build.gradle
- config/project.json
- tools/python/run_jato_twin.py
- ui/src/main/java/org/jyaguchi/jato/ui/FleetConsole.java
- ui/src/main/java/org/jyaguchi/jato/ui/JatoTwinApp.java
- ui/src/main/java/org/jyaguchi/jato/ui/WorkspaceNavigator.java
- ui/src/main/java/org/jyaguchi/jato/ui/LocalUI.java
- config/languages/id.txt
- config/languages/hi.txt
- config/languages/ne.txt
- config/languages/en.txt
- config/languages/zh-Hans.txt
- config/languages/ja.txt
- platform/src/main/java/org/jyaguchi/platform/SwingLanguages.java
- ui/src/main/java/org/jyaguchi/jato/ui/VoicePanel.java

## Verification

- AJ-M00/M01 baseline: 15/15 pass; historical source bytes not supplied.
- Independent JMI from combined JAR: 30/30 pass.
- Jato preview: 67/67 pass.
- Fleet / design / audio synthesis / routed commands: 205/205 pass.
- Six language and font checks: zero missing glyph checks for existing packs.
- Portable profile verification passed.
- Java compilation passed (OpenJDK 21, Linux).
- Headless rendering inspected; sidebar clipping corrected.
- Physical actuation flag remains false.

No hardware was connected. Real Windows speech, sound, camera, OpenCV installation, touch and accessibility, all translations' native-speaker review and network/mMTC integration are not validated. Gesture engine is an interface only.
