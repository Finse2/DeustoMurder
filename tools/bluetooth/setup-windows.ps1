$ErrorActionPreference = 'Stop'
$Venv = Join-Path $env:USERPROFILE '.deustomurder/ble-venv'
$Python = Join-Path $Venv 'Scripts/python.exe'
$Check = Join-Path $PSScriptRoot 'check_requirements.py'

if (Test-Path -LiteralPath $Python -PathType Leaf) {
    & $Python $Check
    if ($LASTEXITCODE -eq 0) {
        Write-Host 'Bluetooth requirements already installed.'
        exit 0
    }
}

$Launcher = Get-Command py.exe -ErrorAction SilentlyContinue
if (-not $Launcher) {
    foreach ($candidate in @("$env:LOCALAPPDATA\Programs\Python\Launcher\py.exe", "$env:WINDIR\py.exe")) {
        if (Test-Path -LiteralPath $candidate -PathType Leaf) {
            $Launcher = Get-Item -LiteralPath $candidate
            break
        }
    }
}
if (-not $Launcher) { throw 'Install Python 3.12 and the Python launcher, then retry Bluetooth.' }
$LauncherPath = if ($Launcher.Source) { $Launcher.Source } else { $Launcher.FullName }

if (-not (Get-Command git.exe -ErrorAction SilentlyContinue)) {
    foreach ($candidate in @("$env:ProgramFiles\Git\cmd", "$env:LOCALAPPDATA\Programs\Git\cmd")) {
        if (Test-Path -LiteralPath (Join-Path $candidate 'git.exe')) {
            $env:PATH = "$candidate;$env:PATH"
            break
        }
    }
}
if (-not (Get-Command git.exe -ErrorAction SilentlyContinue)) { throw 'Install Git, then retry Bluetooth.' }

& $LauncherPath -3.12 -m venv $Venv
if ($LASTEXITCODE -ne 0) { throw 'Install Python 3.12 (64 bit) and the Python launcher first.' }
& $Python -m pip --disable-pip-version-check install 'bleak==1.1.1' 'bless @ git+https://github.com/kevincar/bless.git@55a1549742f02d160d40a34284b524c497e02420' --upgrade --force-reinstall
if ($LASTEXITCODE -ne 0) { throw 'Bluetooth dependency installation failed.' }
& $Python -m pip check
if ($LASTEXITCODE -ne 0) { throw 'Bluetooth dependency compatibility check failed.' }
& $Python $Check
if ($LASTEXITCODE -ne 0) { throw 'Bluetooth imports failed' }
