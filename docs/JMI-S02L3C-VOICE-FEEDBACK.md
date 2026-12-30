# AJ-M02-S02L3C — Live voice feedback

Aamako Jato 2.0.0-dev.22 / JMI 0.2.3. Local simulation only.

## Test on Windows 11

1. Close the application before installing the update. Start from the repository root with `python tools/python/run_jato_twin.py`.
2. In Smart Interaction Center, select a local SIMULATION target with grain loaded and English voice recognition. Use **Test speech only** first; it cannot execute commands. Temporarily leave Speak replies off.
3. Wait for the listening status. Speak "Start grinding" once, normally, and pause. Watch these independent indicators:

| Indicator | Interpretation |
|---|---|
| Live recognizer microphone level / Peak | Audio level from the speech recognizer, not a confidence percentage. |
| Waiting for level data / No recent level sample | No current audio level sample; check recognizer and input. |
| Speech detected | The recognizer detected speech activity. |
| Tentative phrase | A provisional hypothesis; may be inaccurate and never executes. |
| Speech heard — recognition rejected / Speech was captured, but no command matched | Speech activity happened but did not yield an accepted phrase. |
| Final recognized phrase | A final phrase and confidence. |
| Command result | Accepted, below threshold, test-only, or another policy/state rejection. |

4. Stop the test and click **Start voice control (simulation)**. Wait for Listening, then say "Start grinding". A recognized and authorized command at or above the configured confidence threshold (65% by default in Jato) starts the selected simulation without pressing the manual Start button. Say "Stop grinding" to test stopping. The command must be supported by the selected target and state; an empty hopper must be reloaded first.
5. Enable Speak replies after confirming microphone recognition. The playback test tests output, not speech recognition.

## If recognition is not working

- If level changes but speech is not detected, check input quality, ambient noise, distance and selected microphone.
- If speech is detected but there is no final match, check selected voice language, installed desktop recognition engine, phrase and accent. Partial/rejected hypotheses are not arbitrary dictation and may be absent.
- If no level samples arrive, inspect Windows Settings > System > Sound > Input, the default recording device, Privacy & security > Microphone (desktop app access), and the recognizer error/status.
- If a final phrase arrives but the simulation remains stopped, examine the command result, target, mode, hopper and configured confidence. Do not bypass the command gate.
- The separate microphone test uses a different Java audio path; it does not prove the Windows recognition engine works.

In Windows PowerShell 5.1, check installed desktop recognizers:

```powershell
Add-Type -AssemblyName System.Speech
[System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers() |
    Select-Object Name, Culture, Id
```

Optional independent backend diagnostic, from the Aamako Jato repository root. It has no simulator command connection:

```powershell
$g = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("START`tStart grinding`nSTOP`tStop grinding"))
powershell.exe -NoProfile -File .\jmi\tools\powershell\WindowsVoice.ps1 -Language en -Grammar64 $g
```

Report the READY, LEVEL, SPEECH, PARTIAL, REJECTED, HEARD, NO_MATCH_SPEECH or ERROR lines (there may be no partial hypothesis). After a HEARD line, type a hyphen and press Enter to continue, or EXIT to finish. Ctrl+C stops the diagnostic. Do not run it concurrently with live Jato listening.

No cloud audio or new physical actuation. The speech service uses Windows desktop System.Speech and a C# event bridge compiled at launch. The verification in this release is Linux/headless and synthetic; the native Windows helper, real microphone accuracy and speaker response remain unverified. If an Add-Type or recognition initialization error appears, report it verbatim.
