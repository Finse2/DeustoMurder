# Downloads libGDX from Maven Central (checking each SHA-1), compiles and starts the simulation.
# Extra arguments go to the program, for example: .\run.ps1 --play
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$repo = 'https://repo.maven.apache.org/maven2'
New-Item -ItemType Directory -Force lib | Out-Null

foreach ($line in Get-Content deps.txt) {
    if ($line -match '^\s*(#|$)') { continue }
    $group, $artifact, $version, $classifier = ($line -replace '\{natives\}', 'natives-windows').Split(':')
    $file = if ($classifier) { "$artifact-$version-$classifier.jar" } else { "$artifact-$version.jar" }
    if (Test-Path "lib/$file") { continue }
    $url = "$repo/$($group.Replace('.', '/'))/$artifact/$version/$file"
    Write-Host "Descargando $file"
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile "lib/$file.part"
    $expected = (Invoke-WebRequest -UseBasicParsing -Uri "$url.sha1").Content.ToString().Substring(0, 40)
    $actual = (Get-FileHash -Algorithm SHA1 "lib/$file.part").Hash.ToLower()
    if ($expected -ne $actual) { Remove-Item "lib/$file.part"; throw "SHA-1 incorrecto en $file" }
    Move-Item "lib/$file.part" "lib/$file"
}

if (Test-Path build/classes) { Remove-Item -Recurse -Force build/classes }
$sources = (Get-ChildItem src -Recurse -Filter *.java).FullName
javac -encoding UTF-8 --release 17 -cp 'lib/*' -d build/classes $sources
if ($LASTEXITCODE -ne 0) { throw 'La compilación ha fallado.' }
java --enable-native-access=ALL-UNNAMED -cp 'build/classes;lib/*' deustomurder.gdx.DesktopLauncher @args
