#!/usr/bin/env bash
# Run inside tmux on the GPU host. Stop on any failed prerequisite or smoke.
set -Eeuo pipefail
cd "$(dirname "$0")/.."
TRAIN_PYTHON="${TRAIN_PYTHON:-$PWD/detector/.venv/bin/python}"
mkdir -p detector/artifacts
exec > >(tee -a detector/artifacts/pipeline-v1.log) 2>&1
trap 'printf "FAILED line=%s time=%s\n" "$LINENO" "$(date -u +%FT%TZ)" > detector/artifacts/pipeline-status.txt' ERR

stage() {
    printf '%s %s\n' "$1" "$(date -u +%FT%TZ)" | tee detector/artifacts/pipeline-status.txt
}

stage PREPARE
"$TRAIN_PYTHON" -u detector/train.py prepare
stage SMOKE
"$TRAIN_PYTHON" -u detector/train.py smoke
stage TRAIN
"$TRAIN_PYTHON" -u detector/train.py train
stage TEST
"$TRAIN_PYTHON" -u detector/train.py test
stage COMPLETE
