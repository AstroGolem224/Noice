#!/usr/bin/env bash
set -euo pipefail

config_dir="${XDG_CONFIG_HOME:-$HOME/.config}/noice-desktop"
endpoints_file="$config_dir/adb-endpoints"

command -v adb >/dev/null || {
    printf 'ADB ist nicht installiert.\n' >&2
    exit 1
}

serial="$(
    adb devices |
        awk 'NR > 1 && $2 == "device" && $1 !~ /:/ { print $1; exit }'
)"
if [[ -z "$serial" ]]; then
    printf 'Bitte das entsperrte Telefon einmal per USB verbinden.\n' >&2
    exit 1
fi

mapfile -t addresses < <(
    adb -s "$serial" shell ip -o -4 addr show scope global |
        awk '$2 ~ /^tun/ || $2 == "wlan0" { split($4, address, "/"); print address[1] }' |
        tr -d '\r'
)
if [[ ${#addresses[@]} -eq 0 ]]; then
    printf 'Keine WLAN- oder Tailscale-Adresse auf dem Telefon gefunden.\n' >&2
    exit 1
fi

adb -s "$serial" tcpip 5555
sleep 2

mkdir -p "$config_dir"
: > "$endpoints_file"
connected=0
for address in "${addresses[@]}"; do
    endpoint="${address}:5555"
    if adb connect "$endpoint" | rg -q 'connected to|already connected'; then
        printf '%s\n' "$endpoint" >> "$endpoints_file"
        printf 'Gespeichert: %s\n' "$endpoint"
        connected=1
    fi
done

if [[ "$connected" -ne 1 ]]; then
    printf 'Das Telefon hat ADB über WLAN nicht angenommen.\n' >&2
    exit 1
fi
