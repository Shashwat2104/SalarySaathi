#!/usr/bin/env bash
# Run this inside "firebase emulators:exec --only firestore,auth --project demo-no-project".
set -euo pipefail

# A cold emulator can make the first test time out, so this run only warms it up. The full run decides the result.
./gradlew :app:testDebugUnitTest --tests '*SaveResultCallbackEmulatorTest' --no-daemon ||
  echo "Warm-up failed. The full run follows."

./gradlew :app:testDebugUnitTest --no-daemon
