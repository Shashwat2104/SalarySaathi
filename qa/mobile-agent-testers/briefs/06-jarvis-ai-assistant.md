# Feature Brief 06: Jarvis In-App AI Assistant (Text, Regional Language & Model Routing)

## Target Screens
- Top persistent `jarvis_command_bar` (`Ask Jarvis by voice or text…`)
- `AiBotSheet` (chat transcript, model status pill, language selector, voice mic button, action confirmation cards, model switcher/settings)

## Starting Conditions
- Signed into a staging `[QA-TEST]` company as `OWNER`.
- Staging build running with App Check debug token OR validating graceful automatic failover to free web model when App Check is unavailable.

## Workflows to Explore
1. **Open & Close Sheet Ergonomics**:
   - Tap `jarvis_command_bar`, inspect sheet height, keyboard inset handling (input box must never be covered by the Android IME keyboard), and dismiss cleanly via close icon or Back gesture.
2. **Regional Language Support (English + Hindi/Hinglish)**:
   - Switch Jarvis language selector to Hindi (`hi-IN`) and English (`en-IN`).
   - Send a text prompt in Hinglish/Hindi: `"Add [QA-TEST] Govind daily wage 500 aur OT 30"`.
   - Verify Jarvis responds cleanly (no unhandled crash or repeated `"Firebase App Check token is invalid."` error loop).
   - Verify the resulting `Add Staff` action card is **immediately actionable** (not falsely blocked with `Needs: mobile, department, designation` when name and daily wage were given).
3. **Action Card Execution & Safety**:
   - Review the proposed action card, confirm parameters match the prompt, execute on the `[QA-TEST]` synthetic staff entry, and verify confirmation state updates.
4. **Model Controls & Context Continuity**:
   - Open model settings/controls, check active model indicator, request threshold controls, and test a follow-up question referencing `[QA-TEST] Govind` to verify context continuity across turns.
5. **Voice Mic Permission Boundary**:
   - Tap the microphone icon once; verify runtime `RECORD_AUDIO` permission prompt or graceful denial message without crashing.

## Edge Cases
- Flaky network (`kenji`) while awaiting Jarvis reply (loading state, error banner dismissal, retry).
- Long AI reply text and multi-action cards at 200% font scale (`grace`) and dark mode (`malik`).

## Safety Guards
- Never ask Jarvis to switch Razorpay to `LIVE` or delete non-`[QA-TEST]` staff.
