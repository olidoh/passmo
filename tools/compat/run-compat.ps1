# Vergleicht den neuen Rechenkern mit dem Original-JAR und erzeugt die Referenzwerte.
# Das Original-JAR muss dazu lokal vorliegen; es ist nicht Teil des Repositorys.
param(
    [string]$OriginalJar = "$PSScriptRoot\..\..\originals\original-2.3.2.jar",
    [long]$Count = 2000000
)
$ErrorActionPreference = 'Stop'
$jdk = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin'
$root = Resolve-Path "$PSScriptRoot\..\.."
$out = Join-Path $env:TEMP 'passmo-compat'
Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory $out | Out-Null

$core = "$root\core\src\main\java\de\modapp\pass\core\PasswordModifier.java"
& "$jdk\javac.exe" -encoding UTF-8 -nowarn -cp $OriginalJar -d $out $core "$PSScriptRoot\Gui.java" "$PSScriptRoot\OriginalComparison.java"
if ($LASTEXITCODE -ne 0) { throw 'Kompilieren fehlgeschlagen' }

$vectors = "$root\core\src\test\resources\original-vectors.csv"
New-Item -ItemType Directory -Force (Split-Path $vectors) | Out-Null
& "$jdk\java.exe" -cp "$out;$OriginalJar" OriginalComparison $Count $vectors
exit $LASTEXITCODE
