#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
model_dir="$project_dir/.local-models"
library_dir="$project_dir/app/libs"
temporary_dir="$(mktemp -d)"
trap 'rm -rf "$temporary_dir"' EXIT

mkdir -p "$model_dir/parakeet" "$model_dir/gemma4" "$model_dir/embeddinggemma-onnx/onnx" "$library_dir"

sherpa_version="1.13.4"
sherpa_aar="$library_dir/sherpa-onnx.aar"
sherpa_shared_ort_aar="$library_dir/sherpa-onnx-shared-ort.aar"
if [[ ! -s "$sherpa_aar" ]]; then
  curl --fail --location \
    --output "$sherpa_aar" \
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/v${sherpa_version}/sherpa-onnx-${sherpa_version}.aar"
fi
if [[ ! -s "$sherpa_shared_ort_aar" ]]; then
  sherpa_unpack="$temporary_dir/sherpa-onnx"
  mkdir -p "$sherpa_unpack"
  unzip -q "$sherpa_aar" -d "$sherpa_unpack"
  find "$sherpa_unpack/jni" -name libonnxruntime.so -type f -delete
  (
    cd "$sherpa_unpack"
    zip -qr "$sherpa_shared_ort_aar" .
  )
fi

parakeet_encoder="$model_dir/parakeet/encoder.int8.onnx"
if [[ ! -s "$parakeet_encoder" ]]; then
  parakeet_archive="$temporary_dir/parakeet.tar.bz2"
  curl --fail --location \
    --output "$parakeet_archive" \
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2"
  tar -xjf "$parakeet_archive" -C "$temporary_dir"
  cp "$temporary_dir"/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8/{encoder.int8.onnx,decoder.int8.onnx,joiner.int8.onnx,tokens.txt} \
    "$model_dir/parakeet/"
fi

gemma_model="$model_dir/gemma4/gemma-4-E2B-it.litertlm"
if [[ ! -s "$gemma_model" ]]; then
  if ! command -v hf >/dev/null; then
    printf 'Gemma 4 requires the Hugging Face CLI and an authenticated account.\n' >&2
    exit 1
  fi
  hf download \
    litert-community/gemma-4-E2B-it-litert-lm \
    gemma-4-E2B-it.litertlm \
    --local-dir "$model_dir/gemma4"
fi

embedding_repo="onnx-community/embeddinggemma-300m-ONNX"
embedding_dir="$model_dir/embeddinggemma-onnx"
embedding_graph="$embedding_dir/onnx/model_q4.onnx"
embedding_weights="$embedding_dir/onnx/model_q4.onnx_data"
embedding_tokenizer_model="$embedding_dir/tokenizer.model"
embedding_tokenizer="$embedding_dir/onnx/tokenizer.onnx"
if [[ ! -s "$embedding_graph" || ! -s "$embedding_weights" ]]; then
  if ! command -v hf >/dev/null; then
    printf 'EmbeddingGemma requires the Hugging Face CLI.\n' >&2
    exit 1
  fi
  hf download "$embedding_repo" \
    onnx/model_q4.onnx onnx/model_q4.onnx_data tokenizer.model \
    --local-dir "$embedding_dir"
fi
if [[ ! -s "$embedding_tokenizer" ]]; then
  tokenizer_venv="$temporary_dir/tokenizer-venv"
  python3.12 -m venv "$tokenizer_venv"
  "$tokenizer_venv/bin/pip" install --quiet onnx onnxruntime-extensions
  "$tokenizer_venv/bin/python" \
    "$project_dir/scripts/build-embeddinggemma-tokenizer.py" \
    "$embedding_tokenizer_model" \
    "$embedding_tokenizer"
fi

printf 'AI runtime and models are ready:\n'
du -h \
  "$sherpa_shared_ort_aar" \
  "$model_dir/parakeet" \
  "$gemma_model" \
  "$embedding_graph" \
  "$embedding_weights" \
  "$embedding_tokenizer"
