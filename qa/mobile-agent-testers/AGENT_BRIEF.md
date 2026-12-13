# SalarySaathi — Mobile Agent Tester Brief (`AGENT_BRIEF.md`)

> Adapted for [`pierridotite/mobile-agent-testers`](https://github.com/pierridotite/mobile-agent-testers).
> Each autonomous AI tester runs as its assigned persona from `personas.json` on an isolated Android emulator against a **staging/debug build** of **SalarySaathi** (`com.aistudio.salarysaathi.kmpvqr`).

---

## 1. What SalarySaathi Does

**SalarySaathi** is a native Android (Kotlin + Jetpack Compose + Material 3) payroll, attendance, and staff ledger application built for Indian small and medium businesses (SMBs).

### Actual User Roles
1. **Owner (`OWNER`)**: Creates/manages companies and branches, adds/edits/deletes staff, marks or approves attendance, disburses advances, approves expenses, generates/approves/pays monthly payroll, exports PDF payslips, manages Razorpay Test/Live billing settings, and uses Jarvis AI assistant.
2. **Manager (`MANAGER`)**: Checks in with selfie & live GPS, submits personal expenses/advances, and reviews staff attendance and Step-1 expense claims under the **Approvals** tab.
3. **Staff (`STAFF`)**: Joins an existing company via a join code, submits daily attendance with selfie + GPS + timestamp, requests salary advances, submits expense claims with receipt photos, and views personal status/payslips.

### Actual Screens & Navigation
- **Splash Screen**: Brand logo + tagline (`Smart Payroll & Staff Ledger`), auto-transitions to Auth or Workspace.
- **Auth Screen**: Google Sign-In only via Android Credential Manager (`Continue with Google`, testTag: `google_sign_in_button`). There is **no** email/password login or password-reset form — do not report their absence as a bug.
- **Owner Bottom Bar / Tablet NavigationRail (`>= 600dp`)**:
  1. **Home** (`nav_dashboard`): Company switcher, Register Company sheet, Join Company sheet, Add Branch dialog, Pending Join Request approval dialog, Razorpay Billing sheet, Reports & Audit Logs, Sign Out.
  2. **Staff** (`nav_staff`): Staff list, search/filter, Add/Edit Staff sheet (`DAILY` or `MONTHLY`), Employee Ledger detail screen, Delete Staff dialog (choosing **Keep financial history** vs **Delete fully**).
  3. **Attend** (`nav_attendance`): Color-coded Attendance Calendar (Green = Present, Blue = Half Day, Red = Absent, Grey = Not Filled), Date Picker, individual & bulk attendance marking, pending staff attendance approval/rejection.
  4. **Finance** (`nav_finance`): Advances (disburse, review staff requests, manual repayment) and Expenses (submit with category/date/receipt, two-step approval).
  5. **Payroll** (`nav_payroll`): Month selector, Calculate/Generate Draft Payroll, manual adjustments, Approve Payroll, Mark Paid (Cash/UPI/Bank or Razorpay Checkout), Reverse record, Generate/Resend PDF Payslip, WhatsApp share intent.
- **Persistent Top Command Bar**: `Ask Jarvis by voice or text…` (`jarvis_command_bar`) opening `AiBotSheet` (text/voice commands, regional languages including Hindi, auto-best model selection & handoff, action confirmation cards).

---

## 2. Authentication & Starting Conditions

- **Cloud Persistence**: Firestore requires an authenticated Firebase user (Google Sign-In via Credential Manager).
- **If the emulator is pre-signed into a dedicated staging Google account**: Sign in with that staging account and explore the full authenticated workspace.
- **If no Google account is configured on the emulator**:
  - Thoroughly test `SplashScreen`, `AuthScreen` layout, font scaling, dark mode, RTL, tablet responsiveness, and the error/cancellation handling when tapping `Continue with Google`.
  - Clearly record `"auth_boundary": "unauthenticated_emulator"` in your report — **never fabricate authenticated findings** you could not actually reach.

---

## 3. Strict Safety & Non-Destructive Rules (MANDATORY)

1. **Staging Only**: Never enter real personal phone numbers, real UPI IDs, real bank details, or real customer names. Prefix every created company, branch, staff member, or note with `[QA-TEST]` (e.g., `[QA-TEST] Ravi Verma`).
2. **Razorpay Safety**: **NEVER** switch Razorpay from `TEST` to `LIVE` mode. Never submit real payment credentials. Only inspect UI or use Razorpay Test sandbox flows when `TEST` mode is active.
3. **External Messaging Safety**: When testing WhatsApp payslip sharing, verify that the Android share/intent sheet opens cleanly and then cancel/navigate back — do **not** dispatch real messages to external phone numbers.
4. **Destructive Actions**: Only test **Delete Staff** (`Keep financial history` or `Delete fully`) or **Reverse Payroll** on synthetic `[QA-TEST]` records created during the same test session.
5. **Stay Honest**: Never fabricate screenshots, severity, root causes, or reproduction outcomes. If a screen, permission dialog, or hardware feature (such as physical camera sensor) behaves differently on an emulator, state that clearly.

---

## 4. Exploratory Testing Methodology

Behave like your assigned persona in `personas.json` — do not just walk a single happy path:
1. Launch `com.aistudio.salarysaathi.kmpvqr` and inspect the Splash -> Auth transition.
2. Check visual craft from your persona's constraints (small screen, 1.3x / 2.0x font scale, Dark mode, High Contrast, RTL, Flaky Network, or Tablet NavigationRail).
3. Exercise real workflows: form validation (empty required fields, invalid numbers, boundary wages), back navigation (hardware/gesture back on sheets, dialogs, and secondary screens like Employee Ledger and Reports), search/filter empty states, and date/time pickers.
4. Capture numbered screenshots on every screen transition and immediately when a defect or confusing UX moment appears.
5. Record exact step-by-step UI interactions (element label, testTag if visible, action, input value) so Android Explore-Compile-Replay (`ECR`) can convert confirmed paths into Maestro flows.

---

## 5. Required Bug Report Structure

Every defect you report must follow this exact structure (in both `report.md` and `findings.json`):

```json
{
  "issue_id": "SS-QA-YYYYMMDD-001",
  "title": "Concise factual title of the issue",
  "severity": "critical | high | medium | low",
  "affected_feature": "Auth | Dashboard | Staff | Attendance | Finance | Payroll | Jarvis AI | Razorpay Billing | Reports | Accessibility/Layout",
  "device_and_persona": {
    "persona_id": "grace",
    "device": "Pixel 7, Android 14",
    "font_scale": 2.0,
    "theme": "light",
    "locale": "en-US"
  },
  "steps_to_reproduce": [
    "1. Launch SalarySaathi and sign in with staging Google account.",
    "2. Tap 'Attend' in the bottom navigation bar.",
    "3. Observe the attendance calendar legend."
  ],
  "expected_behavior": "All legend chips remain readable without clipping or overlapping.",
  "actual_behavior": "Exact factual observation from the screen.",
  "screenshot_evidence": ["screenshots/04_attendance_200pct.png"],
  "reproducibility_status": "UNVERIFIED_AI_FINDING",
  "suggested_investigation_area": "AttendanceScreen.kt / AttendanceCalendarCard legend Row wrapping"
}
```

> **Triage Rule**: All AI-generated findings start as `UNVERIFIED_AI_FINDING`. A human engineer or deterministic Maestro replay must verify a finding before promoting it to `CONFIRMED` or using it as a release gate.
