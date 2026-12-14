# Product discovery and UX changes (issue #13)

This document records what was measured, what was found, what changed, and what is still open. It follows the UX audit in [ux-audit.md](ux-audit.md) (issue #11).

Status labels used below:

- **Done:** changed and checked on a real phone.
- **Partial:** changed, but only part of it was checked.
- **Not verified:** not measured or not tested.

## 1. Scope and limits

- This is a technical study. No real users were interviewed or observed. There are no personas, surveys or analytics data. Every "user problem" below is a reasoned hypothesis from code and device tests. It must be confirmed with real owners, managers and staff.
- All measurements come from one phone: OPPO CPH2625, Android 15, 1080×2412, density 480. The app ran as a debug build against the Firebase emulators with seeded demo data (1 company, 5 staff, November 2026 payroll).
- "Baseline" is upstream `main` at `8d1fa04`. "After" is this branch. Both builds were installed on the same phone, with the same data and the same signing key.

## 2. Baseline (measured)

| Check | Method | Baseline result |
|---|---|---|
| Cold start | `am start -W`, app force-stopped first, 7 runs | Median 1221 ms (1214–1391) |
| Save with no server connection | Add Staff, then cut the phone's tunnel to the Firestore emulator (adb server restart) and tap Save | The form stayed on "Saving..." for more than 90 s. Cancel is shown enabled but does nothing. The form closed 73 s after the connection came back. |
| Payroll at 130% text size | Font scale 1.3, Payroll, November 2026 | The title, month bar, warning card, action buttons and totals are fixed. The staff list gets 580 px of the 2412 px screen (24%). |
| Dates in lists | Finance, Payroll, Ledger, Attendance | ISO text such as "2026-12-14" and "2026-11-05 • Disbursed" |
| Offline state | Code review | No offline indicator. Writes wait for the server with no time limit. |
| Accessibility scan | uiautomator dump; tappable nodes under 48dp or without a label | Home 0, Staff 4, Attendance 24, Finance 0, Payroll 0 (see section 7) |

## 3. Findings and root causes

1. **A save with weak or no internet traps the user (Must).** The repository calls `set()` / `update()` and then `await()`. Firestore applies the write on the phone at once, but `await()` waits for the server. The forms (from #12) stay open and block Cancel, Back and swipe until the save answers. With no connection that wait has no limit.
2. **No sign of being offline (High).** The app does not watch the network. A user cannot tell "slow" from "offline" from "broken".
3. **Payroll list is squeezed at large text (High).** The payroll header (warning, actions, totals) sits outside the scrolling list. At 130% text it uses three quarters of the screen. This was an open item from #12.
4. **Developer date format (Enhancement).** Stored dates are ISO (`yyyy-MM-dd`) and were shown as stored. #12 fixed some screens with two private helpers; other screens still showed ISO text.
5. **Stale sign-in shows old data with no message (found during testing, not fixed).** When the auth token becomes invalid (seen after an emulator restart: `INVALID_REFRESH_TOKEN`), the app keeps showing cached data, and every save fails with no clear message. It is not clear how often this happens in production. It needs its own issue.

## 4. Decisions (hypotheses to test with real users)

| # | Hypothesis | Decision | Priority |
|---|---|---|---|
| H1 | A user on a weak connection gives up, or kills the app, when a form stays on "Saving..." | Release the form after 12 s; keep the write going; tell the user to keep the app open | Must |
| H2 | Users trust the app more when it says it is offline and that work is kept | Show an offline banner | High |
| H3 | Owners who use large text need to see payroll rows, not only the header | Scroll the header with the list | High |
| H4 | "14 Dec 2026" is read faster and with fewer errors than "2026-12-14" | One shared date formatter for all display text | Enhancement |

Not done, on purpose: a full visual redesign, new screens, or new features. The evidence did not support them, and each would be a large, hard-to-review change.

## 5. Journeys affected

- **Owner adds staff, records an advance or an expense on a weak connection** (H1, H2).
- **Owner or manager reviews and approves payroll with large text** (H3).
- **Anyone reads a list of advances, expenses, payments or attendance** (H4).

The task step counts did not change, so they were not measured.

## 6. What changed

| Change | Files | Status |
|---|---|---|
| Slow save: after 12 s the form gets "success", so it closes. A long snackbar says "Still saving: the connection is slow or offline. Keep the app open. You will see a message when it is done." The busy flag is cleared at the same time, so a pending write does not lock other sheets. The normal success or error message comes when the server answers. | `ui/viewmodel/SalarySaathiViewModel.kt` (`launchWork`), `ui/navigation/SalarySaathiApp.kt` | Done |
| Offline banner: "No internet. You can keep working; changes are sent when you are back online." It uses the default network callback (internet and validated). It is a polite live region for TalkBack. | `ui/components/OfflineBanner.kt` (new), `ui/navigation/SalarySaathiApp.kt`, `AndroidManifest.xml` (`ACCESS_NETWORK_STATE`) | Partial (see section 9) |
| Payroll: the title and month bar stay fixed; the warning, actions, salary-slip button and totals scroll with the list | `ui/screens/PayrollScreen.kt` | Done |
| Dates: `formatIsoDateForDisplay()` ("2026-12-14" → "14 Dec 2026") replaces two private helpers and is used in date fields and lists. Stored values stay ISO. Values that do not parse are shown as they are. Recovery modes show their label, not the enum name. | `ui/components/DateTimePickers.kt`, `FinanceWidgets.kt`, `AdvancesExpensesScreen.kt`, `AttendanceScreen.kt`, `EmployeeLedgerScreen.kt`, `PayrollScreen.kt`, `ReportsAndLogsScreen.kt`, `StaffPortalScreens.kt` | Done |

Removed: the private `prettyDate` (StaffPortalScreens) and `readableDate` (AttendanceScreen) helpers. No features were removed.

## 7. Before and after (same phone, same data)

| Check | Baseline | After | Result |
|---|---|---|---|
| Save with no server connection | Blocked for more than 90 s; Cancel does nothing | Form closes at about 12 s with the "Still saving" message. The new staff member shows in the list at once. | Better |
| Same save, after the connection returns | Form closes 73 s later | Server has the record; "After Offline added to team" shown 20 s after reconnect | Write not lost |
| Payroll list height at 130% text | 580 px (24% of screen) | 1603 px (66% of screen) | 2.8× more room |
| Advance list date | "2026-12-14 • Full next payroll" | "14 Dec 2026 • Full in Next Payroll" | Better |
| Cold start (median of 7) | 1221 ms | 1247 ms | No meaningful change (runs vary by about 200 ms) |
| Accessibility scan | Home 0, Staff 4, Attendance 24, Finance 0, Payroll 0 | Same | No change, no regression |

Screenshots are attached to the pull request, not stored in the repository.

About the accessibility scan: most hits are nodes cut off at the edge of a scroll area (false positives). The real ones are the attendance calendar day cells, 43dp wide by 48dp high. They pass WCAG 2.2 AA (24px minimum) but are under Android's 48dp guidance. They are not changed here.

## 8. Build, tests and review

- Independent code review (separate reviewer, read-only): 1 high and 1 medium finding in the slow-save change, both fixed (message text, busy flag); 1 low finding recorded in section 9. No defects found in the offline banner, payroll scrolling or date changes.

- `./gradlew :app:testDebugUnitTest :app:assembleDebug` on the final code: build successful, 59 unit tests, 0 failures, 0 errors.
- Final build on the device, no server connection: "Still saving" shown from about 12 s to 25 s; the Bulk Attendance sheet could still be cancelled while the save waited; after reconnecting, the record reached the server and "Final Offline added to team" was shown.
- No new unit tests. The changes are UI wiring and a timer in `launchWork`; they were checked on the device as shown in section 7.
- Instrumented (`androidTest`) tests were not run.

## 9. Open items

- **Offline banner not seen on the device.** The test cut only the tunnel to the emulator, and the phone's Wi-Fi stayed on, so Android still reported a working network. Turning off Wi-Fi on the tester's phone was out of scope. To check: open the app, turn on flight mode, and confirm the banner shows and hides.
- **Stale sign-in** (finding 5): needs a separate issue.
- **Several-step operations offline.** Some repository functions (join request, approve join request, delete employee) wait for each write before the next. If the app is closed while offline, the later steps are not written. The slow-save message asks the user to keep the app open; a full fix is to put the steps in one batch.
- **Register company offline.** The new company is selected only after the server confirms, so the workspace stays on the old company until then. The user could register it twice.
- **Shared busy flag.** One `isBusy` flag serves all operations. Two saves at the same time can clear it early. This existed before this change.
- **Attendance calendar cells** at 43dp wide.
- **Not tested:** Android 13 and older, small screens, TalkBack reading of the new banner, Hindi text length, frame timing.
- **No user validation.** H1–H4 are hypotheses until tested with real users.
