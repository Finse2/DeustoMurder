$ErrorActionPreference = 'Stop'
$Venv = Join-Path $env:USERPROFILE '.deustomurder/ble-venv'
py -3.12 -m venv $Venv
if ($LASTEXITCODE -ne 0) { throw 'Install Python 3.12 (64 bit) and the Python launcher first.' }
$Python = Join-Path $Venv 'Scripts/python.exe'
& $Python -m pip install --upgrade pip
if ($LASTEXITCODE -ne 0) { throw 'pip upgrade failed' }
& $Python -m pip install 'bleak==1.1.1' 'bless @ git+https://github.com/kevincar/bless.git@master' --upgrade --force-reinstall
if ($LASTEXITCODE -ne 0) { throw 'Bluetooth dependency installation failed (Git must be on PATH).' }
& $Python -c 'from bless import BlessServer; from bleak import BleakClient; from bless.backends.request import BlessGATTRequest; import inspect; assert "primary" in inspect.signature(BlessServer.add_new_service).parameters, "Incompatible Bless version"; print("Bluetooth dependencies OK")'
if ($LASTEXITCODE -ne 0) { throw 'Bluetooth imports failed' }
