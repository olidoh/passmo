# Baut die Windows-Version als eigenstaendigen Ordner samt Java-Laufzeit.
# Benoetigt ein JDK ab Version 17 (JAVA_HOME oder der unten stehende Standardpfad).
$ErrorActionPreference = 'Stop'
$jdk = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin" } else { 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin' }
$root = Resolve-Path "$PSScriptRoot\.."
$build = "$root\build\windows"
$version = '3.2.0'

Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory "$build\classes", "$build\testclasses", "$build\input" | Out-Null

$sources = Get-ChildItem "$root\core\src\main\java", "$root\desktop\src\main\java" -Recurse -Filter *.java | ForEach-Object { $_.FullName }

& "$jdk\javac.exe" -encoding UTF-8 --release 17 -d "$build\classes" $sources
if ($LASTEXITCODE -ne 0) { throw 'Kompilieren fehlgeschlagen' }

# Ohne bestandenen Kompatibilitaetstest wird nichts ausgeliefert.
& "$jdk\javac.exe" -encoding UTF-8 --release 17 -cp "$build\classes" -d "$build\testclasses" `
    "$root\core\src\test\java\de\modapp\pass\core\CoreCompatibilityTest.java"
if ($LASTEXITCODE -ne 0) { throw 'Test kompilieren fehlgeschlagen' }
& "$jdk\java.exe" -cp "$build\classes;$build\testclasses;$root\core\src\test\resources" de.modapp.pass.core.CoreCompatibilityTest
if ($LASTEXITCODE -ne 0) { throw 'Kompatibilitaetstest fehlgeschlagen' }

Copy-Item "$PSScriptRoot\resources\passmo.png" "$build\classes\passmo.png"
# Einzige Quelle der Versionsnummer: $version oben. Die App zeigt sie unter Hilfe > Info an.
[IO.File]::WriteAllText("$build\classes\version.properties", "version=$version`n")
& "$jdk\jar.exe" --create --file "$build\input\passmo.jar" --main-class de.modapp.pass.desktop.PassMoDesktop -C "$build\classes" .
if ($LASTEXITCODE -ne 0) { throw 'JAR fehlgeschlagen' }

& "$jdk\jpackage.exe" --type app-image --name 'Passwort Modifizierer' --app-version $version `
    --input "$build\input" --main-jar passmo.jar `
    --add-modules java.base,java.desktop,java.datatransfer `
    --icon "$PSScriptRoot\resources\passmo.ico" --dest "$build\image"
if ($LASTEXITCODE -ne 0) { throw 'jpackage fehlgeschlagen' }

Compress-Archive -Path "$build\image\Passwort Modifizierer" -DestinationPath "$root\build\Passwort_Modifizierer_$version`_Windows.zip" -Force
Write-Host "Fertig: build\Passwort_Modifizierer_$version`_Windows.zip"
