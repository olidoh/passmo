# Erhoeht die Version der Android-App und der Windows-App gemeinsam.
#   .\tools\version-erhoehen.ps1               -> 5.0.0 (16) wird 5.0.1 (17)
#   .\tools\version-erhoehen.ps1 -Name 5.1.0   -> versionName 5.1.0, versionCode +1
param([string]$Name)
$ErrorActionPreference = 'Stop'
$enc = New-Object Text.UTF8Encoding $false
$root = Resolve-Path "$PSScriptRoot\.."
$gradle = "$root\android\app\build.gradle.kts"
$text = [IO.File]::ReadAllText($gradle, $enc)

$code = [int]([regex]::Match($text, 'versionCode\s*=\s*(\d+)').Groups[1].Value)
$old = [regex]::Match($text, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
if (-not $Name) {
    $parts = $old.Split('.')
    $parts[-1] = [string]([int]$parts[-1] + 1)
    $Name = $parts -join '.'
}
$text = [regex]::Replace($text, 'versionCode\s*=\s*\d+', "versionCode = $($code + 1)")
$text = [regex]::Replace($text, 'versionName\s*=\s*"[^"]+"', "versionName = `"$Name`"")
[IO.File]::WriteAllText($gradle, $text, $enc)

Write-Host "Android: $old ($code) -> $Name ($($code + 1))"
Write-Host "Commit-Vorschlag: Version $Name ($($code + 1))"
