#!/usr/bin/env bash
# Runs one persona on the emulator. The emulator action runs each line of its "script" input in a separate shell, so the steps are here.
set -euo pipefail
START_TS=$(date +%s)
OUT_DIR="_results/${PERSONA_ID}"
mkdir -p "${OUT_DIR}/screenshots" "${OUT_DIR}/replay"

# Apply persona accessibility & theme settings via ADB
adb shell settings put system font_scale "${PERSONA_FONT_SCALE}" || true
if [ "${PERSONA_THEME}" = "dark" ]; then
  adb shell cmd uimode night yes || true
else
  adb shell cmd uimode night no || true
fi
if [ "${PERSONA_HIGH_CONTRAST}" = "true" ]; then
  adb shell settings put secure high_text_contrast_enabled 1 || true
fi
if [ "${PERSONA_REDUCED_MOTION}" = "true" ]; then
  adb shell settings put global window_animation_scale 0.0 || true
  adb shell settings put global transition_animation_scale 0.0 || true
  adb shell settings put global animator_duration_scale 0.0 || true
fi
if [ "${PERSONA_NETWORK}" = "flaky" ]; then
  adb emu network delay edge || true
  adb emu network speed edge || true
fi

# Install staging debug APK and grant runtime permissions cleanly if needed
adb install -r _artifacts/app-debug.apk

# Launch app (passing App Check debug token intent extra when configured)
if [ -n "${FIREBASE_APPCHECK_DEBUG_TOKEN:-}" ]; then
  adb shell am start -n com.aistudio.salarysaathi.kmpvqr/com.example.MainActivity \
    --es FIREBASE_APPCHECK_DEBUG_TOKEN "${FIREBASE_APPCHECK_DEBUG_TOKEN}"
else
  adb shell am start -n com.aistudio.salarysaathi.kmpvqr/com.example.MainActivity
fi
sleep 4
adb exec-out screencap -p > "${OUT_DIR}/screenshots/00_launch.png" || true

# Stage our SalarySaathi personas and composed brief into upstream mobile-agent-testers
cp qa/mobile-agent-testers/personas.json _upstream_mat/personas.json
cp _artifacts/EFFECTIVE_BRIEF.md _upstream_mat/AGENT_BRIEF.md

# Invoke upstream mobile-agent-testers runner if present; otherwise run Claude Code with brief
if [ -f "_upstream_mat/scripts/run_android_persona.sh" ]; then
  bash _upstream_mat/scripts/run_android_persona.sh \
    --persona "${PERSONA_ID}" \
    --app-id "com.aistudio.salarysaathi.kmpvqr" \
    --model "${QA_MODEL}" \
    --output "${OUT_DIR}" || true
elif [ -f "_upstream_mat/scripts/run_agent.sh" ]; then
  bash _upstream_mat/scripts/run_agent.sh \
    android "${PERSONA_ID}" "com.aistudio.salarysaathi.kmpvqr" "${OUT_DIR}" || true
else
  echo "Running headless Claude Code explorer against ADB device for persona ${PERSONA_ID}..."
  claude --print \
    --model "${QA_MODEL}" \
    --max-turns 45 \
    "You are persona '${PERSONA_ID}' from _upstream_mat/personas.json. Follow _upstream_mat/AGENT_BRIEF.md strictly. Inspect and drive com.aistudio.salarysaathi.kmpvqr via adb (screencap, uiautomator dump, input tap/text/keyevent). Save screenshots to ${OUT_DIR}/screenshots/, write ${OUT_DIR}/report.md and ${OUT_DIR}/findings.json (array of bug objects matching AGENT_BRIEF.md schema), and ${OUT_DIR}/trace.json (visited screens & actions)." \
    > "${OUT_DIR}/agent_stdout.log" 2>&1 || true
fi

# Optional Android Explore-Compile-Replay (Maestro flow export)
if [ "${QA_COMPILE_REPLAY}" = "true" ] && [ -f "_upstream_mat/scripts/compile_replay.py" ]; then
  python3 _upstream_mat/scripts/compile_replay.py "${OUT_DIR}" \
    --app-id "com.aistudio.salarysaathi.kmpvqr" \
    --output "${OUT_DIR}/replay/${PERSONA_ID}_compiled.yaml" || true
fi

END_TS=$(date +%s)
DURATION=$((END_TS - START_TS))
cat > "${OUT_DIR}/meta.json" <<EOF
{
  "persona_id": "${PERSONA_ID}",
  "device_name": "${PERSONA_DEVICE_NAME}",
  "android_api": ${PERSONA_ANDROID_API},
  "font_scale": ${PERSONA_FONT_SCALE},
  "theme": "${PERSONA_THEME}",
  "locale": "${PERSONA_LOCALE}",
  "network": "${PERSONA_NETWORK}",
  "model": "${QA_MODEL}",
  "mode": "${QA_MODE}",
  "duration_seconds": ${DURATION}
}
EOF

# Optional public-key encryption for sensitive artifacts (matching mobile-agent-testers security model)
if [ -n "${MAT_REPORT_PUBLIC_KEY:-}" ]; then
  printf '%s\n' "${MAT_REPORT_PUBLIC_KEY}" > /tmp/report_pub.pem
  tar -czf "/tmp/${PERSONA_ID}_results.tar.gz" -C "_results" "${PERSONA_ID}"
  openssl rand -base64 32 > /tmp/aes.key
  openssl enc -aes-256-cbc -pbkdf2 -salt -in "/tmp/${PERSONA_ID}_results.tar.gz" -out "_results/${PERSONA_ID}.tar.gz.enc" -pass file:/tmp/aes.key
  openssl pkeyutl -encrypt -pubin -inkey /tmp/report_pub.pem -in /tmp/aes.key -out "_results/${PERSONA_ID}.key.enc"
  rm -rf "${OUT_DIR}" /tmp/aes.key /tmp/report_pub.pem "/tmp/${PERSONA_ID}_results.tar.gz"
fi
