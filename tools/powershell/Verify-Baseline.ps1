param([string]$LegacyDir)
$ErrorActionPreference = 'Stop'
$Root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$Verifier = Join-Path $Root 'tools/python/verify_baseline.py'
$PythonArgs = @($Verifier)
if ($LegacyDir) {
    $PythonArgs += @('--legacy-dir', $LegacyDir)
}
& python @PythonArgs
exit $LASTEXITCODE
