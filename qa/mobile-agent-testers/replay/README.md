# Android Explore-Compile-Replay (ECR) — Maestro Regression Flows

Aligned with [`pierridotite/mobile-agent-testers/docs/replay.md`](https://github.com/pierridotite/mobile-agent-testers/blob/main/docs/replay.md).

## How Replay Works
1. Run `mobile-agent-qa.yml` with `compile_replay=true`.
2. When an AI agent discovers a defect on Android, `mobile-agent-testers` exports the agent's interaction trace as a declarative **Maestro** YAML flow referencing UI element text/tags rather than fragile pixel coordinates.
3. Review the exported flow, verify it reproduces the bug or guards the fixed behavior, and promote it into `qa/mobile-agent-testers/replay/flows/`.
4. `.github/workflows/android-replay-regression.yml` replays all flows in `flows/` on pull requests with **zero LLM token cost**.

## Local Execution Command (with Android Emulator + Maestro CLI installed)
```bash
# Install the debug APK first
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Run all verified deterministic regression flows
maestro test qa/mobile-agent-testers/replay/flows/
```

## Included Baseline Flows
- `flows/01-smoke-launch-and-auth-screen.yaml`: Launches SalarySaathi, waits past SplashScreen, verifies `AuthScreen` headline, feature points, and `google_sign_in_button` ("Continue with Google") are visible without crashing. Works on any clean Android emulator with zero account setup.
- `flows/02-auth-cancel-recovery.yaml`: Taps `Continue with Google`, presses Back to dismiss the account picker / error state, and verifies `AuthScreen` remains responsive and recovers cleanly (no stuck spinner).
