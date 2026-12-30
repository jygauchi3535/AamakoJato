# PowerShell 5.1 wrapper. Pass command and flags exactly as documented.
$ErrorActionPreference = 'Stop'
$Python = Get-Command python -ErrorAction Stop
& $Python.Source (Join-Path $PSScriptRoot 'aj_cps.py') @args
exit $LASTEXITCODE
