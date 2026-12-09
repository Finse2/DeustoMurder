#!/bin/bash
set -euo pipefail

HERE="$(cd -- "$(dirname -- "$0")" && pwd)"
VENV="$HOME/.deustomurder/ble-venv"
PYTHON="$VENV/bin/python"
export PATH="/opt/homebrew/bin:/opt/homebrew/opt/python@3.12/bin:/usr/local/bin:/usr/local/opt/python@3.12/bin:$PATH"

if [ -x "$PYTHON" ] && "$PYTHON" "$HERE/check_requirements.py"; then
    echo "Bluetooth requirements already installed."
    exit 0
fi

if ! command -v python3.12 >/dev/null 2>&1; then
    echo "Install Python 3.12 (brew install python@3.12), then retry Bluetooth." >&2
    exit 1
fi
command -v git >/dev/null 2>&1 || { echo "Install Git (xcode-select --install) first." >&2; exit 1; }

python3.12 -m venv "$VENV"
"$PYTHON" -m pip --disable-pip-version-check install "bleak==1.1.1" "bless @ git+https://github.com/kevincar/bless.git@55a1549742f02d160d40a34284b524c497e02420" --upgrade --force-reinstall
"$PYTHON" -m pip check
"$PYTHON" "$HERE/check_requirements.py"
