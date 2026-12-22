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
bin="$HOME/.local/bin"; unit="$HOME/.config/systemd/user"; share="$HOME/.local/share/lockedin-pc"
apps="$HOME/.local/share/applications"; icons="$HOME/.local/share/icons/hicolor/scalable/apps"
mkdir -p "$bin" "$unit" "$share" "$apps" "$icons"
get() { if [ -f "$here/$1" ] && [ -f "$here/lockedin-pc.service" ]; then install -m "$3" "$here/$1" "$2"; else curl -fsSL "$from/$1" -o "$2.new"; chmod "$3" "$2.new"; mv "$2.new" "$2"; fi; }
get lockedin-pc "$bin/lockedin-pc" 755
get lockedin-pc.service "$unit/lockedin-pc.service" 644
get page.html "$share/page.html" 644
get lockedin-pc.svg "$share/lockedin-pc.svg" 644
get lockedin-pc.svg "$icons/lockedin-pc.svg" 644
get ../app/src/main/res/font/albert_sans.ttf "$share/albert_sans.ttf" 644
get ../app/src/main/res/font/alumni_sans.ttf "$share/alumni_sans.ttf" 644
get lockedin-pc.desktop "$apps/lockedin-pc.desktop" 644
sed -i "s|@BIN@|$bin|" "$apps/lockedin-pc.desktop"
systemctl --user daemon-reload
systemctl --user enable lockedin-pc.service
systemctl --user restart lockedin-pc.service
if grep -q '"key"' "$HOME/.config/lockedin-pc/state.json" 2>/dev/null; then echo "Ready. Your phone stays connected."
else echo "Ready. Now connect your phone:  $bin/lockedin-pc pair"; fi
echo "Open the page:                  LockedIn in the start menu, or $bin/lockedin-pc open"
echo "Remove it later:                $bin/lockedin-pc uninstall"
