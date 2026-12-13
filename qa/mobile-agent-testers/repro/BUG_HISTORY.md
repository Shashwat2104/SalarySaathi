# SalarySaathi Bug Reproduction & Verification History

This ledger tracks defects discovered by `mobile-agent-testers` AI runs (or manual QA), separating **unverified AI findings** from **confirmed reproducible bugs** and **regression-verified fixes**.

## Triage Lifecycle (Mandatory Policy)
1. **`UNVERIFIED_AI_FINDING`**: Newly filed by an exploratory AI persona. **Never blocks releases or deployments.**
2. **`CONFIRMED`**: Independently reproduced via `mode=bug_repro` or human review on an Android emulator/device with screenshot evidence.
3. **`FIX_IN_PROGRESS`**: Root cause confirmed in source code and patch under development.
4. **`VERIFIED_FIXED`**: Original repro steps re-run after fix + deterministic Maestro flow added to `qa/mobile-agent-testers/replay/flows/` (or JVM/Robolectric unit test added) and passing.
5. **`DISMISSED_FALSE_POSITIVE`**: Reviewed and found to be expected behavior, environment limitation, or AI misinterpretation.

---

## AI-Agent Discovered Findings Registry

| Issue ID | Title | Severity | Feature | Persona / Device | Status | Repro / Replay Artifact | Evidence |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| _None yet_ | _Awaiting first GitHub Actions Android emulator run with `ANTHROPIC_API_KEY` configured._ | — | — | — | — | — | — |

---

## Historical Pre-Integration Defects (Tracked for Regression Prevention)

> **Transparency Note:** The items below were reported directly by the user from physical-device screenshots *prior* to `mobile-agent-testers` integration and verified via Robolectric unit tests — they are **not** AI-agent findings, and are recorded here so future AI exploratory runs and Maestro replays guard against regressions.

| Issue ID | Title | Severity | Feature | Origin | Status | Verification Coverage |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `SS-HIST-001` | `"Could not open captured image."` on Staff Check-In selfie capture due to `BitmapFactory.decodeStream(..., inJustDecodeBounds=true)` returning `null` | High | Attendance / Staff Check-In | Real-device screenshot (manual) | `VERIFIED_FIXED` | `AiBotGatewayTest.selfieImageCompression_decodesFileAndUriWithoutThrowing` + Feature Brief `03-attendance-calendar-and-checkin.md` |
| `SS-HIST-002` | `"Firebase App Check token is invalid."` error loop in Jarvis on sideloaded debug builds + `Add Staff` card falsely requiring optional fields (`mobile`, `department`, `designation`) | High | Jarvis AI Assistant | Real-device screenshot (manual) | `VERIFIED_FIXED` | `AiBotGatewayTest.firebaseAppCheckInvalidToken_autoFailsOverToFreeWebModel_andStaysHealthyOnNextTurn` + Feature Brief `06-jarvis-ai-assistant.md` |
