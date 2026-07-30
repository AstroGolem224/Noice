#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
assets_dir="$project_dir/app/src/main/assets/models"
temp_dir="$(mktemp -d)"
trap 'rm -rf "$temp_dir"' EXIT

install_model() {
  local language="$1"
  local archive_name="$2"
  local source_url="$3"
  local target_dir="$assets_dir/$language"

  if [[ -d "$target_dir/conf" ]]; then
    printf '%s model already installed: %s\n' "$language" "$target_dir"
    return
  fi

  printf 'Downloading %s model...\n' "$language"
  curl --fail --location --output "$temp_dir/$archive_name.zip" "$source_url"
  unzip -q "$temp_dir/$archive_name.zip" -d "$temp_dir/$language"
  mkdir -p "$target_dir"
  cp -R "$temp_dir/$language/$archive_name/." "$target_dir/"
}

install_model "de" "vosk-model-small-de-0.15" \
  "https://alphacephei.com/vosk/models/vosk-model-small-de-0.15.zip"
install_model "en" "vosk-model-small-en-us-0.15" \
  "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"

printf 'Offline model packs are ready in %s\n' "$assets_dir"

