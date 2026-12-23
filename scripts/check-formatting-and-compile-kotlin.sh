#!/usr/bin/env bash
set -euo pipefail

# Optional local check. GitHub Actions runs checks.yml on every push and pull request.
for script in scripts/*.sh; do
    bash -n "$script"
done

if python3 -c 'import yaml' 2>/dev/null; then
    for workflow in .github/workflows/*.yml; do
        python3 -c 'import sys, yaml; yaml.safe_load(sys.stdin)' < "$workflow"
    done
else
    printf '%s\n' 'Skipping local workflow YAML parsing because PyYAML is unavailable.'
fi

bash scripts/android.sh spotlessCheck :app:compileBasicReleaseKotlin
