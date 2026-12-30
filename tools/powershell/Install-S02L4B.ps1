# PowerShell 5.1: run from an extracted S02L4B package, not the active tree.
param([Parameter(Mandatory=$true)][string]$ProjectRoot)
$ErrorActionPreference = 'Stop'
$source = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$root = [IO.Path]::GetFullPath((Resolve-Path -LiteralPath $ProjectRoot).Path)
if ($root.TrimEnd('\') -eq $source.TrimEnd('\')) { throw 'Use a separate staging directory.' }
$version = (Get-Content -LiteralPath (Join-Path $root 'config\project.json') -Raw | ConvertFrom-Json).version
if ($version -ne '2.0.0-dev.23') { throw "Expected S02L4A 2.0.0-dev.23, got $version. Stop and verify baseline." }
$manifest = Get-Content -LiteralPath (Join-Path $source 'tools\powershell\S02L4B-update.json') -Raw | ConvertFrom-Json
$backup = Join-Path $root ('backups\AJ-M02-S02L4B-' + (Get-Date -Format 'yyyyMMddTHHmmssfff'))
function SafePath([string]$base, [string]$rel) {
    if ($rel -notmatch '^[A-Za-z0-9_./-]+$' -or $rel -match '(^|/)\.\.(/|$)' -or $rel.StartsWith('/')) { throw "Invalid manifest path: $rel" }
    $dest = [IO.Path]::GetFullPath((Join-Path $base $rel))
    if (-not $dest.StartsWith(($base.TrimEnd('\') + '\'),[StringComparison]::OrdinalIgnoreCase)) { throw "Unsafe path: $rel" }
    $dest
}
# Preflight all source and destination hashes before changing anything.
foreach ($item in $manifest.files) {
    $src = SafePath $source $item.path
    $dst = SafePath $root $item.path
    if (!(Test-Path -LiteralPath $src -PathType Leaf) -or (Get-FileHash -LiteralPath $src -Algorithm SHA256).Hash -ne $item.after) { throw "Release payload mismatch: $($item.path)" }
    if ($null -ne $item.before) {
        if (!(Test-Path -LiteralPath $dst -PathType Leaf) -or (Get-FileHash -LiteralPath $dst -Algorithm SHA256).Hash -ne $item.before) { throw "Local baseline differs: $($item.path). No files changed." }
    } elseif (Test-Path -LiteralPath $dst) { throw "New path already exists: $($item.path). No files changed." }
}
New-Item -ItemType Directory -Path $backup | Out-Null
foreach ($item in $manifest.files) {
    if ($null -ne $item.before) {
        $prior = SafePath $backup $item.path
        New-Item -ItemType Directory -Path (Split-Path $prior) -Force | Out-Null
        Copy-Item -LiteralPath (SafePath $root $item.path) -Destination $prior
    }
}
$changed = New-Object System.Collections.Generic.List[object]
try {
    foreach ($item in $manifest.files) {
        $dst = SafePath $root $item.path
        New-Item -ItemType Directory -Path (Split-Path $dst) -Force | Out-Null
        $changed.Add($item)
        Copy-Item -LiteralPath (SafePath $source $item.path) -Destination $dst -Force
        if ((Get-FileHash -LiteralPath $dst -Algorithm SHA256).Hash -ne $item.after) { throw "Installed hash mismatch: $($item.path)" }
    }
} catch {
    Write-Warning 'Install interrupted. Attempting rollback of touched files.'
    foreach ($item in $changed) {
        $dst = SafePath $root $item.path
        if ($null -ne $item.before) { Copy-Item -LiteralPath (SafePath $backup $item.path) -Destination $dst -Force }
        elseif (Test-Path -LiteralPath $dst) { Remove-Item -LiteralPath $dst -Force }
    }
    throw
}
Write-Host "S02L4B installed. Backup: $backup"
Write-Host 'Run verify_baseline.py and run_jato_twin.py --verify-only before launch.'
