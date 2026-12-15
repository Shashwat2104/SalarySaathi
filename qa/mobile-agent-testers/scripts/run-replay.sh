#!/usr/bin/env bash
# Runs the Maestro flows. The emulator action runs each line of its "script" input in a separate shell, so the steps are here.
set -euo pipefail

mkdir -p _replay_reports
adb install -r _artifacts/app-debug.apk
maestro test \
  --format junit \
  --output _replay_reports/maestro-junit.xml \
  --debug-output _replay_reports/debug \
  qa/mobile-agent-testers/replay/flows/
