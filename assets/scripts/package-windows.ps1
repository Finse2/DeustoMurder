$ErrorActionPreference = 'Stop'
try {
    Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
    . (Join-Path $PSScriptRoot 'jdk.ps1')
    $Root = (Get-Location).Path
    $AppName = 'DeustoMurder'
    $Version = if ($env:APP_VERSION) { $env:APP_VERSION } else { '1.0.0' }
    foreach ($required in @('innerProy/ressources/DefaultProfile.jpg','innerProy/ressources/CinematicMenu/MainMenuBackground.png','innerProy/ressources/deustomurder_logo.png','innerProy/src/game/achievements/data/AchievementsCatalog.csv')) {
        if (-not (Test-Path -LiteralPath $required -PathType Leaf) -or (Get-Item -LiteralPath $required).Length -eq 0) { throw "Missing $required. Build from the full repository, not a shallow copy." }
    }
    foreach ($folder in @('innerProy/ressources/cardAspects','innerProy/ressources/RomsLook')) {
        if (-not (Test-Path -LiteralPath $folder -PathType Container)) { throw "Missing resource directory $folder" }
    }
    $Rqlite = $env:RQLITED_PATH
    if (-not $Rqlite) {
        $Found = Get-Command rqlited.exe -ErrorAction SilentlyContinue
        if ($Found) { $Rqlite = $Found.Source }
        else {
            $Candidates = @(
                (Join-Path $env:USERPROFILE '.deustomurder/rqlite/rqlited.exe'),
                (Join-Path $Root 'rqlite-achievement-test/rqlited.exe'),
                (Join-Path $Root 'rqlite-admin-achievement-test/rqlited.exe')
            )
            $Rqlite = $Candidates | Where-Object { Test-Path -LiteralPath $_ -PathType Leaf } | Select-Object -First 1
        }
    }
    if (-not $Rqlite -or -not (Test-Path -LiteralPath $Rqlite -PathType Leaf)) { throw 'Set RQLITED_PATH to rqlited.exe (e.g. extracted from the official rqlite v10.6.5 release ZIP).' }
    $Rqlite = (Resolve-Path -LiteralPath $Rqlite).Path
    & $Rqlite -version
    if ($LASTEXITCODE -ne 0) { throw 'Cannot run rqlited.exe on this build machine.' }
    & (Join-Path $PSScriptRoot 'build.ps1')
    $Package = Join-Path $Root 'build/appbuilder/package'
    $InputDir = Join-Path $Package 'input'
    $Runtime = Join-Path $Package 'runtime'
    $Out = Join-Path $Root 'dist/windows'
    $AppOut = Join-Path $Out 'app'
    $InstallerOut = Join-Path $Out 'installer'
    foreach ($dir in @($Package,$Out)) { if (Test-Path -LiteralPath $dir) { Remove-Item -LiteralPath $dir -Recurse -Force } }
    foreach ($dir in @((Join-Path $InputDir 'innerProy/src/game/achievements/data'),(Join-Path $InputDir 'native'),$AppOut,$InstallerOut)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
    Copy-Item -Path 'lib/*.jar' -Destination $InputDir
    Invoke-Jdk 'jar' @('--create','--file',(Join-Path $InputDir 'DeustoMurder.jar'),'-C','build/appbuilder/classes','.')
    Copy-Item -LiteralPath 'innerProy/ressources' -Destination (Join-Path $InputDir 'innerProy/ressources') -Recurse -Force
    Copy-Item -Path 'innerProy/src/game/achievements/data/*.csv' -Destination (Join-Path $InputDir 'innerProy/src/game/achievements/data')
    # Bluetooth helpers must be next to the packaged main JAR (AppPaths.root()).
    $BluetoothDir = Join-Path $InputDir 'tools/bluetooth'
    New-Item -ItemType Directory -Path $BluetoothDir -Force | Out-Null
    foreach ($helper in @('ble_bridge.py','check_requirements.py','setup-macos.sh','setup-windows.ps1','diagnose_winrt.py')) {
        $source = Join-Path $Root "tools/bluetooth/$helper"
        if (-not (Test-Path -LiteralPath $source -PathType Leaf) -or (Get-Item -LiteralPath $source).Length -eq 0) { throw "Missing Bluetooth helper: $helper" }
        Copy-Item -LiteralPath $source -Destination $BluetoothDir -Force
    }
    Copy-Item -LiteralPath $Rqlite -Destination (Join-Path $InputDir 'native/rqlited.exe')
    if (Test-Path 'LICENSE') { Copy-Item -LiteralPath 'LICENSE' -Destination (Join-Path $InputDir 'DeustoMurder-LICENSE.txt') }
    if ($env:RQLITE_LICENSE_PATH) { Copy-Item -LiteralPath $env:RQLITE_LICENSE_PATH -Destination (Join-Path $InputDir 'native/RQLITE-LICENSE.txt') }
    Invoke-Jdk 'jlink' @('--add-modules','java.se,jdk.crypto.ec,jdk.unsupported,jdk.charsets,jdk.localedata','--output',$Runtime,'--strip-debug','--no-header-files','--no-man-pages')
    Invoke-Jdk 'jpackage' @('--type','app-image','--dest',$AppOut,'--name',$AppName,'--app-version',$Version,'--vendor','DeustoMurder','--description','Multiplayer detective game','--input',$InputDir,'--main-jar','DeustoMurder.jar','--main-class','app.Main','--runtime-image',$Runtime,'--icon',(Join-Path $Root 'assets/branding/DeustoMurder.ico'),'--java-options','-Ddeustomurder.packaged=true')
    $AppFolder = Join-Path $AppOut $AppName
    $Zip = Join-Path $Out 'DeustoMurder-Windows.zip'
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::CreateFromDirectory($AppFolder,$Zip,[IO.Compression.CompressionLevel]::Optimal,$true)
    Write-Host "Portable EXE: $AppFolder\DeustoMurder.exe`nZIP: $Zip"
    $Wix = (Get-Command wix.exe -ErrorAction SilentlyContinue) -or ((Get-Command candle.exe -ErrorAction SilentlyContinue) -and (Get-Command light.exe -ErrorAction SilentlyContinue))
    if ($Wix) {
        try { Invoke-Jdk 'jpackage' @('--type','exe','--dest',$InstallerOut,'--name',$AppName,'--app-version',$Version,'--app-image',$AppFolder,'--win-dir-chooser','--win-menu','--win-shortcut') }
        catch { Write-Warning "Installer creation failed: $_. Portable application is still available." }
    } else { Write-Host 'WiX not detected; optional installer skipped.' }
} catch { Write-Error $_ -ErrorAction Continue; exit 1 }
