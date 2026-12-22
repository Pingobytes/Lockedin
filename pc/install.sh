#!/usr/bin/env bash
# Puts LockedIn on this PC (Kubuntu, or another Linux with KDE Plasma 6). It needs no root and does not change your firewall.
set -euo pipefail
from="https://raw.githubusercontent.com/Pingobytes/Lockedin/main/pc"
here="$(cd "$(dirname "${BASH_SOURCE[0]:-.}")" 2>/dev/null && pwd || true)"
if ! python3 -c 'import dbus, gi' 2>/dev/null; then
  echo "Two parts are missing. Install them, then run this again:"
  echo "  sudo apt install python3-dbus python3-gi"
  exit 1
fi
bin="$HOME/.local/bin"; unit="$HOME/.config/systemd/user"
mkdir -p "$bin" "$unit"
get() { if [ -f "$here/$1" ] && [ -f "$here/lockedin-pc.service" ]; then install -m "$3" "$here/$1" "$2"; else curl -fsSL "$from/$1" -o "$2.new"; chmod "$3" "$2.new"; mv "$2.new" "$2"; fi; }
get lockedin-pc "$bin/lockedin-pc" 755
get lockedin-pc.service "$unit/lockedin-pc.service" 644
systemctl --user daemon-reload
systemctl --user enable lockedin-pc.service
systemctl --user restart lockedin-pc.service
echo "Ready. Now connect your phone:  $bin/lockedin-pc pair"
echo "Remove it later:                $bin/lockedin-pc uninstall"
