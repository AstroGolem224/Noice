#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
model_dir="$project_dir/.local-models"
device_stage="/data/local/tmp/noice-models"
adb_run() {
  if [[ -n "${NOICE_ADB_SERIAL:-}" ]]; then
    adb -s "$NOICE_ADB_SERIAL" "$@"
  else
    adb "$@"
  fi
}

test -s "$model_dir/parakeet/encoder.int8.onnx"
test -s "$model_dir/parakeet/decoder.int8.onnx"
test -s "$model_dir/parakeet/joiner.int8.onnx"
test -s "$model_dir/parakeet/tokens.txt"
test -s "$model_dir/gemma4/gemma-4-E2B-it.litertlm"
test -s "$model_dir/embeddinggemma-onnx/onnx/model_q4.onnx"
test -s "$model_dir/embeddinggemma-onnx/onnx/model_q4.onnx_data"
test -s "$model_dir/embeddinggemma-onnx/onnx/tokenizer.onnx"

adb_run shell mkdir -p "$device_stage/parakeet" "$device_stage/gemma4" "$device_stage/semantic"
adb_run push "$model_dir/parakeet/encoder.int8.onnx" "$device_stage/parakeet/"
adb_run push "$model_dir/parakeet/decoder.int8.onnx" "$device_stage/parakeet/"
adb_run push "$model_dir/parakeet/joiner.int8.onnx" "$device_stage/parakeet/"
adb_run push "$model_dir/parakeet/tokens.txt" "$device_stage/parakeet/"
adb_run push "$model_dir/gemma4/gemma-4-E2B-it.litertlm" "$device_stage/gemma4/"
adb_run push "$model_dir/embeddinggemma-onnx/onnx/model_q4.onnx" "$device_stage/semantic/"
adb_run push "$model_dir/embeddinggemma-onnx/onnx/model_q4.onnx_data" "$device_stage/semantic/"
adb_run push "$model_dir/embeddinggemma-onnx/onnx/tokenizer.onnx" "$device_stage/semantic/"

adb_run shell run-as de.noice.app mkdir -p files/models/parakeet files/models/gemma4 files/models/semantic
adb_run shell run-as de.noice.app cp "$device_stage/parakeet/encoder.int8.onnx" files/models/parakeet/
adb_run shell run-as de.noice.app cp "$device_stage/parakeet/decoder.int8.onnx" files/models/parakeet/
adb_run shell run-as de.noice.app cp "$device_stage/parakeet/joiner.int8.onnx" files/models/parakeet/
adb_run shell run-as de.noice.app cp "$device_stage/parakeet/tokens.txt" files/models/parakeet/
adb_run shell run-as de.noice.app cp "$device_stage/gemma4/gemma-4-E2B-it.litertlm" files/models/gemma4/
adb_run shell run-as de.noice.app cp "$device_stage/semantic/model_q4.onnx" files/models/semantic/
adb_run shell run-as de.noice.app cp "$device_stage/semantic/model_q4.onnx_data" files/models/semantic/
adb_run shell run-as de.noice.app cp "$device_stage/semantic/tokenizer.onnx" files/models/semantic/

adb_run shell run-as de.noice.app ls -lh files/models/parakeet
adb_run shell run-as de.noice.app ls -lh files/models/gemma4
adb_run shell run-as de.noice.app ls -lh files/models/semantic
