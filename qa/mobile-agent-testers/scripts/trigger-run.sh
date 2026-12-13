#!/usr/bin/env bash
set -euo pipefail

# SalarySaathi wrapper for triggering mobile-agent-testers GitHub Actions runs.
# Supports both:
#   1) This repository's integrated workflow (.github/workflows/mobile-agent-qa.yml)
#   2) A separate fork/template of pierridotite/mobile-agent-testers (--runner-repo owner/mobile-agent-testers)

MODE="exploratory"
PERSONAS="anna,malik,grace"
BRIEF="01-auth-and-onboarding.md"
MODEL="claude-haiku-4-5-20251001"
APP_REF=""
REPRO_ID=""
REPRO_STEPS=""
COMPILE_REPLAY="true"
RECORD_VIDEO="false"
RUNNER_REPO=""
SOURCE_REPO=""

usage() {
  cat <<'EOF'
Usage:
  bash qa/mobile-agent-testers/scripts/trigger-run.sh [options]

Options:
  --mode <exploratory|feature_brief|bug_repro>   Test mode (default: exploratory)
  --personas <csv|starter|extended|all>          Android personas (default: anna,malik,grace)
  --brief <filename.md>                          Feature brief under qa/mobile-agent-testers/briefs/
  --model <model-id>                             Model ID (default: claude-haiku-4-5-20251001)
  --app-ref <branch|tag|sha>                     Target application ref (default: current branch)
  --repro-id <issue-id>                          Issue ID for bug_repro mode
  --repro-steps "<steps>"                        Steps text for bug_repro mode
  --compile-replay <true|false>                  Export Android Maestro flow (default: true)
  --record-video <true|false>                    Record emulator video (default: false)
  --runner-repo <owner/repo>                     Optional standalone mobile-agent-testers repo
  --source-repo <owner/repo>                     SalarySaathi repo (required with --runner-repo)
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --mode) MODE="$2"; shift 2 ;;
    --personas) PERSONAS="$2"; shift 2 ;;
    --brief) BRIEF="$2"; shift 2 ;;
    --model) MODEL="$2"; shift 2 ;;
    --app-ref) APP_REF="$2"; shift 2 ;;
    --repro-id) REPRO_ID="$2"; shift 2 ;;
    --repro-steps) REPRO_STEPS="$2"; shift 2 ;;
    --compile-replay) COMPILE_REPLAY="$2"; shift 2 ;;
    --record-video) RECORD_VIDEO="$2"; shift 2 ;;
    --runner-repo) RUNNER_REPO="$2"; shift 2 ;;
    --source-repo) SOURCE_REPO="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage; exit 1 ;;
  esac
done

if ! command -v gh >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI (gh) is required. Install from https://cli.github.com/ and run 'gh auth login'." >&2
  exit 1
fi

if [[ -n "$RUNNER_REPO" ]]; then
  if [[ -z "$SOURCE_REPO" ]]; then
    echo "ERROR: --source-repo <owner/salarysaathi-repo> is required when using --runner-repo." >&2
    exit 1
  fi
  echo "Dispatching upstream mobile-agent-testers workflow on ${RUNNER_REPO}..."
  gh workflow run agent-testers.yml \
    --repo "$RUNNER_REPO" \
    -f "source_repo=${SOURCE_REPO}" \
    -f "app_id=com.aistudio.salarysaathi.kmpvqr" \
    -f "android_personas=${PERSONAS}" \
    -f "ios_personas=none" \
    -f "android_build=./gradlew :app:assembleDebug" \
    -f "apk_path=app/build/outputs/apk/debug/app-debug.apk" \
    -f "record_video=${RECORD_VIDEO}"
else
  echo "Dispatching SalarySaathi Mobile Agent QA workflow (.github/workflows/mobile-agent-qa.yml)..."
  CMD=(
    gh workflow run mobile-agent-qa.yml
    -f "mode=${MODE}"
    -f "android_personas=${PERSONAS}"
    -f "feature_brief=${BRIEF}"
    -f "model=${MODEL}"
    -f "compile_replay=${COMPILE_REPLAY}"
    -f "record_video=${RECORD_VIDEO}"
  )
  [[ -n "$APP_REF" ]] && CMD+=(-f "app_ref=${APP_REF}")
  [[ -n "$REPRO_ID" ]] && CMD+=(-f "repro_issue_id=${REPRO_ID}")
  [[ -n "$REPRO_STEPS" ]] && CMD+=(-f "repro_steps=${REPRO_STEPS}")
  "${CMD[@]}"
fi

echo "Run dispatched. Inspect progress with: gh run list --workflow mobile-agent-qa.yml --limit 5"
