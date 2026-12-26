param([ValidateSet('en','ja')][string]$Language='en')
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Speech
$tts=[System.Speech.Synthesis.SpeechSynthesizer]::new()
try {
    $v=$tts.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq $Language } | Select-Object -First 1
    if (-not $v) { throw 'No matching installed desktop voice' }
    $tts.SelectVoice($v.VoiceInfo.Name)
    $tts.SetOutputToDefaultAudioDevice()
    if ($Language -eq 'ja') { $tts.Speak('これはスピーカーのテストです。') } else { $tts.Speak('This is a speaker test.') }
} finally { $tts.Dispose() }
