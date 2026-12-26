# S02L1 · Local Windows voice control

Use Windows PowerShell 5.1 and an installed English or Japanese System.Speech desktop recognizer. No cloud client, recording files or network service. A matching synthesis voice is optional for replies. The language menu is independent of recognition. Auto tries English first, then Japanese.

1. From the project root v2.0 run powershell.exe -NoProfile -File .\voice\WindowsSpeech.ps1 -Language auto -SelfTest for optional local synthesized speech loopback. This test needs a matching voice. It never requests a microphone or sends commands.
2. Start the ordinary JatoTwin launcher. Select Operation & Simulation > Voice and choose an unassigned simulation. Set the default Windows input, grant desktop microphone access, and use headphones to reduce grinding noise.
3. Click Test microphone. Wait for TEST and say Check status or 状態確認. This mode never dispatches. Click Mic off before starting Listen.
4. Listen stays active on this tab for the pinned twin. No wake word. Speak one phrase at a time and wait for the reply. The adapter pauses recognition during spoken feedback. Use the dashboard Stop button if needed. Mic off, switching pages or changing twins ends listening without stopping a running simulation.
5. English / Japanese phrases, in order:
   - Start grinding / 運転開始 · start or resume
   - Stop grinding / 運転停止 · stop the virtual batch
   - Resume grinding / 運転再開 · resume paused batch
   - New batch / もう一度 · restart a completed batch
   - Check status / 状態確認 · remaining kg and rpm
   - Stop listening / 音声終了 · release microphone
6. The recognizer matches a limited grammar. Confidence is a score, not a calibrated probability. Thresholds 80 for ordinary commands, 55 for simulated stop and 65 for mic off are provisional. Test in a quiet room. The application logs command events locally. Physical and bound demo targets are excluded. Never use speech as a safety stop.

If recognition is unavailable, check Windows speech language resources for the chosen language and the default desktop recording device. A display language alone may not include a desktop recognizer. If the application reports a script error, run the self-test in Windows PowerShell to see the native diagnostic. Do not change execution policy. The Java verification suite covers dispatch and UI, not Windows audio.
