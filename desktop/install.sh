#!/usr/bin/env bash
set -euo pipefail

desktop_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
install_dir="${XDG_DATA_HOME:-$HOME/.local/share}/noice-desktop"
applications_dir="${XDG_DATA_HOME:-$HOME/.local/share}/applications"

mkdir -p "$install_dir" "$applications_dir"
cp -R "$desktop_dir/noice_desktop" "$install_dir/"
cp -R "$desktop_dir/assets" "$install_dir/"
install -m 755 "$desktop_dir/noice-desktop" "$install_dir/noice-desktop"
install -m 755 "$desktop_dir/setup-wifi.sh" "$install_dir/setup-wifi.sh"
sed "s|@INSTALL_DIR@|$install_dir|g" \
    "$desktop_dir/noice-desktop.desktop.in" \
    > "$applications_dir/noice-desktop.desktop"
chmod 644 "$applications_dir/noice-desktop.desktop"

printf 'Noice Desktop installed: %s\n' "$applications_dir/noice-desktop.desktop"
