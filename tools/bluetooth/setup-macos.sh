#!/bin/bash
set -euo pipefail
VENV="$HOME/.deustomurder/ble-venv"
if ! command -v python3.12 >/dev/null 2>&1; then
    echo "Install Python 3.12 from python.org or Homebrew (brew install python@3.12)." >&2
    exit 1
fi
command -v git >/dev/null 2>&1 || { echo "Install Git (xcode-select --install) first." >&2; exit 1; }
python3.12 -m venv "$VENV"
"$VENV/bin/python" -m pip install --upgrade pip
"$VENV/bin/python" -m pip install "bleak==1.1.1" "bless @ git+https://github.com/kevincar/bless.git@master" --upgrade --force-reinstall
"$VENV/bin/python" -c 'from bless import BlessServer; from bleak import BleakClient; from bless.backends.request import BlessGATTRequest; import inspect; assert "primary" in inspect.signature(BlessServer.add_new_service).parameters, "Incompatible Bless version"; print("Bluetooth dependencies OK")'
