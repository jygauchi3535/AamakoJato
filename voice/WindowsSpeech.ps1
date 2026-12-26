param([ValidateSet('en','ja','auto')][string]$Language='auto',[switch]$Speak,[switch]$SelfTest,[int]$OwnerId=0)
$ErrorActionPreference='Stop'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
[Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)
function Send-Line([string]$Text) {
    [Console]::WriteLine($Text)
    [Console]::Out.Flush()
}
$engine=$null
$tts=$null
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
    $words=[ordered]@{'start grinding'='START';'stop grinding'='STOP';'resume grinding'='RESUME';'new batch'='RESTART';'check status'='STATUS';'stop listening'='OFF'}
    if ($code -eq 'ja') {
        $words=[ordered]@{'運転開始'='START';'運転停止'='STOP';'運転再開'='RESUME';'もう一度'='RESTART';'状態確認'='STATUS';'音声終了'='OFF'}
    }
    foreach ($phrase in $words.Keys) {
        $builder=[System.Speech.Recognition.GrammarBuilder]::new()
        $builder.Culture=$selected.Culture
        $builder.Append([string]$phrase)
        $grammar=[System.Speech.Recognition.Grammar]::new($builder)
        $grammar.Name=$words[$phrase]
        $engine.LoadGrammar($grammar)
    }
    if ($Speak -or $SelfTest) {
        try {
            $tts=[System.Speech.Synthesis.SpeechSynthesizer]::new()
            $v=$tts.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq $code } | Select-Object -First 1
            if ($null -eq $v) { throw 'No matching voice' }
            $tts.SelectVoice($v.VoiceInfo.Name)
        } catch { if ($tts) { $tts.Dispose() }; $tts=$null }
    }
    if ($SelfTest) {
        if ($null -eq $tts) { throw "Self-test requires a matching installed desktop voice. You can still try Test microphone." }
        $wave=[System.IO.MemoryStream]::new()
        try {
            $tts.SetOutputToWaveStream($wave)
            $phrase=if ($code -eq 'ja') { '状態確認' } else { 'check status' }
            $tts.Speak($phrase)
            $tts.SetOutputToNull()
            $wave.Position=0
            $engine.SetInputToWaveStream($wave)
            $sample=$engine.Recognize()
            if ($null -eq $sample -or $sample.Grammar.Name -ne 'STATUS') { throw "Speech loopback did not recognize STATUS." }
            Send-Line "[PASS] Local speech loopback $($selected.Culture.Name) STATUS. No microphone or motor used."
        } finally { $wave.Dispose() }
        return
    }
    if ($tts) { $tts.SetOutputToDefaultAudioDevice() }
    $engine.SetInputToDefaultAudioDevice()
    Send-Line "READY $($selected.Culture.Name) $($null -ne $tts)"
    while ($true) {
        if ($OwnerId -gt 0 -and -not (Get-Process -Id $OwnerId -ErrorAction SilentlyContinue)) { break }
        $r=$engine.Recognize([TimeSpan]::FromSeconds(3))
        if ($null -eq $r) { continue }
        $score=[int][math]::Floor(100*$r.Confidence)
        Send-Line "HEARD $($r.Grammar.Name) $score $($r.Text)"
        $reply=[Console]::ReadLine()
        if ($null -eq $reply -or $reply -eq 'EXIT') { break }
        if ($tts -and $reply -ne '-') {
            $engine.SetInputToNull()
            try { $tts.Speak($reply) } catch { $tts.Dispose();$tts=$null }
            $engine.SetInputToDefaultAudioDevice()
        }
    }
} catch {
    Send-Line ('ERROR '+($_.Exception.Message -replace '[\r\n]+',' '))
    exit 1
} finally {
    if ($engine) { $engine.Dispose() }
    if ($tts) { $tts.Dispose() }
}
