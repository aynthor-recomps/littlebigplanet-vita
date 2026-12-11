#!/bin/bash
# Double-click on a Mac: asks for the folder with your files, then converter/convert.py makes the game from it.
cd "$(dirname "$0")/.." || exit 1
PY=
for p in python3.13 python3.12 python3.11 /opt/homebrew/bin/python3.13 /opt/homebrew/bin/python3.12 /opt/homebrew/bin/python3.11 /usr/local/bin/python3.12 /usr/local/bin/python3 python3; do
  command -v "$p" >/dev/null && "$p" -c 'import sys; sys.exit(sys.version_info < (3, 11))' 2>/dev/null && { PY=$p; break; }
done
if [ -z "$PY" ]; then
  echo "This needs Python. Its page opens now: download it, install it, then open this again."; echo; open "https://www.python.org/downloads/"; read -r -p "Press Return to close."; exit 1
fi
F=$(osascript -e 'POSIX path of (choose folder with prompt "Choose the folder with your game, its update, the licence and the firmware")' 2>/dev/null) || exit 0
caffeinate -i "$PY" converter/convert.py "$F"
echo; read -r -p "Press Return to close."
