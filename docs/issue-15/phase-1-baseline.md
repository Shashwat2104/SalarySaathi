# Issue #15 — Phase 1: product and application map (baseline)

This document records the state of SalarySaathi before any change for issue #15. It is the baseline for the later phases.

Status labels:

- **Verified (code):** read in the source code at the commit below.
- **Verified (device):** seen on a running app.
- **From #11 / #13:** measured in an earlier audit ([ux-audit.md](../ux-audit.md), [product-redesign-issue-13.md](../product-redesign-issue-13.md)) and not measured again.
- **Assumption:** not verified. To be checked.

## 1. Scope and evidence

- Code baseline: branch `feature/product-redesign` at `c892072`. This is upstream `main` (`8d1fa04`) plus the #13 changes, which are not merged yet.
- Sources: all Kotlin files under `app/src/main`, `firestore.rules`, `functions/`, the GitHub workflows, and the two earlier audit documents.
- **Not done in this pass:** the running-app part of Phase 1 (tasks 12 and 13). No Android device or emulator was connected. Section 13 gives the steps to finish it.
- No real users, analytics or store reviews are available. Statements about users are assumptions (section 12).

## 2. Product summary

SalarySaathi is a payroll and staff-management app for small Indian businesses. It runs on Android, and the data is in Firebase.

| Role | What the role does | Verified |
|---|---|---|
| Owner | Registers the company and branches. Adds staff. Marks and approves attendance. Gives advances and pays expenses. Runs and pays payroll. Sends payslips. Manages the plan and billing. | Code |
| Manager | Checks in like staff. Approves attendance, expenses and salaries for the staff assigned to them. | Code |
| Staff | Checks in with a selfie and GPS. Claims expenses. Asks for advances. Sees attendance history and payslips. | Code |

One user can be a member of more than one company, with a different role in each (`users/{uid}/memberships`).

## 3. Architecture (verified, code)

| Layer | Implementation |
|---|---|
| UI | Jetpack Compose, Material 3. One activity (`MainActivity`), with `enableEdgeToEdge()`. |
| Navigation | No `NavHost`. `SalarySaathiApp.kt` holds the selected tab index and about 15 boolean flags (`showReportsScreen`, `showJoinCompanySheet`, …). Full screens (Ledger, Reports) replace the tab content and handle Back with `BackHandler`. `navigation-compose` is declared in `app/build.gradle.kts` but is not used. |
| State | One `SalarySaathiViewModel` (1456 lines) for each signed-in user. It exposes `workspaceState` (`Loading` / `Error` / `Success`), `feedbackMessage`, one shared `isBusy` flag and notification state. |
| Data | `SalarySaathiRepository` (3009 lines) calls Firestore directly. Offline writes use the Firestore local cache. |
| Domain | `PayrollEngine`, `FormValidators`, `AttendanceRangePlanner`, `DocumentBranding`. These are pure Kotlin and have unit tests. |
| Preferences | `UserPreferencesStore`: theme, font, text size and the onboarding flag, for each user, **on this device only**. |
| Backend | Firebase Auth (Google sign-in through Credential Manager), Firestore, FCM push, App Check. A Node service in `functions/` (Vercel / Render): `api/notify.js` (notification webhook), `api/health.js`, and a daily selfie-cleanup job (GitHub Actions, `cron: 0 21 * * *`). |
| Payments | Razorpay Checkout (plan upgrade). Test and Live modes. |
| Files | Payslip PDF (`PayslipPdfGenerator`). WhatsApp hand-off (`WhatsAppDeliveryHelper`). |
| SDK levels | `minSdk 24`, `targetSdk 36`, `compileSdk 36`. |

Firestore collections under `users/{owner}/companies/{company}`: `members`, `join_requests`, `branches`, `employees`, `attendance`, `advances`, `advance_transactions`, `expenses`, `payroll_periods`, `payroll_records`, `payroll_adjustments`, `whatsapp_logs`, `audit_logs`, `payment_transactions`. Top level: `company_directory/{joinCode}` and `users/{uid}/(memberships|notifications|devices)`.

## 4. Screen inventory (verified, code)

### 4.1 Before the workspace

| Screen | File | Notes |
|---|---|---|
| Splash | `SplashScreen.kt` | A Compose animation in addition to the system splash. It has fixed delays (about 220 + 380 + 100 + 320 ms). |
| Sign-in | `AuthScreen.kt` | One action: "Continue with Google". There is no other sign-in method. |
| Workspace loading | `SalarySaathiApp.kt` | Spinner. After 8 s: "Retry Sync" and "Sign Out". |
| Workspace error | `SalarySaathiApp.kt` | `ActionableErrorBanner` with Retry, or "Sign In Again" if the session expired. |

### 4.2 Owner (bottom bar, or a navigation rail at 600 dp and wider)

| Tab | Label | Screen | Main content |
|---|---|---|---|
| 0 | Home | `DashboardScreen.kt` | Pending join requests, "N staff unmarked today", quick actions (Add Staff, Attendance, Advances, Expenses), team invite code, plan and Razorpay, Reports, Appearance, Branding, recent activity. |
| 1 | Staff | `EmployeesScreen.kt` | Staff list, add / edit / delete staff, open the ledger. |
| 2 | Attend | `AttendanceScreen.kt` | Monthly calendar, mark a day, approve or reject staff check-ins, bulk mark a day, range sheet. |
| 3 | Finance | `AdvancesExpensesScreen.kt` | Advances and expenses: disburse, review requests, settle. |
| 4 | Payroll | `PayrollScreen.kt` | Month bar, generate / recalculate, approve, mark paid, salary slip, WhatsApp. |

Owner full screens (not tabs): `EmployeeLedgerScreen` (Salary, Advances, Expenses, Attendance) and `ReportsAndLogsScreen`.

### 4.3 Manager

| Tab | Label | Screen |
|---|---|---|
| 0 | Check-In | `StaffHomeScreen` (the same screen as for staff) |
| 1 | Approvals | `ManagerApprovalsScreen`: attendance, expenses, salaries |

### 4.4 Staff

There is no bottom bar. `StaffHomeScreen` has three inner tabs: **Check-In**, **Requests**, **History**.

### 4.5 Sheets and dialogs (opened from several places)

`CompanyFormSheet` (register / edit company), `JoinCompanySheet`, `AddBranchDialog`, `BulkAttendanceRangeSheet`, `BrandingSheet`, `NotificationPanelSheet`, `RazorpayBillingSheet`, `JoinRequestApprovalDialog` (opens by itself for the owner when a join request arrives), `AppearanceSettingsSheet`, `OnboardingTourDialog` (role-specific steps), `SalarySlipSheet`, `ConfirmActionDialog` (sign-out and risky actions), `StaffMiscExpenseSheet`, `StaffAdvanceRequestDialog`, `ReasonPromptDialog`.

Totals in `ui/`: 50 uses of `ModalBottomSheet` and 27 uses of `AlertDialog`.

## 5. Navigation map (verified, code)

```
Launch → Splash → (signed out) Sign-in → Google
                → (signed in)  Loading → Error | Workspace
Workspace, no company → Register company | Join company (code)
Owner:   Home ─ Staff ─ Attend ─ Finance ─ Payroll   (bottom bar / rail)
           ├─ Staff → Ledger (full screen, Back returns)
           ├─ Home  → Reports & logs (full screen)
           └─ Home  → sheets: Plan, Branding, Appearance, Invite code
Manager: Check-In ─ Approvals
Staff:   Check-In │ Requests │ History (inner tabs)
All:     Bell → Notification panel → deep link to tab / sub-tab
System Back: on a tab other than the first, goes to the first tab; on the first tab, closes the app.
```

A push notification and the in-app panel both open a route (`attendance`, `expenses`, `advances`, `payroll`) and can switch the company first (`SalarySaathiApp.kt`, lines 461–513).

## 6. User journeys (verified, code; not walked on a device)

| # | Journey | Role | Entry point |
|---|---|---|---|
| J1 | First launch, sign in, register a company | Owner | Sign-in → empty workspace → `CompanyFormSheet` |
| J2 | Join a company with an invite code | Staff / Manager | Empty workspace → `JoinCompanySheet` |
| J3 | Approve a join request and set the role and wage | Owner | Automatic dialog / Home card |
| J4 | Add, edit or delete staff | Owner | Staff tab |
| J5 | Mark daily attendance (one person, all, range) | Owner | Attend tab / Home "unmarked today" |
| J6 | Check in with selfie and GPS | Staff / Manager | Check-In |
| J7 | Approve or reject a check-in | Owner / Manager | Attend tab / Approvals |
| J8 | Ask for an advance; owner disburses; recovery in payroll | Staff → Owner | Requests → Finance |
| J9 | Claim an expense; manager / owner approves; settle | Staff → Manager → Owner | Requests → Approvals → Finance |
| J10 | Generate, approve, pay payroll; send the payslip | Owner (+ Manager approves) | Payroll tab |
| J11 | Custom salary slip | Owner | Payroll → `SalarySlipSheet` |
| J12 | Look at the history for one person | Owner | Staff → Ledger |
| J13 | Reports, EPF summary, WhatsApp log, audit trail | Owner | Home → Reports |
| J14 | Change the plan / pay with Razorpay | Owner | Home → Plan |
| J15 | Notifications | All | Bell / push |
| J16 | Appearance, text size, tour again | All | Home (owner) / Check-In screen (staff, manager) |
| J17 | Sign out, switch company | All | Confirmation dialog / company picker |

## 7. Components and design patterns (verified, code)

| Item | Count / state |
|---|---|
| Shared components (`ui/components/`) | `ScreenTopHeader`, `MinimalCard`, `MinimalSectionHeader`, `StatusPill`, `MinimalListRow`, `MinimalEmptyState`, `CollapsibleOptionalSection`, `InitialsAvatar`, `HairlineDivider`, `ConfirmActionDialog`, `ActionableErrorBanner`, `FieldValidationText`, date / time / month pickers, `AttendanceMonthlyCalendarCard`, `OfflineBanner`, `OnboardingTourDialog`, finance widgets |
| `MinimalCard` uses | 66 (only about 6 raw `Card(` uses) |
| `MinimalEmptyState` uses | 28 |
| `ScreenTopHeader` uses | 6 |
| `OutlinedTextField` uses | 80 |
| Corner radius | 211 hard-coded `RoundedCornerShape(n.dp)` in 11 different sizes (12 dp ×122, 10 dp ×46, 999 dp ×20, 14 dp ×11, …). There is no shape token. |
| Raw colours outside the theme | 10, all in `DateTimePickers.kt` (calendar status colours) |
| Hard-coded `fontSize` | 0. Text uses the theme typography. |
| Themes | Light, dark and 3 colour themes (Warm Sand, Forest, Ocean), plus a choice of 6 bundled fonts and custom fonts (`Theme.kt`, `AppearanceSettingsSheet.kt`) |
| Text | About 300 `Text("…")` literals in Kotlin. `strings.xml` has 4 strings. There are no `values-*` language folders, so there is no Hindi or other translation. |
| Icons with `contentDescription = null` | 70 (decorative or labelled by nearby text; each needs a check) |
| Test tags | About 200 `testTag(` uses |
| Unfinished stubs | None found (no "coming soon" or not-implemented text) |

## 8. States (verified, code)

| State | How the app shows it |
|---|---|
| Loading (workspace) | Full-screen spinner; after 8 s, Retry and Sign out |
| Busy (an operation runs) | A linear progress bar at the top. One shared `isBusy` flag for all operations. |
| Slow save | After 12 s the form closes and a long snackbar says "Still saving…" (from #13) |
| Success / error after an action | Snackbar from `feedbackMessage`; forms show the error inline and stay open (from #11) |
| Offline | `OfflineBanner` at the top (from #13; not yet seen on a device) |
| Session expired | `SessionExpiredBanner`, and "Sign In Again" on the error screen |
| Empty lists | `MinimalEmptyState` (28 places) |
| Risky action | `ConfirmActionDialog` (19 places) |

## 9. Android-specific (verified, code)

- Edge-to-edge is on. `Scaffold` uses `WindowInsets.safeDrawing`.
- Adaptive layout: bottom bar under 600 dp wide, navigation rail at 600 dp and wider. Content width is limited to 840 dp.
- System Back: see section 5. Full screens and sheets have their own handlers.
- Permissions: notifications (asked at once after sign-in on Android 13+, with no reason shown first), camera and location (with a reason and an "Open settings" path, from #11), network state.
- Dark mode and text size: supported through the in-app appearance settings. Whether the app follows the system dark mode and font scale by default is not verified.

## 10. Tests and tooling (baseline)

| Item | State |
|---|---|
| App unit tests | 14 test files under `app/src/test` (domain, repository against the Firestore emulator, Robolectric, payments) |
| Instrumented tests | 1 example file (`ExampleInstrumentedTest.kt`) |
| Backend tests | `functions/test/*.test.js` and `functions/rules.test.js` (Firestore rules) |
| CI | `.github/workflows/`: `android-replay-regression.yml`, `mobile-agent-qa.yml`, `selfie-cleanup.yml` |
| QA scripts | `qa/mobile-agent-testers/` |
| Baseline run, this pass | `./gradlew :app:testDebugUnitTest :app:assembleDebug` — result in section 10.1 |

### 10.1 Baseline build and test run

Code: `c892072`, before any #15 change. JDK 21, Windows 11.

| Run | Set-up | Result |
|---|---|---|
| 1 | `./gradlew :app:testDebugUnitTest :app:assembleDebug`, no Firebase emulators | **Failed.** 27 tests ran, 4 failed (`FirebaseException: Connection refused` in the emulator tests). `failFast = true` (`app/build.gradle.kts`, line 146) stopped the run, so the other test classes did not run. Cause: set-up, not code. |
| 2 | Same, with the Auth (9099) and Firestore (8085) emulators running | **Failed.** 1 test: `TimeoutCancellationException` after 10 s on the first `createCompany` write to a cold emulator. `failFast` stopped the run. |
| 3 | Same as 2, emulators warm | **Passed.** 68 tests in 13 classes: 0 failures, 0 errors, 0 skipped. |

Notes for later phases:

- The emulator tests need `firebase emulators:start --only auth,firestore --project demo-no-project` (with `JAVA_HOME` set) before Gradle runs. `firebase emulators:exec` with `./gradlew` fails on Windows because it runs the script through `cmd.exe`; use `gradlew.bat`.
- The 10 s time limit in the emulator tests can fail on a cold emulator (run 2). This is a flaky-test risk for CI, not a product defect.
- #13 reported 59 tests. There are 68 now; the 9 extra tests come from commit `c892072` or from later test files. Not checked further.
- The compiler gave 28 warnings, most of them deprecated icons (for example `Icons.Outlined.ReceiptLong` → the `AutoMirrored` version).

### 10.2 Measurements from #13 (one phone: OPPO CPH2625, Android 15, 1080×2412)

| Check | Value | Source |
|---|---|---|
| Cold start | Median 1247 ms (after #13) | From #13 |
| Payroll list height at 130% text | 1603 px (66% of the screen) | From #13 |
| Accessibility scan (tappable nodes under 48 dp or without a label) | Home 0, Staff 4, Attendance 24, Finance 0, Payroll 0 | From #13 |

These values must be measured again on this baseline before Phase 7 compares against them.

## 11. First observations for Phase 3

These are leads from the code, not audited findings. Phase 3 gives each one a severity and evidence, or drops it.

1. **Navigation state is hand-built.** About 15 boolean flags and tab indices, with no back stack. The Back button and process death may behave in different ways on different screens. `navigation-compose` is a dependency but is not used.
2. **Staff and managers do not have the same structure as owners.** The owner has a bottom bar. Staff have inner tabs. Managers have a bottom bar whose first tab is the staff screen.
3. **Owner settings are on the Home screen.** Plan, Reports, Appearance and Branding are cards on the dashboard. There is no Settings or Profile destination.
4. **The tab label "Attend" is cut short** to fit 5 tabs.
5. **No translations.** All UI text is in Kotlin, in English. The target users are small Indian businesses (assumption A2).
6. **No shape tokens.** 11 corner sizes are used.
7. **Notification permission is asked as soon as the user signs in**, before the user knows why.
8. **Splash adds about 1 s** of fixed animation after the system splash.
9. **One shared busy flag** (also an open item in #13).
10. **The 43 dp calendar cells** are under the 48 dp guidance (open item in #13).
11. **A join request opens a dialog by itself** over the owner's work.
12. **Only Google sign-in.** Staff without a Google account cannot join (assumption A3).

## 12. Assumptions

| # | Assumption | How to check |
|---|---|---|
| A1 | Owners are small-business owners with 1–50 staff, and most use a phone, not a tablet. | Ask the maintainer; look at the store listing |
| A2 | Many staff prefer Hindi or a regional language. | Ask the maintainer |
| A3 | Some staff do not have a Google account or are not comfortable signing in with one. | Ask the maintainer |
| A4 | Owners mostly use the app at the start and end of the day and at month end (payroll). | Needs analytics or interviews |
| A5 | Many users have low-cost devices, small screens and weak networks. | Needs analytics |

## 13. Phase 1 steps that are still open

Tasks 12 and 13 ("run the application and explore it as a real user") need a device. Steps:

1. Connect a phone with USB debugging on, or start an emulator.
2. Start the Firebase emulators and seed demo data. The steps are the same as in #11 and #13.
3. Install the baseline build: `./gradlew :app:installDebug`.
4. Walk journeys J1–J17 for each role. Take a screenshot of each screen and save it in `docs/issue-15/before/`.
5. Measure again: cold start (`adb shell am start -W`, 7 runs), the accessibility scan, 130% text, dark mode, and a small screen (`adb shell wm size 720x1280` and `wm density 320`; reset afterwards).
6. Add the results to sections 4–10 and change "Verified (code)" to "Verified (device)" where the device confirms it.
