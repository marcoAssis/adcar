#!/usr/bin/env bash
# Gera plateoff-ml.zip (só código, sem dados/runs/venv) para enviar ao Google Drive e usar no Colab.
set -euo pipefail
cd "$(dirname "$0")/.."
rm -f plateoff-ml.zip
zip -qr plateoff-ml.zip plateoff_ml scripts colab requirements-*.txt README.md -x '*/__pycache__/*'
echo "$(pwd)/plateoff-ml.zip"
