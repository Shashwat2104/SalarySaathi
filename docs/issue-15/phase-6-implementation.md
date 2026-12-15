# Issue #15 — Phase 6: implementation

This document records the code changes for issue #15, in the order they were made. Each change names the finding it fixes from the [Phase 3 register](phase-3-ux-audit.md).

Status labels:

- **Built:** compiles, and the unit tests pass (68 baseline tests plus the new ones).
- **Not verified:** not yet seen on a device. Phase 7 checks each change on a phone.

## Batch 1 — P0 (money, privacy, data loss)

| Finding | Change | Files | Status |
|---|---|---|---|
| C1 | "My Payslips" shows only the user's own records, newest first. A manager no longer sees the team's payslips, and the PDF can no longer combine the manager's name with another person's salary. This also fixes C10 (sort order). | `ui/screens/StaffPortalScreens.kt` | Built |
| C2 | Staff cannot choose "Deduct from salary" on their own expense claim. `ExpenseSettlementPicker` has a new parameter, `showSettlementType`; the staff sheet sets it to `false`. A staff claim is always a reimbursement. | `ui/components/FinanceWidgets.kt`, `ui/screens/StaffPortalScreens.kt` | Built |
| C19 | The settlement switch and its label are one `toggleable` row (role Switch, 48 dp). The label no longer changes with the state. | `ui/components/FinanceWidgets.kt` | Built |
| B1 | The delete dialog always starts on "Keep payment history". It stays open until the server answers and shows an error inline. `onDeleteEmployee` now passes `onResult`. | `ui/screens/EmployeesScreen.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| B2 | Add Staff has no default pay type. The validator rejects a missing pay type ("Choose Daily Wage or Monthly Salary."). Under the amount, a hint shows the other unit: "≈ ₹3,90,000 per month (26 working days)" for a daily wage of 15,000. The company's working days are used. | `domain/FormValidators.kt`, `ui/screens/EmployeesScreen.kt`, test in `EnhancementSuiteTest.kt` | Built |
| B3 | Give Advance, Add Expense, the date-range sheet and the salary slip sheet preselect a staff member only when the company has exactly one. With more than one, the owner must choose. The range sheet can now be cleared to no one; Preview stays disabled until someone is chosen. | `ui/screens/AdvancesExpensesScreen.kt`, `ui/screens/BulkAttendanceRangeSheet.kt`, `ui/screens/SalarySlipSheet.kt` | Built |
| A19 | Before sign-out, the app waits up to 3 s for writes saved on the phone to reach the server. If they have not, it shows "Changes not sent yet", with "Stay signed in" and "Sign out anyway". The sign-out text no longer promises that everything is saved. | `data/repository/SalarySaathiRepository.kt` (`pendingWritesSent`), `ui/viewmodel/SalarySaathiViewModel.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |

Not changed, with the reason:

- **C2 in the Firestore rules.** The rules do not check the settlement type when staff create an expense. A deduction claim only affects the staff member's own pay, and the manager and the owner must still approve it. The UI fix is enough for the finding. A rule check can be added later together with a rules test.

## Batch 2 — P1 (daily friction, wrong numbers, blocked approvals)

| Finding | Change | Files | Status |
|---|---|---|---|
| B8 | The staff ledger shows "Net Paid", from PAID payroll records only. Draft and approved records no longer count as paid. "Reimbursed" counts only REIMBURSED expenses that are not deductions. | `ui/screens/EmployeeLedgerScreen.kt` | Built |
| B9 | The expense summary splits approved expenses into "To reimburse in payroll" and "To deduct: −₹Y". A deduction is no longer added to the reimbursement total. | `ui/screens/AdvancesExpensesScreen.kt` | Built |
| B10 | The Approve Advance dialog states the recovery plan before the owner confirms: manual, the full amount from a month, or a fixed amount each month. | `ui/screens/AdvancesExpensesScreen.kt` | Built |
| B11 | On the attendance list, a row with a check-in waiting for review has its status chips and OT button disabled. A note tells the owner to approve or reject the check-in above. This stops a manual mark from overwriting a pending check-in. | `ui/screens/AttendanceScreen.kt` | Built |
| C6 | The manager's approval list shows only check-ins from the last 24 hours, measured from the server time. This matches the 24-hour rule in `firestore.rules`, so the manager no longer sees items that the server will refuse. Older items show as "waiting for the owner". | `ui/viewmodel/SalarySaathiViewModel.kt`, `ui/screens/StaffPortalScreens.kt`, new test `ManagerReviewWindowTest.kt` (3 tests) | Built |
| C7, part of B4 | The shared reason dialog (reject attendance, reject expense, decline advance) stays open until the server answers. It shows "Saving..." and an inline error. The duplicate `RejectExpenseDialog` was removed. | `ui/screens/StaffPortalScreens.kt`, `ui/screens/AttendanceScreen.kt`, `ui/screens/AdvancesExpensesScreen.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| C16 | The manager's "Forward to owner" button is disabled while it saves, shows "Sending...", and shows an error inline. A double tap no longer sends twice. | `ui/screens/StaffPortalScreens.kt` | Built |
| C4 | Staff cannot pick a check-in time. The form says "Check-in time is recorded when you tap Submit." The approval card shows "Received by server", taken from the server timestamp. | `ui/screens/StaffPortalScreens.kt` | Built |
| C11, part of C21 | The check-in form gets the location by itself when permission is already given. The steps are numbered ("1. Take selfie", "2. Get location"). The form shows the address, not raw coordinates. "Why we ask" shows only when a permission is missing. | `ui/screens/StaffPortalScreens.kt` | Built |
| A5 | The join-request dialog opens by itself only when the owner is on Home with no other sheet or screen open. "Review later" is kept after rotation. | `ui/navigation/SalarySaathiApp.kt` | Built |
| A8 | The Home "staff unmarked today" count uses today's date, not the date last chosen on the attendance screen. | `ui/screens/DashboardScreen.kt` | Built |
| A9 | The Home amount has the caption "Net pay this month". When payroll has not run, it shows "Not calculated yet" instead of ₹0. | `ui/screens/DashboardScreen.kt` | Built |
| A12 | List rows and the business switcher have the Button role for screen readers. The quick-action icons no longer repeat the tile title. | `ui/components/MinimalComponents.kt`, `ui/screens/DashboardScreen.kt` | Built |

A13, A14 and A16 were done in Phase 5 (contrast, shapes and calendar colours).

Check for Batch 2: `./gradlew :app:testDebugUnitTest :app:assembleDebug`, with the Auth and Firestore emulators running. BUILD SUCCESSFUL in 6 min 43 s. 71 tests in 14 classes: 0 failures, 0 errors.

## Batch 3 — P2 and P3, review fixes, phone-check fixes

| Finding | Change | Files | Status |
|---|---|---|---|
| B5 | The payroll totals are Gross, Reimbursements, Advance recovery, Other deductions and Net Pay. | `ui/screens/PayrollScreen.kt` | Built |
| B7 | The correction and adjustment dialogs have the chips "Add to pay" and "Recover from pay". | `ui/screens/PayrollScreen.kt` | Built |
| B15 | PENDING shows as "Draft". `salaryStatusLabel` sets the label. | `ui/screens/PayrollScreen.kt` | Built |
| B17 | The missing-attendance notice names the staff. It has an "Open Attendance" button (tag `payroll_open_attendance`). | `ui/screens/PayrollScreen.kt` | Built |
| B20 | The carry-forward line gives the reason in plain words. | `ui/screens/PayrollScreen.kt` | Built |
| B4 | The Adjust, Mark Paid, Reopen and Correction dialogs stay open until the server answers (`onResult`). | `ui/screens/PayrollScreen.kt` | Built |
| B18 | The salary slip sheet asks "Discard changes?" before it discards edits. It asks "Replace the draft slip?" before it replaces a draft. | `ui/screens/SalarySlipSheet.kt` | Built |
| C3 | The staff advance request sends `FULL_NEXT_PAYROLL` and today's date. Staff cannot pick the recovery mode or the date. | `ui/screens/StaffPortalScreens.kt` | Built |
| C8, C9 | The staff payslip has labelled lines, a "Take-home pay" amount, and a "Not final" pill on draft records. | `ui/screens/StaffPortalScreens.kt` | Built |
| C14 | The manager approvals tab opens from a request in `SalarySaathiApp.kt` (`approvalsTabRequest`). | `ui/screens/StaffPortalScreens.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| C17 | The expense amount colour depends on the status. Pending and rejected claims no longer use the green "+₹" colour. | `ui/screens/StaffPortalScreens.kt` | Built |
| C20 | The camera URI is kept with `rememberSaveable`. | `ui/screens/StaffPortalScreens.kt` | Built |
| C21 | The payslip button reads "Download payslip (PDF)". The selfie note says the selfie is "removed after 7 days". | `ui/screens/StaffPortalScreens.kt` | Built |
| — | The attendance submit shows the toast "Attendance sent for approval". | `ui/viewmodel/SalarySaathiViewModel.kt` | Built |
| B12 | A declined advance shows "Declined: ₹X". | `ui/screens/AdvancesExpensesScreen.kt` | Built |
| B13 | A blank FIXED installment shows an error. The field starts empty and has helper text. | `ui/screens/AdvancesExpensesScreen.kt` | Built |
| B4 | The Approve Advance dialog shows "Saving..." and stays open until the server answers (`onResult`). | `ui/screens/AdvancesExpensesScreen.kt` | Built |
| B14 | The staff ledger shows labels instead of raw codes. Dates use the readable format. | `ui/screens/EmployeeLedgerScreen.kt` | Built |
| B16 | The range review has an "Edit selection" button to go back. Dates show as "Sun, 14 Dec". | `ui/screens/BulkAttendanceRangeSheet.kt` | Built |
| B19 | With more than one branch, a new staff member needs a branch. The form says "Choose a branch for this staff member." | `ui/screens/EmployeesScreen.kt` | Built |
| B21 | The delete icon is removed from each staff row. Delete stays in the edit sheet. | `ui/screens/EmployeesScreen.kt` | Built |
| B20 | The calendar chip uses plain labels: "Calendar" and "Show calendar". | `ui/screens/AttendanceScreen.kt` | Built |
| B4 | The overtime dialog shows "Saving..." and stays open until the server answers (`onResult`). | `ui/screens/AttendanceScreen.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| A10 | The Razorpay mode and the debug details show only in debug builds. The sheet title is "Plan and billing". The "Test" pill on Home is removed. | `ui/screens/RazorpayBillingSheet.kt`, `ui/screens/DashboardScreen.kt` | Built |
| A11 | The plan options are selectable radio rows. | `ui/screens/RazorpayBillingSheet.kt` | Built |
| A11 | The EPF row toggles when the user taps the row. | `ui/screens/CompanyFormSheet.kt` | Built |
| A17 | The ledger, the report screen, the branding text and the join wage survive rotation. They use `rememberSaveable`. | `ui/navigation/SalarySaathiApp.kt`, `ui/screens/BrandingSheet.kt`, `ui/screens/JoinRequestApprovalDialog.kt` | Built |
| A18 | The Reports screen has a month bar. The labels are "Approved, not paid" and "Waiting for approval". | `ui/screens/ReportsAndLogsScreen.kt` | Built |
| A20 | The Compose splash is off. The system splash is the only splash. The window background uses `app_background`. `res/values/colors.xml` holds the only `app_background` (light). `res/values-night/colors.xml` was removed later for the light-only default (see "Default theme: Field Ink"). | `ui/navigation/SalarySaathiApp.kt`, `res/values/colors.xml`, `res/values/themes.xml`, `res/values-v31/themes.xml` | Built |
| A3 | The owner tour has 3 task steps. The current step survives rotation. | `ui/components/OnboardingTourDialog.kt` | Built |
| — | The contrast check shows a warning below 4.5:1. It blocks Save below 3:1. `ContrastTest.kt` has 5 tests. | `ui/theme/Contrast.kt`, `ui/theme/Theme.kt`, `ui/screens/AppearanceSettingsSheet.kt`, `ContrastTest.kt` | Built |
| C18 | The expense messages name the payroll month. | `ui/viewmodel/SalarySaathiViewModel.kt` | Built |
| Review | Payroll shows plain payment-method labels and Razorpay text. | `ui/screens/PayrollScreen.kt` | Built |
| Review | Company callbacks show "Select a company first." when no company is selected. | `ui/navigation/SalarySaathiApp.kt` | Built |
| Review | The staff payslip shows "Correction" and "Carried to next month" rows. | `ui/screens/StaffPortalScreens.kt` | Built |
| Review | The Reports approved-expense total excludes deductions. | `ui/screens/ReportsAndLogsScreen.kt` | Built |
| Review | Input borders (`outline`) meet 3:1 contrast. Hairlines stay soft. | `ui/theme/Theme.kt` | Built |
| Review | The range preview is cleared before a new preview loads. | `ui/viewmodel/SalarySaathiViewModel.kt` | Built |
| Review | The wait for pending writes has a timeout (`pendingWritesSent`). | `data/repository/SalarySaathiRepository.kt` | Built |
| A3 | Tour step 1 depends on whether the user has a company. | `ui/components/OnboardingTourDialog.kt` | Built |
| B20 | The legend says "Not marked" instead of "Empty". | `ui/screens/AttendanceScreen.kt`, `ui/components/DateTimePickers.kt` | Built |
| N5 | The check-in button labels use 2 lines, centred. | `ui/screens/StaffPortalScreens.kt` | Built |

Check for Batch 3: the unit tests and the debug build pass. 77 tests in 15 classes, 0 failures.

### Structural batch

| Finding | Change | Files | Status |
|---|---|---|---|
| A6, A7, J17 (S1) | A new Settings screen opens from the profile button at the top right. It has these groups: Account, Company, Company setup, Branches, Plan and billing, Appearance and help, and Notifications. Branches can be viewed and added only, because the repository has no rename or remove function. | new `ui/screens/SettingsScreen.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| A6 (S1) | Reports opens from an icon at the top of Payroll ("Reports and delivery logs"). The Reports, palette, gear and sign-out icons are removed from the Home cards and from the staff top row. | `ui/screens/PayrollScreen.kt`, `ui/screens/DashboardScreen.kt`, `ui/screens/StaffPortalScreens.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| C15, C22 (S2) | Bottom bars: the owner tab is "Attendance". Staff have Today, Requests and History. Managers have Today, Approvals, Requests and History. | `ui/navigation/SalarySaathiApp.kt`, `ui/screens/StaffPortalScreens.kt` | Built |
| C15 (S2) | The staff company switcher rows are 48 dp and show the role. The switcher does not offer "Register company" to staff. | `ui/screens/StaffPortalScreens.kt` | Built |
| A1, A2 (S3) | Owner Home has a "Needs your action" card and a first-run checklist (add staff, share the invite code, mark today's attendance). | `ui/screens/DashboardScreen.kt` | Built |
| J1, J2 (S3) | With no company, the app shows a Welcome screen with two equal choices: join an employer or register a business. The tour shows only after the user has a company. The automatic join dialog is removed. | `ui/screens/DashboardScreen.kt`, `ui/components/OnboardingTourDialog.kt`, `ui/navigation/SalarySaathiApp.kt` | Built |
| C12, C13, J3 (S3) | After a join request, staff see a waiting screen with "Refresh" and "Cancel request". A declined request shows a declined state. An approved staff member with no linked profile sees one clear message. The repository has a new `cancelJoinRequest`. | `ui/screens/DashboardScreen.kt`, `ui/screens/StaffPortalScreens.kt`, `data/repository/SalarySaathiRepository.kt`, `ui/viewmodel/SalarySaathiViewModel.kt` | Built |
| A4, J15 (S4) | The app does not ask for the notification permission at sign-in. It asks with its own question after the first staff request, or when a reviewer has items waiting. It asks once for each user. When the system will not ask again, the Settings row opens the app settings. | `ui/navigation/SalarySaathiApp.kt`, `ui/screens/SettingsScreen.kt`, `data/preferences/UserAppearancePreferences.kt` | Built |
| Review | A deep link closes Settings, Reports and the ledger before it opens its target. | `ui/navigation/SalarySaathiApp.kt` | Built |
| Review | The app stores that it asked for the notification permission. With this flag, the Settings row can tell when the system will not ask again, also after a restart. The row checks again each time the screen comes back. | `ui/screens/SettingsScreen.kt` | Built |
| Review | Cancel join request removes the request and returns the user to the Welcome screen. | `data/repository/SalarySaathiRepository.kt`, `ui/viewmodel/SalarySaathiViewModel.kt` | Built |

Not done, with the reason:

- **Rename or remove a branch.** The repository has `addBranch` and `observeBranches` only. A remove function must also handle staff that use the branch. This is a data change, not a UX change.
- **A reason on the declined state.** The join request has no field for a reason. The declined screen says only that the request was declined.
- **Invite-code tick on the checklist.** The tick for "Share the invite code" is kept for the session only. It is not stored. A code comment marks this shortcut.

Check for the structural batch: the unit tests and the debug build pass (`assembleDebug`). 84 tests in 15 classes, 0 failures.

## Batch 4 — open findings from Phase 7

| Finding | Change | Files | Status |
|---|---|---|---|
| N1 | `recordAttendance` no longer stops when the server read fails offline. The new `readForOfflineWrite` starts one server read and waits up to 5 s (`SERVER_READ_TIMEOUT_MS`). On a timeout or an UNAVAILABLE error, it reads the cache. On a cache miss after a timeout, it waits for the same server read with no limit. Only an UNAVAILABLE error together with a cache miss returns no record. Then the code creates the record with `set()`, and Firestore queues the write. Other errors (for example PERMISSION_DENIED) are still sent to the caller. The written fields are the same, so the rules still pass. | `data/repository/SalarySaathiRepository.kt` | Built. Phone: pass (V-N1) |
| N2 | The status chips on each attendance row are in a `FlowRow`, not a row that scrolls sideways. The chips go onto a second line at 360 dp and at 130 % text size. Each chip is at least 48 dp tall. The testTags and the B11 lock are not changed. | `ui/screens/AttendanceScreen.kt` | Built. Phone: pass (V-N2) |
| N4 | The payslip payment pill shows "Not paid" for PENDING, next to "Not final". | `ui/screens/StaffPortalScreens.kt` | Built. Phone: pass (V-N4) |
| N6 | The camera result callback checks the output file when the camera returns "cancelled". If the file has bytes, the app uses it. If not, the app shows "No photo came back from the camera. Tap Take selfie to try again, or pick a photo from your gallery." The thumbnail read is in `runCatching`. The typed `getParcelableExtra` is used only on API 34 and higher. | `ui/screens/StaffPortalScreens.kt` | Built. Phone: fail (V-N6), see "Still open" |
| B5 | "Other deductions" adds only expense deductions, loan recovery, EPF and other deductions, so it cannot be negative. A new "Correction" line shows the rounded sum of previous-period corrections, with "+" or "−". It shows only when the sum is not zero. The total label is "Net pay". | `ui/screens/PayrollScreen.kt` | Built. Phone: pass (V-B5) |
| A21 | The join approval dialog uses plain text: "Join request", "Wants to join X", "Give a role", "Pay type", "Add as new" and a plain hint for each role. | `ui/screens/JoinRequestApprovalDialog.kt` | Built. Phone: pass (V-A21) |
| A21 | The manager Approvals tabs are a scrollable tab row: "Attendance (n)", "Expenses (n)", "Salary (n)" and "Team (n)". Each label stays on one line. Each tab is at least 48 dp tall. The tag `manager_salary_tab` is kept. The Team list shows role labels, not raw codes. The company menu says "Join another company". | `ui/screens/StaffPortalScreens.kt` | Built. Phone: pass (V-A21) |
| — | Home quick actions: "Quick actions", "Add staff", "Mark attendance" ("Calendar and overtime"), "Give advance" and "Add expense". The tile title and subtitle can use 2 lines. The callbacks and testTags are not changed. Other Home text is in sentence case, and the site count reads "1 site" or "2 sites". | `ui/screens/DashboardScreen.kt` | Built. Phone: pass (V-QUICK) |
| — | The Structural batch code on Home uses the `Spacing` tokens and `MaterialTheme.shapes.medium` instead of fixed values. The look does not change. | `ui/screens/DashboardScreen.kt` | Built |
| A3 | The tour names the tabs that exist now (Staff, Attendance, Payroll, Today, Approvals, Requests, History). The theme tip points to Settings. The last button says "Change theme and text size". | `ui/components/OnboardingTourDialog.kt` | Built. Phone: pass (V-TOUR) |
| S-BARS-OWNER | On a narrow bar (less than 80 dp for each tab), the tab label uses a smaller style that does not grow with the system text size. A `shortcut:` comment marks this limit. | `ui/navigation/SalarySaathiApp.kt` | Built. Phone: fail, see "Still open" |
| S-CHECKLIST | The owner Home tab is kept in a saveable state holder. The invite-code tick and the scroll position stay after a tab change. | `ui/navigation/SalarySaathiApp.kt` | Built. Phone: pass (S-CHECKLIST-TICK) |
| V-T1 | List row titles and subtitles can use 2 lines. This fixes the cut rows on Home and in Settings at 130 %. | `ui/components/MinimalComponents.kt` | Built. Phone: pass, one row still cut |
| V-T1 | On a requested advance, the amount has its own line. "Decline" and "Approve" are on a row below it, so they keep their full width. | `ui/screens/AdvancesExpensesScreen.kt` | Built. Phone: pass |
| V-T1 | The Attendance top row uses fixed gaps. The title can shrink with an ellipsis, so the Calendar chip and the profile button keep their size. | `ui/screens/AttendanceScreen.kt` | Built. Phone: the title is cut, see "Still open" |
| — | Text in sentence case and without jargon: the branch sheet, the company form, the join sheet title, the branding sheet, the "Not run" payroll pill, and the plan sheet ("Payment mode", "Test payments", "Real payments"). The payment messages and the confirm dialog use the same words. The Razorpay key prefixes are not changed. | `ui/navigation/SalarySaathiApp.kt`, `ui/screens/CompanyFormSheet.kt`, `ui/screens/JoinCompanySheet.kt`, `ui/screens/BrandingSheet.kt`, `ui/screens/PayrollScreen.kt`, `ui/screens/RazorpayBillingSheet.kt`, `data/model/SalarySaathiModels.kt`, `ui/viewmodel/SalarySaathiViewModel.kt` | Built. Phone: pass (S-TEXT-LEFTOVERS) |
| Review | The camera encode error and the manager "older check-ins" note use plain words. The note uses the singular for 1. | `ui/screens/StaffPortalScreens.kt` | Built |

No test file and no testTag changed. No new unit test was added for N1. The new logic is a Firestore read fallback, and a test for it needs Firestore mocks.

Check for Batch 4: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 84 tests, 0 failures, 0 errors, 0 skipped.

### Still open after Batch 4

These items were open after Batch 4. Batch 5 fixes most of them. The section "Still open now", at the end of this document, gives the items that are open now.

- **N6 (P0 for staff).** On some phones the selfie does not attach. The photo file is written, but the encode job is cancelled ("The coroutine scope left the composition"). The callback starts the encode in `rememberCoroutineScope` (`StaffPortalScreens.kt`). The staff screen leaves composition when the camera returns, and that cancels the job. A likely trigger is the workspace state (`stateIn` with `WhileSubscribed(5000L)` in `SalarySaathiViewModel.kt`), which goes back to Loading after more than 5 s in the camera. Possible fix: do the encode in `viewModelScope`, or keep the file path in saveable state and encode after the screen comes back. Because of N6, the phone checks C4, B11 and C6 are not run.
- **Owner bottom bar label.** "Attendance" is still cut ("Attendanc") at 360 dp. The narrow-bar style uses `labelSmall`, and `Type.kt` gives `labelSmall` the JetBrains Mono font by default. This monospace font is wider than the body font.
- **Text cut at 130 %.** The Attendance top-row title ("Atten..."), the quick action "Mark attendance" and its subtitle, the Settings "Team invite code" row next to Copy and Share (`SettingsScreen.kt`), and the manager Approvals subtitle.
- **Payroll text.** The missing-attendance notice says "1 active staff have"; it must say "has" for 1. The salary breakdown in `PayrollEngine.kt` shows raw codes ("1P, 0HD, 0PL, 0WO/H") and title case ("Gross Earnings", "Net Payable"). A payroll row does not show its correction, so the row does not add up on its own.
- **Title case leftovers.** The join sheet fields and "Send Request", the payroll adjust dialog, "Generate Payroll", "View Breakdown", "Record Payment", the staff "My Payslips" and "Submit Attendance", the tour "Get Started", "Appearance & Help", the plan sheet "Choose Plan", and the Add Staff sheet ("Add Staff", "Save Staff").
- **Not testable in this rig.** The unlinked-profile state (the app flow cannot reach it), the notification question (the permission is already given and cannot be revoked), and the offline banner (the phone network stays on).

## Batch 5 — last round

| Finding | Change | Files | Status |
|---|---|---|---|
| N6 | The selfie camera callback does not start a coroutine now. It only keeps the returned URI and the thumbnail, and sets `selfieToProcess` (`rememberSaveable`). A `LaunchedEffect(selfieToProcess)` encodes the photo. It tries the saved file, the FileProvider URI, the returned URI and then the thumbnail. A `CancellationException` keeps the flag set, so the work starts again when the screen comes back. Other errors show "The camera photo could not be used. Tap Take selfie to try again, or pick a photo from your gallery." While the photo is processing, the form says "Getting your selfie ready…" and the Take selfie button is disabled. The `selectedCompany` early return comes after all state, launchers and effects. | `ui/screens/StaffPortalScreens.kt` | Built. Phone: fail (V-N6), see "Still open" |
| N6 | The bill photo in the Claim expense sheet uses the same pattern. `billToProcess` and the camera file path are in `rememberSaveable`, and a `LaunchedEffect(billToProcess)` processes the photo. A "cancelled" result with a written file is used. The expense sheet and the advance dialog are called before the `selectedCompany` early return. | `ui/screens/StaffPortalScreens.kt` | Built. Phone: fail (V-N6), see "Still open" |
| S-BARS-OWNER | The narrow-bar label uses `labelMedium` (the proportional body font) at 11 sp, with no letter spacing. It does not grow with the system text size. The bottom bar and rail labels end with an ellipsis when they do not fit. | `ui/navigation/SalarySaathiApp.kt` | Built. Phone: fail (V-BAR), see "Still open" |
| V-T1 | Home quick actions are one column of full-width tiles. The tile title wraps freely. The order, callbacks and testTags are not changed. | `ui/screens/DashboardScreen.kt` | Built. Phone: pass (V-T1) |
| V-T1 | The Attendance Calendar pill is now a 48 dp `IconToggleButton` ("Calendar", tag `toggle_attendance_calendar`). The title takes the remaining width and is not cut. | `ui/screens/AttendanceScreen.kt` | Built. Phone: pass (V-T1) |
| V-T1 | The Settings invite row shows the full code. "Copy" and "Share" are text buttons on a row below the code, each at least 48 dp tall. Their icons have no content description, so a screen reader reads the button text once. The testTags are kept. | `ui/screens/SettingsScreen.kt` | Built. Phone: pass (V-T1) |
| V-T1 | The manager Approvals subtitle is "Check-ins, expense claims and salaries to review." It wraps to 2 lines. | `ui/screens/StaffPortalScreens.kt` | Built. Phone: pass (V-T1) |
| Payroll text | The missing-attendance notice says "1 staff member has" or "N staff members have". The breakdown has no raw codes, for example "Daily pay: 1 day to pay (1 present) × ₹N a day = ₹M" and "Monthly pay: X of Y days to pay × ₹N a day = ₹M". Whole numbers show without ".0" (`dayNumber`). Zero parts and a zero unpaid count are left out. The text uses "Gross earnings", "Net pay" and "Correction from last month". | `domain/PayrollEngine.kt`, `ui/screens/PayrollScreen.kt`, test `PayrollEngineTest.dayNumber_dropsTrailingZero` | Built. Phone: pass (V-PAYROLL-TEXT) |
| Payroll text | A payroll row is a `FlowRow` with "Gross", "Reimbursements", "Deductions" and, when not zero, "Correction". The parts add up to the net pay. | `ui/screens/PayrollScreen.kt` | Built. Phone: pass (V-PAYROLL-TEXT) |
| Text | Sentence case and plain words in the staff screens, payroll, the salary slip sheet, attendance, the join sheet, finance, appearance, branding, the company form, the ledger, staff, billing, reports, the splash, the pickers, the feedback dialog and the tour. Examples: "Submit attendance", "My payslips", "Generate payroll", "View breakdown", "Record payment", "Send request", "Add staff", "Save staff", "Choose plan", "Get started". The enum labels are in sentence case ("Daily wage", "Weekly off", "Waiting for owner"). The business types and the default branch use plain words ("Head office"). A map keeps the chip selected for companies saved with an old business type name. | `data/model/SalarySaathiModels.kt`, `domain/FormValidators.kt`, `data/repository/SalarySaathiRepository.kt`, `ui/navigation/SalarySaathiApp.kt`, many files in `ui/screens/` and `ui/components/` | Built. Phone: staff screens pass; some leftovers fail (V-TEXT), see "Still open" |
| B14 | The staff ledger shows the expense category label, not the raw code (for example "MISCELLANEOUS"). | `ui/screens/EmployeeLedgerScreen.kt` | Built |
| User decision | Add staff and Edit staff ask before they discard typed data, on Back, on a swipe and on a scrim tap. On Material 3 1.3.0, the sheet Back callback did not check `confirmValueChange`, so Back closed a changed form with no question. The sheet now has `shouldDismissOnBackPress = false`, and a `BackHandler` asks the question. | `ui/screens/EmployeesScreen.kt`, test `EmployeeFormDiscardTest.kt` | Built. Phone: pass (V-DISCARD) |

Test changes: `EmployeeFormDiscardTest.kt` presses Back through the sheet dialog (`pressBackOnSheet`), because Espresso is not a unit-test dependency. It also uses "Full name *". `ProductRedesignVerificationTest.kt` uses "Weekly off", "Pending review" and "Show all". `PayrollEngineTest.kt` has one new test. No testTag changed.

Check for Batch 5: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 87 tests in 16 classes, 0 failures, 0 errors, 0 skipped.

### Still open after Batch 5

These items were open after Batch 5. Round 3 and the final round fix most of them. The section "Still open now", at the end of this document, gives the items that are open now. N6 and the phone checks C4, B11 and C6 moved to "Deferred to the next PR".

- **N6 (P0 for staff).** The selfie and the bill photo are still lost when the camera stays open for more than 5 s. A capture under 5 s works. The cause is in `SalarySaathiViewModel.kt`. The workspace state uses `stateIn` with `SharingStarted.WhileSubscribed(5000L)` and `onStart { emit(UiState.Loading) }`. While the camera is in front, the screen stops collecting. After 5 s the flow stops. When the app comes back, the flow starts again and emits Loading. `SalarySaathiApp.kt` then removes the whole Success tree, with `StaffHomeScreen`, its saveable state and the camera launchers. The camera result is dropped, the typed note is lost, and the Claim expense sheet closes. `StaffPortalScreens.kt` cannot prevent this. Possible fix in the ViewModel: do not emit Loading when a Success value exists, or do not stop sharing after 5 s. Because of N6, and because location services stay off on the test phone, the phone checks C4, B11 and C6 are not run. A second limit: if staff take a second photo while the first one is processing, the second photo is not processed.
- **Owner bottom bar label.** "Attendance" still shows as "Attendan..." at 100 % and at 130 % on a 360 dp screen. The label is about 58 dp wide and the word does not fit. Possible fixes: a smaller size, a shorter label, or autosize.
- **Text cut at 130 %.** The Home "Open payroll and payslips" button has a fixed `.height(48.dp)` (`DashboardScreen.kt`). It must use `heightIn(min = 48.dp)`. On Payroll: "Recalculate" and "Approve all", the row subtitle (`maxLines = 1`), and "Adjust" and "Pay" next to "Awaiting manager approval". In the Adjust dialog, the "Other deductions (₹)" label wraps over the field border, and the "Recover from pay" chip text fills its button.
- **Payroll numbers.** The row subtitle and the manager salary card show raw decimals with the wrong plural ("1.0 payable days"). The approve-all dialog says "Approve 1 salaries?". The payslip header uses short codes and raw decimals ("Payable 1.0d • Present 1.0 • Half 0 • Absent 0 • OT 0.0h"). The header pill says "0/3 Paid", with a capital P.
- **Title case leftovers.** The join sheet field "Role / Note (Optional)", and the Appearance sheet title "Appearance & Help".
- **Old stored text.** Payroll records saved before this build keep the old breakdown text ("Gross Earnings", "Net Payable") until they are recalculated. Home activity shows stored audit actions, such as "Generate Payroll". A company saved with an old business type shows the old name ("Construction & Contracting") outside the form.
- **Minor.** The Finance tab title sits about 40 dp lower than the titles on the other tabs.
- **Not testable in this rig.** The unlinked-profile state (the app flow cannot reach it), the notification question (the permission is already given and cannot be revoked), and the offline banner (the phone network stays on).

## Round 3 — kept changes

The tester stopped round 3 before its build. The code changes below were kept. The final round compiled and tested them. The round 3 N6 change in `SalarySaathiViewModel.kt` was removed again on the tester's instruction (see "Deferred to the next PR").

| Finding | Change | Files | Status |
|---|---|---|---|
| S-BARS-OWNER | `NavDestination` has `@StringRes labelRes`. The bar measures each label with `rememberTextMeasurer`. If a label does not fit, the font size goes down by 0.5 sp for each pass, to a minimum of 9 sp. An empty tab list counts as "fits". The bar, the rail and the icon descriptions use the same labels. | `ui/navigation/SalarySaathiApp.kt` | Built. Phone: 100 % pass (V-BAR-100), 130 % fail (V-BAR-130), see "Still open now" |
| V-T1 | Home "Open payroll and payslips" uses `heightIn(min = 48.dp)`, not a fixed height. | `ui/screens/DashboardScreen.kt` | Built. Phone at 130 %: not run (V-T1) |
| V-T1 | Payroll: the header buttons and the row buttons are in a `FlowRow`, so they go onto a new line when they do not fit. The row subtitle can use 2 lines. The Adjust dialog layout is changed for 130 % text. | `ui/screens/PayrollScreen.kt` | Built. Phone at 130 %: not run (V-T1) |
| Payroll numbers | The approve-all dialog says "Approve 1 salary?" for 1. The header pill says "0 of 3 paid". The row subtitle, the payslip header and the manager salary card show plain day counts ("1 payable day", "26 payable days"). | `ui/screens/PayrollScreen.kt`, `ui/screens/SalarySlipSheet.kt`, `ui/screens/StaffPortalScreens.kt` | Built. Phone: pass (V-TEXT) |
| Old stored text | Home recent activity no longer shows stored codes in title case. The final round adds a label map. | `ui/screens/DashboardScreen.kt` | Built. Phone: pass (V-TEXT) |
| Title case | The join sheet field is "Role or note (optional)". | `ui/screens/JoinCompanySheet.kt` | Built. Phone: pass (V-TEXT) |
| Old stored text | A company saved with an old business type name shows the new name. The map is `legacyBusinessTypes`. | `ui/screens/CompanyFormSheet.kt`, `ui/screens/JoinCompanySheet.kt` | Built. Phone: pass (V-STRINGS-owner) |
| Minor | The Finance tab title is at the same height as the other tab titles (`contentWindowInsets = WindowInsets(0, 0, 0, 0)`). | `ui/screens/AdvancesExpensesScreen.kt` | Built. Phone at 130 %: not run (V-T1) |

## Final round — UI text in strings.xml, and small fixes

### UI text moved to resource files

The UI text moved from the Kotlin code to 9 resource files in `app/src/main/res/values/`. The text is in English only. There are no translations (maintainer decision). The code reads the text with `stringResource`, `pluralStringResource` or `stringArrayResource`. A non-composable function or a callback cannot call `stringResource`, so the composable reads that text once before the function. Text built only from data and separators (for example "name • code") stays in the code. The camera and location text stays in the code (see "Deferred to the next PR").

| Group | File | Name prefix | Entries | Source files |
|---|---|---|---|---|
| Staff | `strings_staff.xml` | `staff_` | 105 strings, 1 plural | `StaffPortalScreens.kt` |
| Payroll | `strings_payroll.xml` | `payroll_` | 128 strings, 6 plurals | `PayrollScreen.kt`, `SalarySlipSheet.kt` |
| Finance | `strings_finance.xml` | `finance_` | 112 strings | `AdvancesExpensesScreen.kt`, `EmployeeLedgerScreen.kt`, `FinanceWidgets.kt` |
| Shell | `strings_shell.xml` | `shell_` | 99 strings | `SalarySaathiApp.kt`, `SettingsScreen.kt`, `NotificationPanel.kt` |
| People | `strings_people.xml` | `people_` | 127 strings, 11 plurals | `EmployeesScreen.kt`, `AttendanceScreen.kt`, `BulkAttendanceRangeSheet.kt` |
| Home | `strings_home.xml` | `home_` | 195 strings, 6 plurals | `DashboardScreen.kt`, `AuthScreen.kt`, `CompanyFormSheet.kt`, `JoinCompanySheet.kt`, `JoinRequestApprovalDialog.kt` |
| Settings sheets | `strings_settings-sheets.xml` | `sheets_` | 160 strings | `AppearanceSettingsSheet.kt`, `BrandingSheet.kt`, `RazorpayBillingSheet.kt`, `ReportsAndLogsScreen.kt`, `SplashScreen.kt` |
| Components | `strings_components.xml` | `common_` | 44 strings, 2 string-arrays | `DateTimePickers.kt`, `MinimalComponents.kt`, `FeedbackAndDialogs.kt`, `OnboardingTourDialog.kt`, `OfflineBanner.kt`, `FinanceWidgets.kt` |
| Common | `strings_common.xml` | `common_tour_`, `common_enum_` | 73 strings | `OnboardingTourDialog.kt`, `ui/components/EnumLabels.kt` |

Total now: 1,069 entries (1,043 strings, 24 plurals, 2 string-arrays) in 9 files. The counts come from an XML parse of each file after the leftover text round. The polish round added `strings_common.xml`, and the leftover text round added entries to it and to other files. In the final round, a script check found that each name in the code exists in the files, and that each entry is used.

### Small fixes

| Area | Change | Files | Status |
|---|---|---|---|
| Plurals | Counts use plurals: payable days, half days, overtime hours ("1 hour overtime"), the missing-attendance notice, "Approve N salaries?", sites, join requests, staff not marked, check-ins, expense claims, advance requests, "1 payslip", "Overwrite 1 conflicting record", "Save 1 entry" and "(26 working days)". Only exactly 1 is singular. A `shortcut:` comment marks `payableDaysLabel`, because it follows the English plural rule only. | `ui/screens/PayrollScreen.kt`, `ui/screens/DashboardScreen.kt`, `ui/screens/EmployeesScreen.kt`, `ui/screens/BulkAttendanceRangeSheet.kt` | Built. Phone: pass (V-TEXT) |
| Status label | `salaryStatusLabel` is `@Composable` and reads Draft, Approved, Paid and Reversed from resources. The salary slip locked message uses it: "This month's salary for {name} is already marked Paid. Reopen it on the Payroll screen before you generate a new slip." Before, it showed the raw lower-case status. | `ui/screens/PayrollScreen.kt`, `ui/screens/SalarySlipSheet.kt` | Built |
| Recent activity | Home recent activity maps each known audit code to a fixed label (9 entity codes and 41 action codes, from each audit write in `SalarySaathiRepository.kt`). Brand names keep their case ("WhatsApp", "Razorpay"). An unknown code shows in sentence case. | `ui/screens/DashboardScreen.kt` | Built. Phone: pass (V-TEXT) |
| Short forms | "Bal ₹x" is "Balance ₹x". "₹x/mo" is "₹x/month" in Finance. | `ui/screens/AdvancesExpensesScreen.kt`, `ui/screens/EmployeeLedgerScreen.kt` | Built |
| Sentence case | "Appearance and help", "Save and apply", "Reports and logs", "EPF enabled", "Total EPF liability". | `ui/screens/AppearanceSettingsSheet.kt`, `ui/screens/BrandingSheet.kt`, `ui/screens/ReportsAndLogsScreen.kt` | Built. Phone: pass (V-STRINGS-owner) |
| Validators | Field labels and messages are in sentence case ("Full name", "Mobile or WhatsApp number", "Overtime pay per hour", "Salary start date"). The phone message says "1 digit" for 1. | `domain/FormValidators.kt` | Built. Phone: pass (V-STRINGS-manager) |
| PDF payslip | Headings are in sentence case. Day counts are plain ("26", not "26.0"). Overtime shows as "3 hours". The status shows as "Paid", not "PAID". The labels are "Staff ID" and "Bank account". | `utils/PayslipPdfGenerator.kt` | Built |
| WhatsApp message | "Payable days: 26", "Gross earnings", "Deductions and advance cuts", "Net pay". The share titles are in sentence case. | `utils/WhatsAppDeliveryHelper.kt` | Built |
| Duplicate code | `legacyBusinessTypes` is `internal`. The copy in `JoinCompanySheet.kt` is deleted. | `ui/screens/CompanyFormSheet.kt`, `ui/screens/JoinCompanySheet.kt` | Built |
| Touch targets | These buttons use `heightIn(min = 48.dp)`: Reopen and Correction on Payroll, the shell dialogs (loading, error, session expired, Add branch), Cancel and Close in the company and join sheets, and Decline, Approve and Later in the join approval dialog. The sign-in button uses `heightIn(min = 54.dp)`. | `ui/screens/PayrollScreen.kt`, `ui/navigation/SalarySaathiApp.kt`, `ui/screens/CompanyFormSheet.kt`, `ui/screens/JoinCompanySheet.kt`, `ui/screens/JoinRequestApprovalDialog.kt`, `ui/screens/AuthScreen.kt` | Built |
| Layout | The Staff tab title is at the same height as the other tab titles (`contentWindowInsets`). | `ui/screens/EmployeesScreen.kt` | Built |
| testTags | A `Box` wrapper keeps the old tags: `sign_out_button`, `company_settings_button` and `appearance_settings_button` in Settings, and `delete_employee_<code>` in the edit sheet. Each node has one tag. | `ui/screens/SettingsScreen.kt`, `ui/screens/EmployeesScreen.kt` | Built |

Test change: `ProductRedesignVerificationTest.kt` lines 225-226 expect "Payroll record • salary paid", not "Payroll Record • Salary Paid". This follows the sentence-case change for unknown audit codes. The test still checks that the raw code "PAYROLL_RECORD • SALARY_PAID" is not shown. No testTag changed.

Check for the final round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 92 tests in 17 classes, 0 failures, 0 errors, 0 skipped.

Phone check for the final round (360 dp phone):

- **Pass:** owner screens, sheets and dialogs at 100 % (V-STRINGS-owner). Manager screens at 100 % (V-STRINGS-manager). Staff screens at 100 %, with no camera or location taps (V-STRINGS-staff). The bottom bar at 100 % (V-BAR-100). Plural and plain-number text (V-TEXT). No screen shows a resource name, a raw `%1$s` or a missing word.
- **Fail:** the bottom bar at 130 % (V-BAR-130). See "Still open now".
- **Not run:** the 130 % layout checks (V-T1). The screen changed with no input from the tester, so the tester stopped the run.

## Polish round

This round fixes the items in the old "Still open now" list. Each change was checked in the code.

| Finding | Change | Files | Status |
|---|---|---|---|
| S-BARS-OWNER | Cause of the cut label: the 9 sp lower limit grew with the font scale (11.7 dp at 130 %), so the shrink loop stopped too early. Also, the old slot estimate (360 / 5 − 14 = 58 dp) was slightly too wide. The real slot is (bar width − 8 dp × (n − 1)) / n − 8 dp, which is 57.6 dp at 360 dp with 5 tabs. `navBarLabelSlot` returns this value minus 1 dp for pixel rounding. `rememberNavBarLabelStyle` holds the shrink loop. Its lower limit is `8.dp.toSp()`, a fixed size that does not grow with the font scale. All labels shrink together. The ellipsis is the last fallback only. `AppBottomBar` holds the bar code that was inside `Scaffold`. The bar width does not include the left and right `NavigationBarDefaults.windowInsets`. `NavDestination` and `OwnerDestinations` are `internal`, so the test can use them. The testTags `nav_<route>` and the icon descriptions are not changed. The side rail is not changed. | `ui/navigation/SalarySaathiApp.kt`, new test `BottomBarLabelFitTest.kt` | Built. Test: pass at font scale 1.0, 1.3 and 1.5. Phone: not run (V-BAR) |
| A3 | The tour titles, subtitles and tips are string resources (`@StringRes` fields in `OnboardingTourStep`). `buildOnboardingSteps` keeps its signature and its step counts. The theme tip says "Then open Appearance and help in Settings." "Step N of M" and the testTags are not changed. | `ui/components/OnboardingTourDialog.kt`, new `res/values/strings_common.xml` (22 `common_tour_` strings) | Built. Phone: step 1 pass at 110 %, steps 2 and 3 not run (V-T1) |
| B16 | The range review uses plain words and plurals, for example "1 new • 2 conflicts". Each `RangeAction` maps to a label string and a plural. Zero counts are left out. The review no longer shows the domain note, because it had raw codes ("Already approved as PRESENT"). A locked day shows "Salary for this month is approved or paid". A conflict with a waiting staff entry shows "Staff entry waits for approval". The locked plural is "1 day locked" or "N days locked". The domain file is not changed. | `ui/screens/BulkAttendanceRangeSheet.kt`, `res/values/strings_people.xml` | Built |
| Text | Sentence case and plain words: "₹x/month", "Overtime rate (₹ per hour)", "Branch or site", "EPF applies (12%)", "UPI ID (optional)", "Note (optional)", "GSTIN (optional)", "Extra large". The company form field is "Overtime pay (× normal)", with the helper "1.5 means 1.5 times the normal hourly pay." The validator uses the same field name. | `res/values/strings_people.xml`, `res/values/strings_home.xml`, `data/preferences/UserAppearancePreferences.kt` | Built |
| V-T1 | The Add staff form stacks "Staff ID" and "Overtime rate" as full-width fields, so the long label is not cut. The company form stacks "Working days" and "Overtime pay" in the same way. The focus order and the testTags are not changed. | `ui/screens/EmployeesScreen.kt`, `ui/screens/CompanyFormSheet.kt` | Built. Phone: not run (V-T1) |
| A10 | The plan sheet status words are in lower case after a colon: "Test payments: not set up yet", "Test payments: available", "Real payments: not set up yet. Contact support to turn them on." The plan line says "PDF payslips, attendance and WhatsApp". | `res/values/strings_settings-sheets.xml` | Built |
| A18 | The Reports "Staff paid" value counts the records with the status PAID. Payroll counts "paid" with the same rule, so the two screens show the same number. Total earned and Net pay still add up all records for the month. | `ui/screens/ReportsAndLogsScreen.kt` | Built |
| — | The payslip header and the branding preview say "Phone:", not "Ph:". | `domain/DocumentBranding.kt` | Built |
| Payroll text | The approve confirm button says "Approve" for 1 salary and "Approve all" for more (`payroll_approve_all` is a plural). | `ui/screens/PayrollScreen.kt`, `res/values/strings_payroll.xml` | Built |
| — | A manager who opens Claim expense sees "Another manager or the owner reviews this claim." Staff keep "Your manager and then the owner review this claim." The repository status flow is not changed. No camera or bill photo code is changed. | `ui/screens/StaffPortalScreens.kt`, `res/values/strings_staff.xml` | Built |

Test changes: new `BottomBarLabelFitTest.kt`. It sets the font scale through `LocalDensity` and draws the real `AppBottomBar` at 360 dp. For each owner label it reads the text layout and asserts 1 line, no ellipsis, and a line end inside the label width. No other test file changed. No testTag changed. Result: at 100 % the labels shrink to 10.5 sp to fit.

Check for the polish round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 96 tests in 19 classes, 0 failures, 0 errors, 0 skipped. The first run stopped at the 2-minute test timeout on the low-memory computer. The second run passed.

Phone check for the polish round (Samsung SM-M307F, 360 dp). The Oppo phone is not available for this round:

- **Pass:** first-time setup. The APK installed, the owner signed in, and the tour showed step 1.
- **Not run:** V-BAR, V-T1 at 130 %, and the theme checks. The phone locked after 60 s, and then someone opened the phone Settings app. The tester stopped the run, as the rules say.
- **Note:** the APK on the phone was built before the review fixes. Run the phone check again with the current APK.

## Leftover text round

This round moves the remaining screen text outside camera and location code to resource files, and fixes the last text defects from Phase 7 (N31, N33, N34, N35, N37). Each change was checked in the code.

| Finding | Change | Files | Status |
|---|---|---|---|
| N33, N35 | Enum labels on screens come from string resources. The new file `EnumLabels.kt` has one `@Composable displayLabel()` extension for each of 11 enums (role, plan, attendance status, approval status, recovery mode, advance type, expense category, settlement type, custom salary field, payment status, WhatsApp status). The screens call `displayLabel()`, not the model `label`. An unknown stored code shows through `humanizeEnumLabel`, not as a raw code such as "HALF DAY". The model `label` stays for non-UI code (repository, payroll engine, PDF, WhatsApp). "Food & Tea" and "Tools & Hardware" are now "Food and tea" and "Tools and hardware". | new `ui/components/EnumLabels.kt`, `data/model/SalarySaathiModels.kt`, `res/values/strings_common.xml` (51 `common_enum_` strings), `AdvancesExpensesScreen.kt`, `AttendanceScreen.kt`, `BulkAttendanceRangeSheet.kt`, `PayrollScreen.kt`, `RazorpayBillingSheet.kt`, `ReportsAndLogsScreen.kt`, `SalarySlipSheet.kt`, `SettingsScreen.kt`, `EmployeeLedgerScreen.kt`, `FinanceWidgets.kt`, `CompanyFormSheet.kt`, `StaffPortalScreens.kt` | Built |
| — | Staff screens: "Not paid" and the 5 expense stage labels ("Waiting for manager", "Waiting for owner", "Approved", "Settled in salary", "Rejected") are string resources. The note "N older check-ins waiting for the owner" uses a plural. The tag `manager_owner_only_pending` is kept. | `ui/screens/StaffPortalScreens.kt`, `res/values/strings_staff.xml` | Built |
| — | Ledger and finance: the overtime pill reads "Present +2 h" (before: "+2.0h"). The payment method labels (Bank, Bank transfer, UPI, Cash, Razorpay) and the 4 expense settlement lines ("Deduct from {month} salary", "Reimburse in {month} salary", "Deducted in salary", "Reimbursed in salary") are string resources. | `ui/screens/EmployeeLedgerScreen.kt`, `ui/components/FinanceWidgets.kt`, `res/values/strings_finance.xml` | Built |
| N34 | The plan prices read "₹0 a month", "₹199 a month" and "₹499 a month", not "/mo". | `data/model/SalarySaathiModels.kt` | Built |
| Review | The payment and attendance messages do not show raw codes or the Razorpay payment ID. They use plain plurals ("1 salary", "2 salaries") and lower-case "plan", "owner" and "manager". The checkout description is "{plan} monthly plan". The messages are still English text in the ViewModel (see "Still open now"). | `ui/viewmodel/SalarySaathiViewModel.kt` | Built |
| N31, N37 | No change in this round. The polish round fixed both: "1 new • 2 conflicts" (B16 above) and "Staff paid" (A18 above). | — | Built |
| Hygiene | `.gitignore` ignores JVM crash logs (`hs_err_pid*.log`, `replay_pid*.log`). The crash logs and a saved web page (`page.html`) at the project root are deleted. They were never tracked. | `.gitignore` | Done |
| Evidence | 6 screenshots are deleted. 5 `theme-after-*` shots (Attendance, Built-in themes, Home, Settings, Staff) showed a real person's photo from another app. The sixth was a temporary copy of `V-B5-dialog-filled.png`. | `docs/issue-15/evidence/` | Done |

Not moved, on purpose: camera, selfie, bill photo and location text (see "Deferred to the next PR"), and text built only from data and separators.

Changed files for the whole branch: 43 modified app files and `.gitignore`. 21 new app files: 6 Kotlin files (`DayCountFormat.kt`, `EnumLabels.kt`, `SettingsScreen.kt`, `AppNightMode.kt`, `Contrast.kt`, `Spacing.kt`), 9 `strings_*.xml` files and 6 test files (`BottomBarLabelFitTest`, `ContrastTest`, `EmployeeFormDiscardTest`, `FieldInkThemeTest`, `ManagerReviewWindowTest`, `ThemeSystemModeTest`). The new files are untracked, so each one must be added with `git add`.

No test file and no testTag changed in this round.

Check for the leftover text round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 96 tests in 19 classes, 0 failures, 0 errors, 0 skipped. Phone: not run.

## Default theme: Field Ink

The tester made these decisions. Do not change them in this PR.

| Area | Change | Files | Status |
|---|---|---|---|
| New theme | The new built-in theme "Field Ink" (`BuiltInThemePreset.FIELD_INK`) is the first in the Built-in themes list. The other themes are not changed and stay available. | `data/preferences/UserAppearancePreferences.kt`, `ui/theme/Theme.kt` | Built. Test: `FieldInkThemeTest` |
| Default | Field Ink is the default for a new user, after a reset, and for an unknown theme id. A user who saved a theme keeps it. There is no migration. | `data/preferences/UserAppearancePreferences.kt` | Built. Test: `FieldInkThemeTest`, `EnhancementSuiteTest` |
| Light only | Field Ink is light also when the phone uses dark mode. The app is dark only when the user picks a dark theme. "System Auto" still follows the phone. | `ui/theme/Theme.kt` | Built. Test: `FieldInkThemeTest` |
| System bars | The status bar and navigation bar icons follow the app theme, not the phone (`SideEffect` in `SalarySaathiTheme`). This also fixes dark icons on a dark background for Midnight Graphite and Ocean Slate on a light phone. | `ui/theme/Theme.kt` | Built |
| Sheet bars | `FollowAppThemeNightMode` sets the night bits of `LocalConfiguration` from the app colour scheme. Thus `isSystemInDarkTheme()` follows the app theme, and the bottom sheet windows get the correct status bar icons. `SalarySaathiApp` wraps its content in it. | new `ui/theme/AppNightMode.kt`, `ui/navigation/SalarySaathiApp.kt`, new test `ThemeSystemModeTest.kt` (3 tests) | Built. Test: pass. Phone: not run (TH-SHEET) |
| Start-up background | `res/values-night/colors.xml` is removed, so the start-up background is light on a dark phone. A user with a dark theme can see a short light frame at start-up. | `res/values/colors.xml` | Built |
| Text | The delete theme message says the app goes back to "the default theme, Field Ink". | `res/values/strings_settings-sheets.xml` | Built |

The tester compared 3 designs after research. A script calculated the contrast again, and all colour pairs pass. Screenshots before the change: `evidence/theme-before-*.png` (light and dark: Home, Payroll, built-in themes; dark also: Attendance, Settings, Staff). Screenshots after the change (Welcome and built-in themes, light and dark phone): `evidence/theme-after-light-welcome-default.png`, `evidence/theme-after-light-welcome-builtin-themes-default.png`, `evidence/theme-after-dark-welcome-default.png`, `evidence/theme-after-dark-welcome-builtin-themes-default.png`, `evidence/theme-after-dark-t1-welcome.png` and `evidence/theme-after-dark-t1-builtin-themes.png`. The phone checks TH-SCREENS, TH-SWITCH, TH-130 and TH-CONTRAST were not run in the polish round.

## Close-out round

This round fixes N41 and B6, and moves the last English text outside camera and location code to resource files. Each change was checked in the code, and the review fixes are included.

| Finding | Change | Files | Status |
|---|---|---|---|
| N41 (F3) | The expense card has the same layout as the advance card. The status pill is on its own row. Reject and Approve are on the next row, at the right. Approve opens `ConfirmActionDialog` ("Approve this expense?"). The text for a reimbursement is "This approves ₹X for {name}." The text for a deduction is "This takes ₹X from the salary of {name}." The testTags `reject_expense_button` and `approve_expense_button` are not changed. | `ui/screens/AdvancesExpensesScreen.kt`, `res/values/strings_finance.xml` | Built. Phone: pass (C-N41, at 100 % and 130 %) |
| B6 (F7) | The payroll Adjust dialog shows "New net pay: ₹X" while the user types (new tag `adjust_new_net_pay`). The preview uses the same `PayrollEngine` call as the save. The maximum advance recovery is the open advance balance, and not more than the net pay. A higher value shows the error "You can recover up to ₹X" and disables Save. | new `domain/AdjustmentPreview.kt`, `ui/screens/PayrollScreen.kt`, `res/values/strings_payroll.xml`, new test `AdjustmentPreviewTest.kt` (4 tests) | Built. Test: pass. Phone: pass (C-B6, with a limit of ₹0 only) |
| ViewModel text | All user messages in the ViewModel are string resources (61 call sites, with plurals for counts). The constructor is not changed. Two private helpers read the text through the application `Context` of the default `FirebaseApp`. `SLOW_SAVE_MESSAGE` is a `val`, not a `const val`. The payout message is in sentence case: "You can still mark the salary as paid by UPI, bank or cash." | `ui/viewmodel/SalarySaathiViewModel.kt`, new `res/values/strings_messages.xml` | Built. Phone: pass (C-MSG) |
| Validator text | All messages, field labels and examples in the validators and the error handler are string resources. The public API is not changed. `AppStrings` reads the text through `ActivityThread.currentApplication()` (a `shortcut:` comment gives the upgrade path). The overtime multiplier error uses the same resource as its field label. Plain words: "Web address", "date and time", "storage or network error", "Sign in again", "Check the values you entered". | `domain/FormValidators.kt`, `utils/AppErrorHandler.kt`, new `res/values/strings_validation.xml`, `EnhancementSuiteTest.kt` (new checks) | Built. Test: pass. Phone: fail (C-VALID, see "Still open now") |
| PDF text | All payslip PDF labels are string resources. The hours use a plural. The wording is not changed. | `utils/PayslipPdfGenerator.kt`, new `res/values/strings_payslip.xml` | Built. Phone: pass (C-PDF) |
| Theme picker (F6) | The theme and font names and subtitles come from resources, in sentence case and with "and", not "&". Examples: "System auto", "High contrast", "Plus Jakarta and Inter". The enum entries and theme ids are not changed. | `ui/components/EnumLabels.kt`, `ui/screens/AppearanceSettingsSheet.kt`, `res/values/strings_common.xml` | Built. Phone: pass (C-THEMES) |
| Jargon text (F5) | "Adv" is "Advance". "OT" is "overtime". "payroll &amp; login" and "Advances &amp; expenses" use "and". The attendance row button and subtitle use one plural, for example "2 hours overtime". The unused `people_ot_hours_button` and `splash_tagline` are removed. | `res/values/strings_people.xml`, `res/values/strings_home.xml`, `res/values/strings.xml`, `ui/screens/AttendanceScreen.kt` | Built. Phone: pass (C-JARGON, no overtime row on screen) |

UI text files now: 12 `strings_*.xml` files, plus `strings.xml`. The 12 files have 1,340 entries (1,307 strings, 31 plurals, 2 string-arrays). The new files are `strings_messages.xml` (64 strings, 4 plurals), `strings_validation.xml` (119 strings, 2 plurals) and `strings_payslip.xml` (47 strings, 1 plural). The counts come from an XML parse of each file after the review fixes.

Check for the close-out round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 103 tests in 20 classes, 0 failures, 0 errors, 0 skipped.

Phone check for the close-out round (Samsung SM-M307F, 360 dp, 100 % and 130 %): C-N41, C-B6, C-MSG, C-THEMES, C-JARGON and C-PDF pass. C-VALID fails. Evidence: `evidence/C-*.png`.

## Final round — close-out phone fixes

This round fixes the defects that the close-out phone check found. The phone check of the last text round (below) checked these fixes. Evidence: `evidence/G-*.png`. There is no PDF screenshot.

| Finding | Change | Files | Status |
|---|---|---|---|
| C-VALID | The overtime rate error uses the field label on screen and shows the limit as money: "Overtime rate (₹ per hour) can be at most ₹50,000." The unused `validation_label_overtime_rate` is removed. Three validator labels now match the screen: "Main branch", "Working days a month", "Other WhatsApp number". | `domain/FormValidators.kt`, `res/values/strings_validation.xml`, `EnhancementSuiteTest.kt` (new check) | Built. Test: pass. Phone: pass (F-OTERR) |
| Other validator text | The amount limit error shows a grouped amount, for example "₹1,00,00,000". The date order error names the start date, for example "Salary start date must be on or after the joining date (1 May 2026)." | `domain/FormValidators.kt`, `res/values/strings_validation.xml` | Built |
| Add staff discard | Cancel asks the same discard question as Back and swipe when the form has changes. An unchanged form closes at once. A change to only the branch also asks. | `ui/screens/EmployeesScreen.kt`, `EmployeeFormDiscardTest.kt` (2 new tests) | Built. Test: pass. Phone: pass (F-OTERR, F-CANCEL) |
| Add staff on config change | The sheet, the edited staff member and the typed values use `rememberSaveable`. A rotation or a font size change keeps the sheet open with the typed values. The fields are keyed by the staff id, so a live data update does not clear the typed values. All testTags are kept. | `ui/screens/EmployeesScreen.kt`, `EmployeeFormDiscardTest.kt` (`StateRestorationTester` test) | Built. Test: pass. Phone: pass (F-ROTATE) |
| Payslip PDF | The PDF prints the business type in plain words ("Construction and contracting") and dates as "14 Dec 2026". The status uses the app words ("Draft", not "Pending"). "How this was calculated" is built from the record fields, so the sum adds up to the net pay, with the correction from last month. The wrong "Due from earlier months" row is removed. Stored data is not changed. | `utils/PayslipPdfGenerator.kt`, `res/values/strings_payslip.xml` | Built. Phone: pass (F-PDF). Evidence: None (text check only; the PDF header shows a test address) |
| Adjust preview | When the typed advance recovery is over the limit, "New net pay" includes it. The error and the disabled Apply button do not change. | `domain/AdjustmentPreview.kt`, `AdjustmentPreviewTest.kt` (new checks) | Built. Test: pass. Phone: pass (F-ADJUST) |
| Manager salary card | The card has a clear gap between the subtitle and the amount at 130 % text. | `ui/screens/StaffPortalScreens.kt` | Built. Phone: pass (F-MGRCARD) |

Check for the final round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 106 tests in 20 classes, 0 failures, 0 errors, 0 skipped. The first run stopped at the 2-minute test timeout on the low-memory computer. The second run passed.

## Last text round

This round removes the last English model labels and old words from the screen text. Each change was checked in the code, and the review fixes are included.

| Area | Change | Files | Status |
|---|---|---|---|
| Text size names | The text size chips read their names from resources: "Small", "Default", "Large", "Extra large". The new `FontSizePreset.displayLabel()` follows the other enums in `EnumLabels.kt`. The testTags `font_size_<name>` are not changed. | `ui/components/EnumLabels.kt`, `ui/screens/AppearanceSettingsSheet.kt`, `res/values/strings_common.xml` | Built. Phone: pass (L-FONTNAMES) |
| WhatsApp message | The status words in the "Payslip saved" message, the payslip message body and the two share titles are string resources. The message says "opened in WhatsApp", not "opened in whatsapp". The payment status uses the `common_enum_payment_*` strings. | `ui/viewmodel/SalarySaathiViewModel.kt`, `utils/WhatsAppDeliveryHelper.kt`, `res/values/strings_messages.xml` | Built. Phone: not run (L-SHARE, see below) |
| Error messages | The repository error messages are plain English in sentence case. A check with no message no longer shows "Failed requirement." or "Required value was null.". A message no longer shows a raw status or an ISO date. The slip message names the real status: "a paid salary" or "a reversed salary" says "You cannot make a new slip for this month." "An approved salary" says "Reopen it before you make a new slip." The conditions are not changed. | `data/repository/SalarySaathiRepository.kt` | Built |
| Staff word | User text says "staff" and not "employee": "Add staff", "Staff (N selected)", "No active staff to mark.", "Select staff member", "Sample staff member", "Other staff are not affected.", the draft payroll plural ("1 staff member", "N staff members") and others. "disburse advance" is "pay advance". "dispatch payslip" is "send payslip". The join error title is "Could not find the company". The keys are not changed. | `res/values/strings_people.xml`, `strings_home.xml`, `strings_messages.xml`, `strings_payroll.xml`, `strings_settings-sheets.xml`, `strings_staff.xml` | Built. Phone: pass (L-STAFFWORD, L-JOINERR) |

No test file and no testTag changed in this round. No Firestore field or stored value changed.

Check for the last text round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 106 tests in 20 classes, 0 failures, 0 errors, 0 skipped.

Phone check for the final round and the last text round (360 dp phone, 100 % and 130 %, emulator data from a seed script):

- **Pass:** start-up and sign-in for owner, manager and staff, with Field Ink light on a dark phone (SMOKE). F-OTERR, F-CANCEL, F-ROTATE, F-PDF, F-ADJUST, F-MGRCARD, L-FONTNAMES, L-STAFFWORD, L-JOINERR. Manager and staff screens at 130 % (R13-MANAGER, R13-STAFF).
- **Fail:** owner Staff tab at 130 % (R13-OWNER). See "Still open now".
- **Not run:** L-SHARE. WhatsApp is installed on the test phone, so the share opens WhatsApp directly and shows real chats. The share titles were checked in the code only.

## Phone defect round 2

This round fixes the defects that the phone check of the last text round found. The review fixes are included. Evidence: `evidence/H-*.png`. There is no PDF screenshot.

| Finding | Change | Files | Status |
|---|---|---|---|
| Staff card at 130 % | The rate and "Advance ₹3,000" are in a `FlowRow`. When they do not fit, the advance goes onto its own line. The rate reads "₹15,000 a month" or "₹650 a day", not "/month" or "/day". The keys are not changed. | `ui/screens/EmployeesScreen.kt`, `res/values/strings_people.xml` | Built. Phone: pass (H-STAFFCARD) |
| Pay type chips | The "Daily wage" and "Monthly salary" chips are in a `FlowRow` and have no `weight`. Each chip is as wide as its text, so the text does not touch the border at 130 %. Each chip is 48 dp tall. The testTags are kept. | `ui/screens/EmployeesScreen.kt` | Built. Phone: pass (H-STAFFCARD) |
| Calendar tone | Weekly off and holiday days have their own neutral tone, not the half-day tone. A screen reader says "Weekly off" or "Holiday". The legend "Half" count includes only half days. The legend has a new entry, "Weekly off or holiday", with no count. A rejected off day still shows as absent. | `ui/components/DateTimePickers.kt`, `res/values/strings_components.xml` | Built. Phone: pass (H-CAL), weekly off only |
| Money format | `formatInr` shows paise with 2 digits ("₹378.60"). Whole amounts show no decimals ("₹600"). This applies to all screens, the PDF and the WhatsApp text. `readableExplanation` also adds the second digit to stored records that have "₹378.6". | `data/model/SalarySaathiModels.kt`, `domain/PayrollEngine.kt`, test `PayrollEngineTest.kt` (2 new tests) | Built. Test: pass. Phone: pass (H-MONEY) |
| Overtime hours | The breakdown shows "2 hours" and "1 hour", not "2.0 hours" or "1.0 hours" (`dayNumber`). `readableExplanation` uses the same format for stored records. | `domain/PayrollEngine.kt`, test `PayrollEngineTest.kt` (1 new test) | Built. Test: pass. Phone: pass (H-MONEY) |
| PDF overtime line | "How this was calculated" starts with base pay, adds overtime and other additions, and then shows gross earnings. Example: "Base pay ₹14,711.54 + Overtime ₹216.34 (2 hours × ₹108.17 an hour) = Gross earnings ₹14,927.88". When the sum has too many lines, the PDF cuts lines in the middle. The net pay line and the carry-forward line always print. | `utils/PayslipPdfGenerator.kt`, `res/values/strings_payslip.xml` | Built. Phone: pass (H-PDF). Evidence: None (text check only; the PDF header shows a test address) |
| Plain words | The offline error says "Could not connect. Check your internet and try again." The database error says "Could not finish this action. What you entered is kept. Please try again." The busy error says "there were too many requests". | `res/values/strings_validation.xml` | Built. Phone: code check only (H-TEXT) |
| Money in errors | The money examples and limits in validator errors use `formatInr`, for example "for example, ₹18,000" and Indian grouping ("₹1,50,000"). The strings use `%N$s` with no "₹" prefix. The salary field accepts only digits and ".", so a typed comma does no harm. | `domain/FormValidators.kt`, `res/values/strings_validation.xml` | Built. Test: pass. Phone: pass (H-TEXT) |

No testTag changed. No Firestore field or stored value changed. `PayrollEngineTest.kt` has 3 new tests.

Check for this round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 109 tests in 20 classes, 0 failures, 0 errors, 0 skipped.

Phone check for this round (360 dp phone, 130 %, emulator data from a seed script): H-STAFFCARD, H-CAL, H-MONEY, H-PDF and H-TEXT pass. The test data has no holiday record, so only the weekly off tone was checked. The offline message was checked in the code only. The phone check found 4 minor items. See "Still open now".

## Last minor round

This round fixes the minor items that the phone check of phone defect round 2 found. The review fix is included. Evidence: `evidence/M-*.png`.

| Finding | Change | Files | Status |
|---|---|---|---|
| Text size chip (G-D5) | The text size chips are in a `FlowRow`, not in a row that scrolls sideways. At 360 dp, "Extra large" goes onto a second line and shows in full. The testTags `font_size_<name>` are kept. | `ui/screens/AppearanceSettingsSheet.kt` | Built. Phone: pass (M-CHIP, 100 % and 130 %) |
| Sign-in note | The note says "Your records are saved to your account", not "Private cloud ledger synced to your account". | `res/values/strings_home.xml` | Built. Phone: pass (M-TEXT) |
| Calendar off days (H-D1) | A weekly off or holiday cell shows the bold text mark "Off", not a dot. The legend entry "Weekly off or holiday" uses the same mark. In the all-staff view, a day with off staff and other staff shows the dots on one line and "Off" on the line below, so the mark is not cut at 130 % (review fix). The screen reader does not read the mark, because the day label already gives the status. | `ui/components/DateTimePickers.kt`, `res/values/strings_components.xml` | Built. Phone: pass (M-CAL) |
| Calendar legend (H-D2) | The one-staff view keeps the counts, for example "Present (11)". The all-staff view shows the legend with no counts ("Present", "Half", "Absent", "Not marked"), because one day can have many statuses. | `ui/components/DateTimePickers.kt`, `res/values/strings_components.xml` | Built. Phone: pass (M-CAL) |
| Calendar spoken text (H-D3) | The screen reader says "weekly off" and "holiday" in lower case, for example "6 December 2026, weekly off". | `ui/components/DateTimePickers.kt`, `res/values/strings_components.xml` | Built. Phone: pass (M-CAL) |
| Payslip PDF heading (H-D4) | The PDF heading says "Staff details". | `res/values/strings_payslip.xml` | Built. Phone: pass (M-PDF). Evidence: None (text check only; the PDF header shows a test address) |
| Bills repaid sign | The PDF line "Bills repaid (not salary)" shows "+" only when the amount is more than ₹0. A zero amount shows "₹0", the same as the salary slip in the app. | `utils/PayslipPdfGenerator.kt`, `res/values/strings_payslip.xml` | Built. Phone: pass (M-PDF). Evidence: None (text check only; the PDF header shows a test address) |
| Branding text (F4) | The payslip header labels "Phone:" and "GSTIN:" and the logo, header and footer errors are string resources. They use the existing `AppStrings` helper. No function signature changed. | `domain/DocumentBranding.kt`, `res/values/strings_payslip.xml` | Built. Phone: pass for "Phone:" (M-PDF). GSTIN: not checked (the test company has no GSTIN) |
| Last literal (F3) | The message "Your staff profile is not set up yet. Ask the owner." is the string `staff_profile_not_set_up`. The words are not changed. | `ui/navigation/SalarySaathiApp.kt`, `res/values/strings_staff.xml` | Built |
| Money format | No code change. `formatInr` already shows 2 paise digits or none. The new test `FormatInrTest.kt` checks ₹0, ₹600, ₹15,000, ₹378.60, ₹14,711.54, ₹12,34,567.50, -₹500 and -₹12.30. | new test `FormatInrTest.kt` | Built. Test: pass. Phone: pass (M-MONEY) |
| Evidence | The lead deleted `G-F-PDF.png` and `H-PDF.png`, because the PDF header shows the address and the phone numbers of the test company. The F-PDF and H-PDF rows now give "None (text check only; the PDF header shows a test address)" as evidence. The open item "remove the address from the evidence" is done. | `docs/issue-15/evidence/` | Done |

No testTag changed. No Firestore field or stored value changed. The theme is not changed. No camera or location code is changed.

Check for this round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 112 tests in 21 classes, 0 failures, 0 errors, 0 skipped.

Phone check for this round (360 dp phone, 100 % and 130 %, emulator data from a seed script): M-CHIP, M-CAL, M-PDF, M-MONEY, M-TEXT and the owner, manager and staff sign-in (M-SMOKE) pass. The PDF was checked as text only. No screenshot shows a PDF or a company header. The phone check found 4 minor items. See "Still open now".

## Zero sign round

This round fixes the minor items that the phone check of the last minor round found. The review fix is included. Evidence: `evidence/Z-*.png`. There is no PDF screenshot.

| Finding | Change | Files | Status |
|---|---|---|---|
| Zero signs (payroll card) | The card strip shows "+" or "-" only when the rounded amount is not zero. A zero amount shows "Reimbursements ₹0" and "Deductions ₹0". A correction that rounds to zero does not show. `payroll_part_reimbursements` and `payroll_part_deductions` take the sign as an argument, the same as `payroll_part_correction`. | `ui/screens/PayrollScreen.kt`, `res/values/strings_payroll.xml` | Built. Phone: pass (Z-PAYCARD, 100 % and 130 %) |
| Zero signs (breakdown text, review fix) | `readableExplanation` changes "Reimbursements +₹0" to "Reimbursements ₹0" and "Deductions -₹0" to "Deductions ₹0" when the text shows. The match includes the line end, so "+₹0.50" keeps its sign. Old stored records also get the fix. The stored text does not change. | `domain/PayrollEngine.kt`, test `PayrollEngineTest.readableExplanation_zeroAmountsHaveNoSign` | Built. Test: pass. Phone: pass (Z-PAYCARD, "View breakdown") |
| Zero signs (ledger and finance) | The new helper `signedInr` gives "+₹X" or "-₹X", and plain "₹0" for an amount that rounds to zero. The advance history, "Bills repaid", the ledger correction line, the deduction expense amounts, the staff expense row and the staff payslip lines use it. | `ui/components/FinanceWidgets.kt`, `ui/screens/EmployeeLedgerScreen.kt`, `ui/screens/AdvancesExpensesScreen.kt`, `ui/screens/StaffPortalScreens.kt` | Built. Phone: pass (Z-LEDGER, 130 %) |
| Payroll staff card at 130 % | The staff code and the payable days are on two lines. Each line can use 2 lines. "25.5 payable days" shows in full at 130 %. | `ui/screens/PayrollScreen.kt` | Built. Phone: pass (Z-PAYCARD) |
| Calendar spoken text | In the all-staff view, the screen reader gives each status that the dots show, with its count. Example: "2 December 2026, 2 present, 1 absent". Zero counts are left out. The counts use plurals. The new function `calendarDayStatusCounts` uses the same status rules as the dots. The one-staff view does not change. | `ui/components/DateTimePickers.kt`, `res/values/strings_components.xml` (6 plurals), new test `CalendarDayStatusCountsTest.kt` (3 tests) | Built. Test: pass. Phone: pass (Z-CAL, screen content check, no TalkBack) |
| GSTIN label | No code change. The tester added a test GSTIN. The payslip PDF header has "GSTIN: 27ABCDE1234F1Z5". The tester then removed the test GSTIN from the emulator data. | — | Phone: pass (Z-GSTIN). Evidence: None (text check only; the PDF header shows a test address) |

No testTag changed. No Firestore field or stored value changed. The theme is not changed. No camera or location code is changed. The owner, manager and staff home screens pass at 130 % (Z-SMOKE).

Check for this round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 116 tests in 22 classes, 0 failures, 0 errors, 0 skipped. This build includes all source edits, and the APK for the phone check was built after them.

## Clear fields round

This round fixes two items from "Still open now": a cleared company field that was not saved, and the two minus styles. The review fix is included. Evidence: `evidence/K-*.png`. There is no PDF screenshot and no screenshot of the Edit company form, because the form shows the test phone number.

| Finding | Change | Files | Status |
|---|---|---|---|
| Clear a company field (older than #15) | The new helper `orDelete()` gives the trimmed value, or `FieldValue.delete()` for a blank value. `Company.toUpdateMap` uses it for the address, the WhatsApp business number and the GSTIN. `Employee.toUpdateMap` uses it for the branch, WhatsApp number, department, designation, leaving date, salary start date, bank account, IFSC and UPI ID, because these had the same defect. `ownerEmail` and `staffUid` keep the old rule, because the user does not edit them. Each caller uses `update()`, not `set()`. | `data/model/SalarySaathiModels.kt`, new test `CompanyUpdateMapTest.kt` (4 tests) | Built. Test: pass. Phone: pass for the company GSTIN (C-CLEAR, 100 % and 130 %, REST read of the emulator document). Staff fields: not checked on a phone |
| Minus signs | `signedInr` shows the minus sign U+2212 ("−₹1,000") for a negative amount, and also when a caller gives "-" as the sign. Zero still shows "₹0". The payroll card parts use `signedInr`: "Deductions −₹1,000". `payroll_part_reimbursements`, `payroll_part_deductions` and `payroll_part_correction` now take one value. | `ui/components/FinanceWidgets.kt`, `ui/screens/PayrollScreen.kt`, `ui/screens/EmployeeLedgerScreen.kt`, `res/values/strings_payroll.xml`, new test `SignedInrTest.kt` (3 tests) | Built. Test: pass. Phone: pass (C-MINUS, 100 % and 130 %) |
| Minus signs (breakdown text, review fix) | `readableExplanation` changes "-₹" to "−₹" after the zero rule, so the breakdown under the card uses the same sign as the card. The stored text does not change. | `domain/PayrollEngine.kt`, test `PayrollEngineTest.readableExplanation_zeroAmountsHaveNoSign` (expects "Deductions −₹0.50") | Built. Test: pass. Phone: pass (C-MINUS, "Advance recovery (up to ₹3,000 due): −₹1,000") |

Stored data: the clear-fields fix changes what Firestore keeps after an edit. Before, a cleared optional field kept its old value. Now the update removes the field. No field name or type changes, and a filled value is stored as before, trimmed. The critic of the previous run classed this as a stored-value change. The maintainer must accept it for this PR (see "Still open now").

No testTag changed. The theme is not changed. No camera or location code is changed. The owner, manager and staff home screens pass at 130 % (C-SMOKE).

Check for this round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 123 tests in 24 classes, 0 failures, 0 errors, 0 skipped. The APK for the phone check was built after the source edits.

## Cosmetic round

This round fixes the two cosmetic items that the phone check of the clear fields round found. Evidence: `evidence/Q-*.png`. There is no PDF screenshot. The Q-SMOKE screenshots do not show the company header row.

| Finding | Change | Files | Status |
|---|---|---|---|
| Payroll summary sign | The summary at the top of Payroll uses `signedInr`, the same as the staff cards. Reimbursements shows "+₹X". Advance recovery and Other deductions show "−₹X". A zero amount shows "₹0" with no sign. Gross and Net pay are totals, so they have no sign. The labels and the sums do not change. Example: Gross ₹36,225.71, Advance recovery −₹1,000, Correction +₹500, Net pay ₹35,725.71. | `ui/screens/PayrollScreen.kt` | Built. Phone: pass (Q-SUMMARY, 100 % and 130 %) |
| Ledger line wrap | In the ledger Salary line, each label stays on the same line as its amount. The strings use a non-breaking space (U+00A0) inside each part, and a word joiner (U+2060) between "−" and "₹". The line can break only before a "•". No key changed. | `res/values/strings_finance.xml` | Built. Phone: pass (Q-LEDGER, 100 % and 130 %) |

No testTag changed. No Firestore field or stored value changed. The theme is not changed. No camera or location code is changed. The owner, manager and staff home screens pass at 130 % (Q-SMOKE).

Check for this round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 123 tests in 24 classes, 0 failures, 0 errors, 0 skipped. This round adds no test. The APK for the phone check was built after the source edits.

## Closing round

This round fixes the findings F5 to F8 of the final critic, and records two text edits that the lead made after the cosmetic round (critic F2, Z-D4). This round is the first build and test of the two lead edits. There is no screenshot for this round.

| Finding | Change | Files | Status |
|---|---|---|---|
| Z-D4 (lead edit) | The ledger header rate reads "EMP-002 • ₹15,000 a month" or "₹650 a day", not "/month" or "/day". Before, the line broke after the "/" at 130 %. No key changed. | `res/values/strings_finance.xml` (`finance_ledger_code_daily_wage`, `finance_ledger_code_monthly_salary`) | Built. Phone: not run (X-WORDS) |
| F-WHATSAPP-MINUS (lead edit) | The WhatsApp payslip line "Deductions and advance cuts" uses the minus sign U+2212, not a hyphen. No key changed. | `res/values/strings_messages.xml` (`messages_whatsapp_deductions`) | Built. Phone: not run (WhatsApp shows real chats) |
| F5 | User text does not say "Disbursed" or "Disbursements". The advance history label is "Advance paid". The date line is "Paid out {date} • {amount}". The empty ledger text is "Advances paid and payroll recoveries will show up here." The activity log for an owner advance says "Paid ₹X advance to {name} (recovery starts {month})", with a readable month, not a raw key such as "2027-01". The keys, the enum names and the action code `DISBURSE_ADVANCE` are not changed. | `res/values/strings_common.xml`, `res/values/strings_finance.xml`, `res/values/strings_settings-sheets.xml`, `data/model/SalarySaathiModels.kt`, `data/repository/SalarySaathiRepository.kt` | Built. Phone: not run (X-WORDS) |
| F6 | Four font texts are string resources in the new file `strings_fonts.xml`: the unsupported file error, the load error, the open error and the default name "Custom font" (was "Custom Font"). The text does not say "Android". | `data/preferences/UserAppearancePreferences.kt`, new `res/values/strings_fonts.xml` (4 strings) | Built. Phone: not run (X-FONT) |
| F7 | The new-record fallbacks are "Team member" (was "Team Member") and "Salary advance paid" (was "Salary advance disbursed"). "Head office", "Owner bulk entry", "Manual advance repayment" and "Manual adjustment" stay in the code. They are saved data, and they are already in sentence case and plain words. | `data/repository/SalarySaathiRepository.kt` | Built |
| F8 | No change to the text. The empty-field error already shows "₹18,000" or "₹650" through `formatInr`. The "must be a valid number" error keeps the raw digits "18000" on purpose, because the user types digits only. A one-line code comment gives this reason. | `domain/FormValidators.kt` | Built. Phone: not run (X-HINT) |
| Sign break | `signedInr` puts a word joiner (U+2060) after the sign. A line cannot break between "+" or "−" and "₹". Zero still shows "₹0". | `ui/components/FinanceWidgets.kt`, `SignedInrTest.kt` (expects the joiner) | Built. Test: pass. Phone: not run (X-SIGN) |

Only new records and new log entries get the new fallback text and the new activity-log text. Old entries keep their stored text. No Firestore field name or type changed. The default name "Custom font" is saved on the phone only (not in Firestore), and only for a new import with a blank file name. No testTag changed. The theme is not changed. No camera or location code is changed.

UI text files now: 13 `strings_*.xml` files, plus `strings.xml`. The new file is `strings_fonts.xml` (4 strings).

Check for this round: `testDebugUnitTest` and `assembleDebug`. BUILD SUCCESSFUL. 123 tests in 24 classes, 0 failures, 0 errors, 0 skipped. The first build failed on a type mismatch in the activity-log text. The fix uses a null-safe call, and the second build passed. This build includes the two lead edits and all source edits of this round.

Phone check for this round: not run. The test phone stayed locked for 35 minutes and then disconnected. The checks X-WORDS, X-SIGN, X-FONT, X-HINT and X-SMOKE must run on the next phone check. The APK was built after all source edits, so no rebuild is necessary before that check.

## Deferred to the next PR

The tester moved all camera and location work to the next PR. This PR does not change that code. That code keeps its text in Kotlin, not in strings.xml. These items are not failures of this PR.

- **N6 (P0 for staff).** The selfie and the bill photo are lost when the camera stays open for more than 5 s. The root cause is in `SalarySaathiViewModel.kt`: `workspaceState` uses `stateIn` with `SharingStarted.WhileSubscribed(5000L)` and `onStart { emit(UiState.Loading) }`. When the app comes back from the camera, the flow emits Loading, and `SalarySaathiApp.kt` rebuilds the UI tree. The camera result, the typed note and the open Claim expense sheet are lost. A fix is proposed: do not emit Loading when a Success value exists, or do not stop sharing after 5 s. Also, a second photo taken while the first one processes is not processed.
- **Bill photo flow.** "Snap bill" in the Claim expense sheet and "Take bill photo" in Finance depend on the N6 fix.
- **C4, B11, C6, C11.** These phone checks need a check-in, and a check-in needs location. Location services stay off on the test phone. The C4 "Received by server" line stays as a literal in `StaffPortalScreens.kt`. The C6 owner-only pending note moved to a plural resource in the leftover text round. Its logic did not change.
- **Camera and location text.** These literals stay in the code: `StaffPortalScreens.kt` (5: "Open settings", "Or pick photo from gallery", "Snap bill", the "Why we ask" text, the C4 check-in time note), `AdvancesExpensesScreen.kt` (1: "Take bill photo"), `AttendanceScreen.kt` (1: the B11 check-in review line) and `EmployeeLedgerScreen.kt` (1: the selfie removed line).
- **Camera permission.** Before the next phone check, the tester must revoke the camera permission by hand in the phone settings. `pm revoke` is blocked on the test phone.

## Still open now

Each item was checked in the code after the leftover text round. The polish round fixed the range review words, the tour text, the short forms in the resource files, "Extra large", "Ph:", the plan line "&", "Staff paid", the "Approve all" button and the manager Claim expense intro. The leftover text round fixed the plan prices ("/mo") and the enum labels on screens.

- **Phone check of the polish round: done.** Phone checks A and B and the recheck ran these checks on the Samsung SM-M307F ([Phase 8](phase-8-proof-of-completion.md), section 10.2). V-BAR, TH-SHEET, TH-SCREENS and TH-CONTRAST pass. TH-SWITCH and the V-T1 owner and manager walks failed, and the phone fix round fixed them. The recheck passed for each fix.
- **Text in the theme enum.** The screen now uses resources (close-out round). The old text in `UserAppearancePreferences.kt` ("System Auto", "Soft ledger paper & terracotta" and others) is not used on screen. The enum entries are not changed in this PR (tester decision).
- **Fixed in the final round:** C-VALID, the payslip PDF business type, dates, status and sum, the Add staff discard and config change, and the adjust preview. The phone check passed for each.
- **Fixed in phone defect round 2:** the staff card at 130 %, the calendar tone, the money format, the PDF overtime line, the offline error words, the "₹18000" example and the "Monthly salary" chip. The phone check passed for each.
- **Fixed in the last minor round:** the "Extra large" chip, the sign-in note, the calendar off-day mark, the all-staff legend counts, the lower-case spoken text, the "Staff details" PDF heading and the "+₹0" PDF sign. The phone check passed for each. The evidence item "remove the address from the evidence" is done.
- **Fixed in the zero sign round:** the "+₹0" and "-₹0" signs on the payroll cards, the breakdown text, the ledger and finance, the payroll card subtitle at 130 %, and the calendar spoken text for mixed days. The "GSTIN:" label passed on the phone. The phone check passed for each.
- **Calendar, minor.** A day with off staff and other staff is one text line taller since the review fix. This was not checked on a phone at 130 %. The holiday tone was not checked on a phone. The spoken text was checked in the screen content, not with TalkBack.
- **Fixed in the clear fields round:** a cleared company field is now removed from Firestore, the minus sign is U+2212 on the payroll card, the breakdown text and the ledger, and `signedInr` has a unit test (`SignedInrTest`). The phone check passed for each.
- **Stored-value decision for the clear-fields fix.** The fix writes `FieldValue.delete()` for a cleared optional company or staff field. The rule for this PR says "no Firestore field or stored-value change". The maintainer must accept this change, or revert it and keep the defect for a later issue. The staff fields were not checked on a phone, and the Firestore rules were checked with the company update only. An old app version that saves offline can still keep the old value.
- **Same defect in attendance, minor.** `AttendanceRecord.toUpdateMap` drops a blank value too. A cleared note or rejection reason keeps its old value. This round did not change it.
- **Hyphen in `formatInr`, minor.** `formatInr` still shows "-₹500" for a negative value (`FormatInrTest`). The screens checked in C-MINUS call `signedInr`, so they show "−". A screen that calls `formatInr` on a negative amount still shows a hyphen. The payslip PDF was not checked for this.
- **Fixed in the cosmetic round:** the Payroll summary now uses the same signs as the staff cards, and each ledger label stays with its amount. The phone check passed for each.
- **Fixed in the closing round, phone check not run:** the sign break in `signedInr` (word joiner after the sign), the per-month rate wrap in the ledger header ("a month", Z-D4), the hyphen in the WhatsApp deductions line, the word "Disbursed", the four font texts and the "Team member" and "Salary advance paid" fallbacks. The checks X-WORDS, X-SIGN, X-FONT, X-HINT and X-SMOKE must run on the next phone check.
- **Font size error, minor.** `UserAppearancePreferences.kt` still has one English literal: the error for a font file over 5 MB. The closing round moved the other four font texts only.
- **Filter chips at 130 % (note, not a defect).** At 360 dp, the last chip in some rows that scroll sideways is cut at the right edge: the ledger "Expenses" chip, and the Finance "Active" and "Approved" chips. The rows scroll, so this is by design.
- **Test data project.** The tester put the real Firebase config in the local `app/google-services.json`. This is the tester's own change and is not part of the PR. The emulator test data is seeded under the project id of that file.
- **Text still in code.** The operation labels passed to `AppErrorHandler.handle(...)` (for example "register company") are English text in the ViewModel and in some screens. The enum labels in messages use the model `label`. The audit log text in `SalarySaathiRepository.kt` still says "OT". The saved fallback labels in `SalarySaathiRepository.kt` ("Team member", "Head office", "Owner bulk entry", "Salary advance paid", "Manual advance repayment", "Manual adjustment") stay in the code, because they are saved data. The pay examples "650" and "18000" in `FormValidators.kt` stay in the code (see the closing round, F8). The text helpers use the application `Context` without a constructor change (ViewModel) or through reflection (`AppStrings`). A message type with a resource id is the clean follow-up.
- **"&" in other text.** Only `home_auth_attendance_body` ("selfie &amp; GPS") is left. It is camera and location text (see "Deferred to the next PR").
- **Reports totals.** On the Reports card, Total earned and Net pay add up all payroll records for the month, paid or not. Only "Staff paid" counts paid records.
- **Old stored text.** Payroll records saved before the new engine keep the old breakdown text ("1.0 payable days", "1P, 0HD", "Gross Earnings", "Net Payable") until someone recalculates them. The manager Approvals > Salary cards for older drafts show this text.
- **Not testable in this rig.** The unlinked-profile state (the app flow cannot reach it), the notification question (the permission is already given and cannot be revoked), and the offline banner (the phone network stays on).
