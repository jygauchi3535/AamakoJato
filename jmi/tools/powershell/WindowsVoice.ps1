param([ValidateSet('en','ja','auto')][string]$Language='auto',[switch]$Speak,[int]$OwnerId=0,[string]$Grammar64="")
$ErrorActionPreference='Stop'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
[Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)
function Send-Line([string]$Text) {
    [Console]::WriteLine($Text)
    [Console]::Out.Flush()
}
$engine=$null
$tts=$null
$telemetry=$null
try {
    Add-Type -AssemblyName System.Speech
    $all=@([System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers())
    $selected=$null
    foreach ($code in @('en','ja')) {
        if ($Language -ne 'auto' -and $code -ne $Language) { continue }
        $selected=$all | Where-Object { $_.Culture.TwoLetterISOLanguageName -eq $code } | Select-Object -First 1
        if ($null -ne $selected) { break }
    }
    if ($null -eq $selected) { throw "No matching desktop speech recognizer. Install English or Japanese Speech in Windows language options, then retry Auto." }
    $engine=[System.Speech.Recognition.SpeechRecognitionEngine]::new($selected)
    if ([string]::IsNullOrWhiteSpace($Grammar64)) { throw 'No application command grammar supplied' }
    $words=[ordered]@{}
    $decoded=[System.Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($Grammar64))
    foreach ($line in ($decoded -split "`n")) {
        $fields=$line -split "`t",2
        if ($fields.Count -ne 2 -or $fields[0] -notmatch '^[A-Z][A-Z0-9_]{0,39}$' -or -not $fields[1]) { throw 'Invalid command grammar' }
        $words.Add($fields[1],$fields[0])
    }
    foreach ($phrase in $words.Keys) {
        $builder=[System.Speech.Recognition.GrammarBuilder]::new()
        $builder.Culture=$selected.Culture
        $builder.Append([string]$phrase)
        $grammar=[System.Speech.Recognition.Grammar]::new($builder)
        $grammar.Name=$words[$phrase]
        $engine.LoadGrammar($grammar)
    }
    if ($Speak) {
        try {
            $tts=[System.Speech.Synthesis.SpeechSynthesizer]::new()
            $v=$tts.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq $code } | Select-Object -First 1
            if ($null -eq $v) { throw 'No matching voice' }
            $tts.SelectVoice($v.VoiceInfo.Name)
        } catch { if ($tts) { $tts.Dispose() }; $tts=$null }
    }
    if ($tts) {
        try { $tts.SetOutputToDefaultAudioDevice() }
        catch { $tts.Dispose(); $tts=$null }
    }
    $engine.SetInputToDefaultAudioDevice()
    # Single-utterance asynchronous recognition makes audio and speech events observable.
    # These are pacing choices for local simulation, not measured accuracy settings.
    $engine.InitialSilenceTimeout=[TimeSpan]::FromSeconds(6)
    $engine.BabbleTimeout=[TimeSpan]::FromSeconds(6)
    $engine.EndSilenceTimeout=[TimeSpan]::FromMilliseconds(500)
    $engine.EndSilenceTimeoutAmbiguous=[TimeSpan]::FromMilliseconds(900)
    $helper=Join-Path $PSScriptRoot 'JmiSpeechTelemetry.cs'
    $speechAssembly=[System.Speech.Recognition.SpeechRecognitionEngine].Assembly.Location
    Add-Type -TypeDefinition ([System.IO.File]::ReadAllText($helper)) -ReferencedAssemblies @('System.dll',$speechAssembly)
    $telemetry=[Jyaguchi.Jmi.Voice.SpeechTelemetry]::new($engine)
    Send-Line "READY $($selected.Culture.Name) $($null -ne $tts)"
    while ($true) {
        if ($OwnerId -gt 0 -and -not (Get-Process -Id $OwnerId -ErrorAction SilentlyContinue)) { break }
        Send-Line "LISTENING"
        $r=$telemetry.RecognizeOnce()
        if ($null -eq $r) {
            if ($telemetry.SpeechSeen) { Send-Line "NO_MATCH_SPEECH $($selected.Culture.Name)" }
            else { Send-Line "NO_MATCH $($selected.Culture.Name)" }
            continue
        }
        $score=[int][math]::Floor(100*$r.Confidence)
        Send-Line "HEARD $($r.Grammar.Name) $score $($r.Text)"
        $reply=[Console]::ReadLine()
        if ($null -eq $reply -or $reply -eq 'EXIT') { break }
        if ($tts -and $reply -ne '-') {
            $engine.SetInputToNull()
            Send-Line "SPEAKING"
            try {
                $tts.Speak($reply)
                Send-Line "SPOKEN"
            } catch {
                Send-Line "TTS_ERROR"
                $tts.Dispose();$tts=$null
            } finally {
                # Reattach only after synthesis returns, avoiding self-recognition.
                $engine.SetInputToDefaultAudioDevice()
            }
        }
    }
} catch {
    Send-Line ('ERROR '+($_.Exception.Message -replace '[\r\n]+',' '))
    exit 1
} finally {
    if ($telemetry) { $telemetry.Dispose() }
    if ($engine) { $engine.Dispose() }
    if ($tts) { $tts.Dispose() }
}
