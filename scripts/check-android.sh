#!/usr/bin/env bash
set -euo pipefail

for script in scripts/codex-android.sh scripts/package-radar-preview.sh .githooks/pre-push; do
    bash -n "$script"
done

if python3 -c 'import yaml' 2>/dev/null; then
    python3 -c 'import sys, yaml; yaml.safe_load(sys.stdin)' < .github/workflows/radar-preview.yml
else
    printf '%s\n' 'Skipping local workflow YAML parsing because PyYAML is unavailable.'
fi

bash scripts/codex-android.sh spotlessCheck :app:compileBasicReleaseKotlin :app:compileFreenetReleaseKotlin
