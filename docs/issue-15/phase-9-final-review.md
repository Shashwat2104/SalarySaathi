# Issue #15 — Phase 9: final review

This document is an independent review of the change for issue #15. The reviewer did not write the code or the earlier phase documents. The reviewer did not change code, did not run Gradle, did not use a phone, and did not run a git command that changes state.

Snapshot: the working tree on 15 Dec 2026, from 00:17 to 00:22 IST. Branch `ux/issue-15-product-transformation`, compared with `HEAD` (`6b4883e`). This document replaces the Phase 9 review of 14 Dec, 22:45 IST. A second reviewer updated it at 00:33 IST for the leftover text round (section 1.2) and for the local-only folders (section 3.8). A third reviewer updated it on 15 Dec 2026 after 02:00 IST for the Samsung phone checks, the fix round and the phone recheck (section 1.3). A fourth reviewer updated it on 15 Dec 2026 at about 02:32 IST for the close-out round and phone check C (section 1.4). A fifth reviewer updated it on 15 Dec 2026 at about 06:42 IST for the final fix round, the last text round and phone check G (section 1.5). A sixth reviewer updated it on 15 Dec 2026 at about 07:15 IST for the phone defect round 2 and phone check H (section 1.6). A seventh reviewer updated it on 15 Dec 2026 at about 08:20 IST for the last minor round and phone check M (section 1.7). An eighth reviewer updated it on 15 Dec 2026 at about 09:05 IST for the zero-sign round and phone check Z (section 1.8). A ninth reviewer updated it on 15 Dec 2026 at about 09:50 IST for the clear-fields and minus-sign round and phone check K (section 1.9). A tenth reviewer updated it on 15 Dec 2026 at about 10:10 IST for the sign and line-break round and phone check Q (section 1.10). Where an older row conflicts with a later section, the later section is correct. Section 1.10 is correct over sections 1.3 to 1.9. An eleventh reviewer updated it on 15 Dec 2026 at about 12:35 IST for the closing round, phone check X and the commits (section 1.11). Section 1.11 is correct over sections 1.3 to 1.10. The current verdict is in section 7.1.

## 1. Sources and method

| Source | How it was read |
|---|---|
| Issue text | `gh issue view 15 -R govind-tiwari/SalarySaathi` and `--comments` (read-only). The issue has 1 comment: the request to work on it. There is no comment about D1, about Hindi, or about the camera and location deferral. |
| Phase documents | `docs/issue-15/phase-1-baseline.md` to `phase-8-proof-of-completion.md`. Phases 6, 7 and 8 were updated for the polish round and the Field Ink theme. |
| Code change | `git status`, `git diff --stat HEAD`, `git diff HEAD` (read-only), `grep` on the working tree, the 9 `res/values/strings_*.xml` files and the theme files (`Theme.kt`, `AppNightMode.kt`, `UserAppearancePreferences.kt`, `res/values*/themes.xml`, `colors.xml`). |
| Test results | `app/build/test-results/testDebugUnitTest/*.xml`: 19 files, written at 00:20:47 IST. After the fix round: 20 files (`PayrollEngineTest` result written at 01:28:41). |
| Build logs | Session scratchpad: `polish-fix.log` (23:51), `leftovers-integrate.log` (00:04), `leftovers-fix.log` (00:20), `phone-fix.log` (fix round; last line `BUILD SUCCESSFUL in 5m 40s`). |
| Build output | `app/build/outputs/apk/debug/app-debug.apk`, written at 00:19:03 IST. After the fix round: written at 01:26:03 IST. No file in `app/src` is newer (verified with `find -newer`). |
| Phone results | Phase 7, sections 3.8 to 3.11 and 5.4; Phase 8, sections 10.1 and 10.2; the reports of phone check A, phone check B and the phone recheck (section 1.3). |
| Evidence | `docs/issue-15/evidence/`: 202 PNG files at 00:22; 204 at 00:35 (claim #36); 240 after the recheck; 260 after phone check C, with 20 `C-*.png` files (verified with `ls`). |
| Close-out round | The reports of the 7 code tasks, the review findings, the fix report, the phone check C report and the doc reports. `closeout-fix.log` in the session scratchpad. Checked on disk at 02:32 IST (section 1.4). |
| Final round, last text round, phone check G | The reports of the final fix round, the 4 last-round text tasks, the review findings, the fix report (`last-round-fix.log` in the session scratchpad), the seed report and the phone check G report. Checked on disk at 06:42 IST (section 1.5). |
| Phone defect round 2, phone check H | The reports of the 5 code tasks (staff card, calendar tone, money decimals, PDF overtime, plain text), the 11 confirmed review findings, the fix report (`defects2-fix.log` in the session scratchpad), the phone check H report and the doc reports for Phases 6, 7 and 8. Checked on disk at 07:13 IST (section 1.6). The reviewer opened `H-PDF.png` and `H-STAFFCARD.png`. |
| Last minor round, phone check M | The reports of the 5 code tasks (text size chip, calendar, PDF branding, last literals, `formatInr`), 1 confirmed review finding (cal-offmark-overflow), the fix report (`minor-fix.log` in the session scratchpad), the phone check M report and the doc reports for Phases 6, 7 and 8. Checked on disk at about 08:16 IST (section 1.7). The reviewer opened 6 older evidence files (section 1.7). |
| Zero-sign round, phone check Z | The reports of the 3 code tasks (payroll card, ledger zero sign, calendar spoken counts), 1 confirmed review finding (explanation-zero-sign), the fix report (`zero-fix.log` in the session scratchpad), the phone check Z report and the doc reports for Phases 6, 7 and 8. Checked on disk at about 09:00 IST (section 1.8). The reviewer opened 3 of the 11 `Z-*.png` files. `gh issue view 15` (read-only) ran at about 09:02 IST. |
| Clear-fields and minus-sign round, phone check K | The reports of the 2 code tasks (clear-fields, minus-sign), 1 confirmed review finding (minus-explanation-hyphen), the test and fix report, the phone check K report and the doc reports for Phases 6, 7 and 8. Checked on disk at about 09:43 IST (section 1.9). The reviewer opened 4 of the 7 `K-*.png` files. `gh issue view 15` (read-only) ran at about 09:44 IST. |
| Sign and line-break round, phone check Q | The reports of the 2 code tasks (summary-sign, keep-together), the test report (`cosmetic-integrate.log` in the session scratchpad), the phone check Q report, the doc reports for Phases 6, 7 and 8, and the 6 findings of the last critic pass of the previous run. Checked on disk at about 10:08 IST (section 1.10). The reviewer opened all 7 `Q-*.png` files. `gh issue view 15` (read-only) ran at about 10:08 IST. |
| Closing round, phone check X, commits | The reports of the 3 code tasks, 1 confirmed review finding (R1, reported twice), the test report (`closing-fix.log` in the session scratchpad), the phone check X report, the doc reports for Phases 6, 7 and 8, and the 8 findings (F1 to F8) of the last critic pass of the previous run. Checked on disk and in `git` (read-only) from 12:24 to 12:35 IST (section 1.11). The reviewer ran a text recognition tool on all 320 PNG files and opened 6 of them. `gh issue view 15` and `gh pr list` (read-only) ran at about 12:27 IST. |

Labels:

- **Verified:** the reviewer saw it in the code, in a result file, in a log, in `git` output or in the evidence folder.
- **Guess:** a likely cause or effect that nobody has proved.
- **Not checked:** the reviewer did not look at it.

### 1.1 Important facts at the time of this review

1. **The test phone changed.** The tester cannot connect the Oppo CPH2625 now. The tester uses a Samsung SM-M307F (serial RZ8N31W4F1R). All phone results of rounds 1 to 4 are from the Oppo phone. Nobody repeated them on the Samsung phone. On the Samsung phone, only the first-time setup (SETUP) ran. Its Android version, screen size in dp and density are not recorded.
2. **The polish round and the Field Ink theme had no phone result at 00:33.** The phone check stopped after SETUP, because the phone locked and then a person, not the check, opened Samsung Settings. **Update (after 02:00):** phone checks A and B and a phone recheck then ran on the Samsung phone. V-BAR, V-T1, TH-SHEET, TH-SCREENS, TH-SWITCH and TH-CONTRAST now have results (section 1.3). TH-130 is still "Not run" as a separate check.
3. **Another workflow edited the code after the polish round** (verified on disk). It added `ui/components/EnumLabels.kt` and 51 `common_enum_*` entries. It changed the plan prices to "₹0 a month", "₹199 a month" and "₹499 a month". `SalarySaathiViewModel.kt` changed again at 00:16:34.
4. **A Gradle build of that workflow ran during this review** (started at 00:16:44). During the run, the test result folder held only 1 partial file. The run ended with `BUILD SUCCESSFUL in 4m 4s` (`leftovers-fix.log`). After the run, the 19 result files give 96 tests, 0 failures, 0 errors, 0 skipped (verified). The APK of 00:19:03 matched the sources at that time. The Samsung phone had the APK of 23:44 at 00:33. **Update:** phone check A installed the APK of 00:19:03. The fix round then changed the code and built the APK of 01:26:03. The recheck report says `adb install -r` gave "Success", but it does not record the APK time. **Guess:** the recheck used the APK of 01:26:03, because the fixed text shows in its screenshots.

### 1.2 Leftover text round (after the polish round)

The edits of item 3 above are the "leftover text round". This table shows what it changed. Each code row was checked on disk at 00:33 IST.

| Area | Change | Status |
|---|---|---|
| Enum labels (N33, N35) | New `ui/components/EnumLabels.kt` with `displayLabel()`; 51 `common_enum_*` entries; "Food and tea", "Tools and hardware" | **Verified** in code. `StaffPortalScreens.kt:159, 163` also use `displayLabel()`. |
| Staff text | "Not paid", 5 expense stage labels and the plural `staff_owner_only_pending` moved to `strings_staff.xml` | **Verified** in code |
| Ledger and finance text | Overtime pill, payment method labels, expense settlement lines moved to `strings_finance.xml` | Reported by the code agent. Not checked line by line. |
| Plan prices (N34) | "₹0 a month", "₹199 a month", "₹499 a month" (`SalarySaathiModels.kt:21-23`) | **Verified** |
| ViewModel messages | Raw codes, Title Case words and wrong plurals were fixed in English. The text stays in Kotlin, not in resources (about 50 messages). | Reported by the fix agent. Not checked line by line. |
| N31, N37 | Already fixed in the polish round. No new edit. | Reported by the code agent |
| Hygiene | `.gitignore:27-28` adds `hs_err_pid*.log` and `replay_pid*.log`. Crash logs and `page.html` are deleted. | **Verified** |
| Evidence | 6 PNGs deleted (5 for privacy, 1 temporary copy) | Reported by the lead. The deleted files are not named here. |

Results of the round:

- **Tests (verified):** 19 result files, 96 tests, 0 failures, 0 errors, 0 skipped. `testDebugUnitTest` and `assembleDebug` passed (`leftovers-fix.log`, BUILD SUCCESSFUL in 4 m 4 s).
- **APK (verified):** `app-debug.apk` of 00:19. At 00:33, no file in `app/src` was newer (`find -newer`).
- **Phone (at 00:33): not run.** No phone check covered this round. The polish round phone check also stopped after SETUP (item 2).
- **Phone (update):** phone check B covered this round. L-MONEY Pass ("₹199 a month", no "/mo"). L-ENUM Pass (sentence case status labels for owner and staff). V-T1-STAFF Pass ("Not paid", "Not final", "Pending owner"). L-LEDGER Not run: the test data has no paid record and no overtime, so the payment method labels and the overtime pill were not seen.

### 1.3 Samsung phone checks, fix round and recheck (after the leftover text round)

Source: the reports of phone check A, phone check B, the fix round and the phone recheck. The reviewer did not use the phone. The reviewer verified the test totals, the APK time, the build log end and the evidence file names on disk. The phone results below are as the reports give them.

Phone: Samsung SM-M307F (RZ8N31W4F1R). Recorded: font_scale 1.1, density override 450 (physical 420), phone night mode on. Check B and the recheck used density 480 for a 360 dp width. The Android version is not recorded. Each report says the settings were restored at the end, night mode was not changed, the owner stayed on Field Ink, and the camera and location were not used.

**Phone check A (Field Ink theme, APK of 00:19:03):**

| Check | Result | Facts |
|---|---|---|
| TH-DEFAULT | Pass | Field Ink is Selected. The phone is dark, but the app is light (background #F4F5F7). The choice stays after force-stop and restart. |
| TH-SHEET | Pass | Dark status bar icons on the light Appearance sheet: ratio 8.59. On Home: 8.24. |
| TH-SCREENS | Pass | Home, Staff, Attendance, Payroll and Add staff are light, with dark bar icons. Payroll and Add staff have screenshots only in the scratchpad, not in `evidence/`. |
| TH-SWITCH | **Fail** | In the open Appearance sheet, the bar icons did not change on a light/dark theme change. Field Ink to Midnight Graphite: ratio 1.14. Dark to Field Ink: ratio 1.00. Correct after the sheet closes or opens again. |
| TH-CONTRAST | Pass | Pixel method (darkest and lightest pixel in each text box). Lowest ratio 9.28. All pairs are 4.5:1 or more. |

**Phone check B (130 % text, bar label, leftover text):**

| Check | Result | Facts |
|---|---|---|
| V-BAR | Pass | "Attendance" in full at font scale 1.0 and 1.3 (`V-final-bar-1.0.png`, `V-final-bar-1.3.png`). |
| V-T1-OWNER | **Fail** | "Save 7 entries" broke inside the word; date fields cut to "15 Dec 20"; "Not set up" twice on Plan and billing; Payroll title touches the pill. Other owner screens and the 3 tour steps read correctly. |
| V-T1-MANAGER | **Fail** | Manager claim intro did not say that manager review comes first. An old December draft showed raw text ("26.0", "Gross Earnings", "Net Payable"). |
| V-T1-STAFF, L-MONEY, L-ENUM, L-REPORTS | Pass | L-REPORTS also found that the summary did not add up (no correction row) and "EPF enabled: Disabled". |
| L-LEDGER | Not run | No data. It found that the ledger line left out the +₹500 correction. |

**Fix round (verified on disk):** 9 changes for the 11 defects (A-D1, A-D2, B-D1 to B-D9) and 3 new `PayrollEngineTest` cases. The 20 result files sum to 103 tests, 0 failures, 0 errors, 0 skipped. `phone-fix.log` ends with `BUILD SUCCESSFUL in 5m 40s`. The A-D1 fix is a `SideEffect` in `AppearanceSettingsSheet.kt` that sets the dialog window bar icons. `Theme.kt` is not changed. `PayrollEngine.claimCount` (line 468) and `readableExplanation` (line 475) exist. Instrumented tests did not run.

**Phone recheck:** every fix passed on the phone.

| Defect | Recheck facts |
|---|---|
| A-D1 sheet bar icons | Theme change with the sheet open: Field Ink 10.12, Midnight 15.29 (was 1.14), back to Field Ink 10.12, System Auto (dark) 15.29, System Auto to Field Ink 10.12 (was 1.00). |
| A-D2 Draft pill | Amber on Home and Payroll, ratio 10.24. |
| B-D1 Save button | At 1.3 and 360 dp, "Save 7 entries" is on its own row, on one line. |
| B-D2 date fields | Full width in Add staff; the value wraps to 2 lines in the half-width fields and is not cut. |
| B-D3 review order | The manager intro and tour step 2 give the correct order. |
| B-D4, B-D5 sums | Ledger and summary now show "Correction +₹500" and add up. "EPF enabled: No". The "Other cuts" line and row were not seen (value 0). |
| B-D6 old text | The old December draft reads in plain words on owner Payroll and manager Approvals. The slip sheet and the PDF were not opened. |
| B-D7 "1 claim" | Code and unit test only. No data has exactly 1 claim. |
| B-D8, B-D9 | "Not set up" shows once. A gap shows between "Payroll" and the pill. |

New finding of the recheck, **open, minor:** N43 (Phase 7) / R-N1 (Phase 8). Manager > Approvals > Salary card at 1.3, 360 dp: the subtitle "November 2026 • 26 payable days" touches the amount "₹15,000" (both bounds at x=743). No fix.

### 1.4 Close-out round and phone check C (after the recheck)

Source: the reports of 7 code tasks, 4 confirmed review findings, the fix report, the phone check C report and the doc reports for Phases 6, 7 and 8. The reviewer did not use the phone and did not run Gradle. The reviewer checked the items below on disk at 02:32 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Code changes: agent report against disk**

| Task | Agent report | Checked on disk |
|---|---|---|
| N41 expense card | Status pill on its own row. Reject and Approve on a right-aligned row below it. Approve opens `ConfirmActionDialog`. | **Verified.** `AdvancesExpensesScreen.kt:766-797` (pill, then the button row with `testTag` `reject_expense_button` and `approve_expense_button`, both `heightIn(min = 48.dp)`). `showApproveConfirm` at line 725; the dialog at line 809. |
| N41 review fix | A deduction expense shows its own message. | **Verified.** Line 813 uses `finance_approve_deduction_message` when `expense.isDeduction` is true. `strings_finance.xml:138-140`: "Approve this expense?", "This approves %1$s for %2$s.", "This takes %1$s from the salary of %2$s." |
| B6 Adjust preview | New `domain/AdjustmentPreview.kt` (`parse`, `preview`). "New net pay" line, error above the limit, Save disabled. | **Verified.** `PayrollScreen.kt:1024-1029` (parse and preview), 1072-1075 (`isError`, helper text), 1136-1138 (`adjust_new_net_pay`), 1147 and 1156 (Save blocked). `preview()` calls `PayrollEngine.recalculateWithAdjustments`, the same function as the save. **Note:** `AdjustmentPreview.kt` changed again at 02:28:42, after the last build (see "Changed after the last build" below). |
| ViewModel text | 64 keys in the new `strings_messages.xml`. Text read through `FirebaseApp.getInstance().applicationContext`. | **Verified** in part: the helpers are at `SalarySaathiViewModel.kt:88` and `:91`. The review fix "paid by UPI, bank or cash" is at `strings_messages.xml:21`. The reviewer did not check the 61 call sites one by one. |
| Validator and error text | New `strings_validation.xml`. Text read through `ActivityThread.currentApplication()` by reflection. | **Verified** in part: `FormValidators.kt:14-17`, with a `shortcut:` comment. The review fix titles are at `strings_validation.xml:110` ("Check the values you entered") and `:121` ("Sign in again"). |
| PDF text | New `strings_payslip.xml`; `PayslipPdfGenerator.kt` reads it. | Reported by the agent. The reviewer did not read the PDF code. Phone check C opened the PDF (C-PDF). |
| Theme and font labels | 4 `@Composable` functions in `EnumLabels.kt`; the enum entries are not changed. | Reported by the agent. Phone check C saw the new names (C-THEMES). The reviewer did not read the code. |
| Jargon text | "OT", "Adv" and "&" removed from `strings_people.xml` and `strings_home.xml`; `splash_tagline` removed. | **Verified.** `grep` finds no "OT" word in `strings_people.xml`. The only `&amp;` left in `res/values` is `strings_home.xml:236` ("selfie &amp; GPS"), which is deferred. `splash_tagline` is not in `strings.xml`. The review fix "2 hours overtime" (plural) was reported by the fix agent and not checked line by line. |

**Tests and build (verified):** 20 result files in `app/build/test-results/testDebugUnitTest`, written at 01:28. They sum to 103 tests, 0 failures, 0 errors, 0 skipped. `AdjustmentPreviewTest` is one of them. `closeout-fix.log` (01:28) ends with `BUILD SUCCESSFUL in 4m 54s`. The APK is from 01:26. **Note:** the fix round of section 1.3 quotes the same 103 tests and the same APK time. No newer result file exists. So the 01:26 build and the 01:28 test run are the last build and test run for both rounds.

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,421 lines added and 2,537 removed. `git status --porcelain` lists 73 entries. These numbers are larger than the numbers in Phase 8 (4,377 and 2,510), because edits continued after Phase 8 was written.

**Changed after the last build (verified):** `find -newer app-debug.apk` lists 9 files. No build, test run or phone check covers them.

| File | Time (IST) |
|---|---|
| `ui/screens/StaffPortalScreens.kt` | 02:06:59 |
| `domain/AdjustmentPreview.kt` | 02:28:42 |
| `test/.../AdjustmentPreviewTest.kt` | 02:28:57 |
| `res/values/strings_validation.xml` | 02:29:44 |
| `domain/FormValidators.kt` | 02:29:55 |
| `test/.../EnhancementSuiteTest.kt` | 02:30:10 |
| `ui/screens/EmployeesScreen.kt` | 02:30:49 |
| `test/.../EmployeeFormDiscardTest.kt` (new) | 02:31:30 |
| `res/values/strings_payslip.xml` | 02:31:45 |

Facts about these edits: `FormValidators.kt:504` now uses `R.string.people_ot_rate_label` ("Overtime rate (₹ per hour)") for the overtime rate error. This matches the field label, which was the C-VALID fail. The `validation_label_overtime_rate` key is no longer in `strings_validation.xml`. `AdjustmentPreview.kt` now shows the typed recovery in the net pay when it is above the limit (C-D6). **Guess:** these edits come from another workflow that fixes the phone check C defects (C-VALID, C-D5 discard prompt, C-D6, and PDF text), and `StaffPortalScreens.kt` may be a fix for N43 / R-N1. The reviewer did not see a report for them.

**Phone check C (Samsung SM-M307F, APK of 01:26):** results as the report gives them. The 20 `C-*.png` files exist (verified with `ls`). The report says the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, and the owner stayed on Field Ink.

| Check | Result | Facts |
|---|---|---|
| C-N41 | Pass | Pill on its own row at 1.0 and 1.3. Reject and Approve each on one line. The confirm dialog says "This approves ₹80 for Chotu Lal." Cancel kept the claim pending. The deduction message was not seen on the phone (the test claim is a reimbursement). |
| C-B6 | Pass | "New net pay" changes while the user types. Recovery above the limit makes the field red, shows "You can recover up to ₹0" and disables Apply. Only a limit of ₹0 was tested (no open advance). |
| C-MSG | Pass | One ViewModel message and one validator message read in plain English. |
| C-VALID | **Fail** | The overtime rate error said "Overtime pay per hour", but the label says "Overtime rate (₹ per hour)". A code edit exists now (see above). It is not built and not rechecked. |
| C-THEMES | Pass | All theme and font names in sentence case, no "&", at 1.0 and 1.3. |
| C-JARGON | Pass | No "OT", "Adv" or "&" on the staff list, details and Add staff. The overtime row button and the "Advance ₹X" row text were not on screen (no data). |
| C-PDF | Pass | All labels read from resources. Defects found: stored business type "Construction & Contracting", ISO dates, the "How this was calculated" lines leave out the correction, and "Pending" in the PDF against "Draft" in the app. |

Other defects found by check C: Add staff closes with typed data and gives no discard prompt; a font scale change while the sheet is open closes it and loses the data (C-D5). Test data added: one pending ₹80 claim for Chotu Lal.

### 1.5 Final fix round, last text round and phone check G (after the close-out round)

Source: the reports of the final fix round, the 4 last-round text tasks, 3 confirmed review findings, the fix report, the seed report and the phone check G report. The reviewer did not use the phone, did not run Gradle and did not run a git command that changes state. The reviewer checked the items marked **Verified** on disk at 06:42 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Final fix round (fixes for phone check C).** The fix report gives these changes: the overtime rate error uses the field label (C-VALID); the payslip PDF uses the plain business type, readable dates, a correction line and "Draft" (C-D2 to C-D4); Add staff asks before it discards typed data, and keeps the data on a config change (C-D5); the Adjust preview includes an over-limit recovery (C-D6); the manager Salary card has a gap between the subtitle and the amount (N43 / R-N1). The 9 files that section 1.4 lists as "changed after the last build" belong to this round. **Verified:** no file in `app/src` is newer than the current APK (see below), so the build and the tests now cover them. **Not checked:** the exact lines of the N43 fix. **Guess:** it is in `StaffPortalScreens.kt`, the file that changed at 02:06.

**Last text round: agent report against disk**

| Task | Agent report | Checked on disk |
|---|---|---|
| Text size names | `FontSizePreset.displayLabel()` in `EnumLabels.kt`; 4 `common_appearance_text_size_*` strings; `AppearanceSettingsSheet.kt` uses it. testTag not changed. | Reported by the agent. Phone: G-L-FONTNAMES Pass. The reviewer did not read the code. |
| WhatsApp text | Status words, the payslip message and the 2 share-menu titles moved to `strings_messages.xml`. `buildPayslipMessage` has a new `context` parameter with a `FirebaseApp` default and a `shortcut:` comment. "opened in whatsapp" is now "opened in WhatsApp". | Reported by the agent. Not seen on the phone (G-L-SHARE not run). |
| Repository errors | About 17 `require` and `check` messages in plain English. The text changed, not the conditions. | **Verified** for the review fix: `SalarySaathiRepository.kt:2197-2203` keeps `require(old.paymentStatus == PaymentStatus.PENDING.name)` and maps PAID, REVERSED and other statuses to their own text. Only the APPROVED case says "Reopen it". The other messages were not checked line by line. |
| "Staff", not "employee" | `strings_people.xml` and `strings_home.xml` values changed; the fix round changed 9 more values in `strings_messages.xml`, `strings_payroll.xml`, `strings_staff.xml` and `strings_settings-sheets.xml`. Keys not changed. | **Verified** in part: `strings_messages.xml:47` "No active staff to mark." and `strings_payroll.xml:167` "Select staff member". Phone: G-L-STAFFWORD Pass. |

**Review findings of the last text round (verified as fixed):** the two findings about the REVERSED status (wrong word "approved" and a "Reopen it" advice that fails) are fixed by the `when` at lines 2199-2203. The "employee" word finding is fixed by the 9 value changes above.

**Tests and build (verified):** 20 result files in `app/build/test-results/testDebugUnitTest`, all written at 06:04:59. They sum to 106 tests, 0 failures, 0 errors, 0 skipped. The APK `app-debug.apk` is from 06:04:20. `find app/src -newer app-debug.apk` lists **no file**. So the current tree is built and tested. Instrumented (`androidTest`) tests did not run.

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,515 lines added and 2,560 removed. `git status --porcelain` lists 73 entries.

**Test data (from the seed report):** the emulators were restarted empty, and a seed script wrote test data only. It has 3 users (owner, manager, staff), 2 companies, 3 staff, 42 attendance records with overtime, one open ₹3,000 advance, one ₹80 claim and 4 draft payroll records. This data made two earlier "not run" items possible: B6 with a limit above ₹0, and the overtime lines.

**Phone check G (Samsung SM-M307F):** results as the report gives them. The 21 `G-*.png` files exist (verified with `ls`; 281 PNG files in `evidence/` in total). The report says the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, the owner stayed on Field Ink, no share went out, and the camera and location were not used. **Not recorded:** the APK time. **Guess:** the phone used the 06:04 APK, because G-L-STAFFWORD shows the new "Staff (N selected)" text.

| Check | Result | Facts |
|---|---|---|
| G-SMOKE | Pass | Owner, manager and staff see their tabs. Field Ink is Selected, and the app is light on a dark phone. |
| G-F-OTERR | Pass | "Overtime rate (₹ per hour) can be at most ₹50,000." Cancel asks "Discard this new staff member?". Closes C-VALID. |
| G-F-CANCEL | Pass | Add staff with no typing closes at once. |
| G-F-ROTATE | Pass | At font scale 1.1 and then 1.3, the sheet stays open and keeps the name. Closes C-D5. |
| G-F-PDF | Pass | "Construction and contracting", "1 Jan 2026", "Status: Draft", and the net pay sum adds up. Closes C-D2 to C-D4. |
| G-F-ADJUST | Pass | Limit ₹3,000. Recovery 5,000 gives "You can recover up to ₹3,000", "New net pay: ₹8,647.83", Apply disabled. Closes C-D6 and the "limit above ₹0" gap of B6. |
| G-F-MGRCARD | Pass | At 1.3, a clear gap between the subtitle and ₹12,647.83. Closes N43 / R-N1. |
| G-L-FONTNAMES | Pass | Small, Default, Large, Extra large. |
| G-L-STAFFWORD | Pass | "Staff (0 selected)", then "Staff (1 selected)". |
| G-L-JOINERR | Pass | "Could not find the company" with a plain message. |
| G-L-SHARE | **Not run** | WhatsApp is installed, so the share opens WhatsApp directly and shows real chats. Code check only. |
| G-R13-OWNER | **Fail** | Home, Attendance, Finance (Approve with confirm) and Payroll pass. Staff fails: on a staff card, "Advance ₹3,000" wraps into a narrow column next to "₹15,000/month". |
| G-R13-MANAGER | Pass | Approvals and Salary cards readable at 1.3. |
| G-R13-STAFF | Pass | Today, Requests and History readable at 1.3. |
| G-START, G-END | Pass | Setup and restore. |

Totals: 14 Pass, 1 Fail, 1 Not run (from the report).

**Defects found by check G, with the cause where the reviewer checked it:**

| Id | Defect | Cause (checked on disk) | Since |
|---|---|---|---|
| G-D1 | Staff card "Advance ₹3,000" wraps into a narrow column at 130 % and 360 dp. Breaks the "360 dp and 130 %" rule. | **Verified:** `EmployeesScreen.kt:350-371` puts the rate `Text` and the advance `Text` in a plain `Row` with no wrap and no weight. | The `Row` is the same at `HEAD` (line 345, verified). This PR made the text longer ("Adv" became "Advance", section 1.4). **Guess:** at `HEAD` the shorter text fitted. |
| G-D2 | Weekly off and holiday days use the half-day tone. The calendar announces a Sunday off as "half day", and the legend counts it under "Half". | **Verified:** `DateTimePickers.kt:683-687` `isHalfDayTone` includes `WEEKLY_OFF` and `HOLIDAY`. | **Verified** pre-existing: the same function is at `HEAD` (line 673). |
| G-D3 | Manager Salary breakdown shows "₹378.6" (one decimal place). | Not checked. | Not checked. |
| G-D4 | Payslip PDF "How this was calculated": the monthly pay line goes to gross pay with no overtime line. The net pay sum is correct. | Not checked (the report names `PayslipPdfGenerator.kt` about lines 339-369). | Not checked. |
| G-D5 | "The cloud ledger server could not be reached..." uses jargon. | **Verified:** `strings_validation.xml:99`. Also "Private cloud ledger" at `strings_home.xml:244`. | Not checked. |
| G-D6 | Minor: "₹18000" example has no comma; at 130 % the "Monthly salary" chip text touches its border; the "Extra large" chip is cut at the screen edge of a scroll row. | Not checked. | Not checked. |
| G-D7 | "selfie & GPS" on the welcome screen. | Known; `strings_home.xml`. | Deferred with the camera and location work. |

Test setup note (not app code): after the emulator restart, the app kept a cached sign-in with an old uid and stayed offline until an in-app sign-out. Side effects of check G on the emulator data: one sign-out and sign-in of the owner, and **guess:** one "PDF payslip generated" log row for Babu Rao.

### 1.6 Phone defect round 2 and phone check H (after phone check G)

Source: the reports of 5 code tasks, 11 confirmed review findings, the fix report, the phone check H report and the doc reports for Phases 6, 7 and 8. The reviewer did not use the phone, did not run Gradle and did not run a git command that changes state. The reviewer checked the items marked **Verified** on disk at 07:13 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

Note on the defect ids: this document uses its own ids G-D1 to G-D7 (section 1.5). Phase 7 uses G-D1 to G-D8 with a different order. The table below names each defect, so the ids can be matched.

**Code changes: report against disk**

| Defect (section 1.5) | Change (from the reports) | Checked on disk |
|---|---|---|
| G-D1 staff card wrap at 130 % | The rate and the "Advance ₹X" text are in a `FlowRow`. The advance goes to its own line when both do not fit. The rate text is now "%1$s a month" and "%1$s a day". | **Verified.** `EmployeesScreen.kt:353-354` (`FlowRow`, with a comment), `@OptIn(ExperimentalLayoutApi::class)` at line 304. `strings_people.xml:24-25` say "%1$s a day" and "%1$s a month". |
| G-D6, part: "Monthly salary" chip at 130 % | The pay type chips are in a `FlowRow` with no `weight(1f)`. Each chip takes the width of its text. | **Verified.** `EmployeesScreen.kt:609`. |
| G-D2 weekly off and holiday tone | New tones `WEEKLY_OFF` and `HOLIDAY` with a neutral colour. The spoken word is "Weekly off" or "Holiday". Off days are not counted in the legend. A new legend chip "Weekly off or holiday". | **Verified.** `DateTimePickers.kt:105-106` (tones), 457 (not counted), 521 (legend chip), 548-549 (spoken words from `displayLabel()`), 575 and 582 (colours), 696-698 (`isHalfDayTone` matches only `HALF_DAY`), 703-704. `strings_components.xml:46`. |
| G-D3 "₹378.6" | Root fix in `formatInr`: two paise digits when there are paise, none for whole amounts. A display regex in `readableExplanation` also fixes text that is already stored. | **Verified** for the root fix: `SalarySaathiModels.kt:1064` sets `minimumFractionDigits = maximumFractionDigits`. **Not checked:** the regex lines. |
| Review finding: overtime hours as "2.0 hours" | The breakdown uses `dayNumber(totalOvertimeHours)` and "hour" for 1. | **Verified.** `PayrollEngine.kt:191`. |
| G-D4 PDF has no overtime line | The PDF sum now has "Base pay", "+ Overtime ₹Z (N hours × ₹R an hour)", additions and "= Gross earnings". When lines must be cut, the net pay line and the carry-forward line are kept. | **Verified.** `strings_payslip.xml:69` ("+ Overtime %3$s (%1$s × %2$s an hour)", no inner "=" sign). `PayslipPdfGenerator.kt:343` (at most 5 lines), 391-395 (the tail is kept; the rule line goes first only when there is room). The reviewer opened `H-PDF.png`: the sum reads "Base pay ₹14,711.54 + Overtime ₹216.34 (2 hours × ₹108.17 an hour) = Gross earnings ₹14,927.88 + Correction from last month ₹500 = Net pay ₹15,427.88". The sums are correct. |
| G-D5 "cloud ledger server" | Plain words in the offline, database and busy errors. | **Verified.** `strings_validation.xml:99` "Could not connect. Check your internet and try again."; line 113 "there were too many requests"; line 114 "Could not finish this action. What you entered is kept. Please try again." **Still open (verified):** `strings_home.xml:244` "Private cloud ledger synced to your account". |
| G-D6, part: "₹18000" | The validator passes `formatInr(...)` for the example and for 4 limit messages. The strings use `%N$s` with no ₹ prefix, so Indian grouping and paise are kept. | **Verified.** `FormValidators.kt:181, 186, 360, 372, 381`; `strings_validation.xml:23, 25, 48, 49, 52`. `rateExample` at line 499 stays "18000", and line 181 formats it. |

**Tests and build (verified):** 20 result files in `app/build/test-results/testDebugUnitTest`, all written at 06:59:36. They sum to 109 tests, 0 failures, 0 errors. The APK is from 06:56:52. `find app/src -newer app-debug.apk` lists only `app/src/test/.../PayrollEngineTest.kt` (06:58:07). This is a test file, and the test results (06:59) are newer than it. So the current tree is built and tested. The last lines of `defects2-fix.log` say `BUILD SUCCESSFUL`. The fix report gives 3 new tests in `PayrollEngineTest`. Instrumented (`androidTest`) tests did not run.

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,602 lines added and 2,575 removed. `git status --porcelain` lists 73 entries.

**Phone check H (Samsung SM-M307F, APK of 06:56):** results as the report gives them. The report says that the APK was newer than all changed source files, `adb install -r` gave "Success", the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, the owner ended on Field Ink, no share went out, and the camera and location were not used. The 8 `H-*.png` files exist (verified with `ls`; 288 PNG files in `evidence/`, 20 `G-*.png`).

| Check | Result | Facts |
|---|---|---|
| H-START, H-END | Pass | Setup and restore. |
| H-STAFFCARD | Pass | Chotu Lal card: "₹15,000 a month" in full, "Advance ₹3,000" in full on its own line. **Verified** by the reviewer in `H-STAFFCARD.png`. Add staff chips fit their text; touch area 48 dp. Discarded with no save. Closes G-D1 and the chip part of G-D6. |
| H-CAL | Pass | Sundays are neutral grey and are read out as "Weekly off". Legend: Present (8), Half (2), Absent (2), Not marked (17), and "Weekly off or holiday". Half (2) matches the real half days. Same in the staff History calendar. **Limit:** no holiday record in the test data, so the holiday tone was not seen. Closes G-D2 for the weekly off. |
| H-MONEY | Pass | Manager Salary breakdown: "Overtime: 3.5 hours × ₹108.17 an hour = ₹378.60". Whole amounts have no decimals. Closes G-D3. |
| H-PDF | Pass | The PDF sum has the overtime line and adds up (see above). Closes G-D4. |
| H-TEXT | Pass | Add staff error: "... for example, ₹18,000." The offline error text was checked in the code only (the network was not turned off). Closes the "₹18000" part of G-D6 and the offline part of G-D5. |

Totals: 7 Pass, 0 Fail (from the report). G-L-SHARE was not run again on purpose: WhatsApp on the test phone would show the tester's real chats. It stays a code check only.

**New defects found by check H (all minor, from the report):**

| Id (Phase 7) | Defect | Reviewer note |
|---|---|---|
| H-D1 | A weekly off cell (grey, dark grey dot) looks almost the same as a "Not marked" cell (grey, lighter grey dot). | The legend chip "Weekly off or holiday" now exists, so the colour has a name. **Guess:** some users still mix the two up. |
| H-D2 | All-staff calendar: the legend counts one tone per day (for example "Absent (0)"), but the cells show absent and half-day mini dots. | **Guess:** older than this PR. The reviewer did not compare with `HEAD`. |
| H-D3 | The spoken label has a capital letter in the middle of the sentence ("6 December 2026, Weekly off"). | Screen reader only. Small. |
| H-D4 | The payslip PDF heading is "Employee details", and "Bills repaid (not salary): +₹0" has a "+" on a zero amount. | **Verified** in `H-PDF.png` (deleted later, see below) and at `strings_payslip.xml:7`. **Fixed** in section 1.7. |

**Evidence problem (verified at 07:13):** `H-PDF.png` showed the test company address ("Main road, Pune") and two test phone numbers in the PDF header. These are seed data, not a real person. But the evidence rule of Phase 7, section 2, does not allow an address, and the same rule removed `G-F-PDF.png`. **Done (verified at 08:16):** the lead deleted `H-PDF.png`. Neither file is in `evidence/` now. See section 1.7 for the files that still show a phone number.

**Out of date outside the repository (verified):** the draft commit and PR texts in the session scratchpad (`pr-texts.md`, 06:49) still say 106 tests and call R13-OWNER (G-D1) open. They also hold a local log path. Correct them before the PR.

### 1.7 Last minor round and phone check M (after phone check H)

Source: the reports of 5 code tasks, 1 confirmed review finding, the fix report, the phone check M report and the doc reports for Phases 6, 7 and 8. The reviewer did not use the phone, did not run Gradle and did not run a git command that changes state. The reviewer checked the items marked **Verified** on disk at about 08:16 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Code changes: report against disk**

| Defect | Change (from the reports) | Checked on disk |
|---|---|---|
| G-D6, last part: "Extra large" chip cut at the screen edge | The text size chips are in a `FlowRow` and wrap to a second line. | **Verified.** `AppearanceSettingsSheet.kt:13` (import), 522 (`FlowRow`), 536 (testTag `font_size_<preset>` kept). |
| G-D5, last part: "Private cloud ledger" | New sign-in note: "Your records are saved to your account". | **Verified.** `strings_home.xml:244`. The only `&amp;` left in `res/values` is `strings_home.xml:236` ("selfie &amp; GPS"), which is deferred. |
| H-D1 off day looks like "Not marked" | Off days show a text mark "Off" in place of the dot. The legend chip uses the same mark. | **Verified.** `DateTimePickers.kt:513` (`common_calendar_off_mark`), 654, 680, 699, 720 (`OffMark`). |
| Review finding cal-offmark-overflow | On a mixed day in the all-staff view, the "Off" mark moved to its own line below the dots, so the dots are not cut at 130 %. | **Verified** in part: line 680 (`if (hasOff) OffMark(offMark)`). **Not checked on a phone** (see the limits below). |
| H-D2 all-staff legend counts | The all-staff legend shows no counts ("Present", "Half", "Absent", "Not marked"). The one-staff view keeps the counts. | **Verified.** `DateTimePickers.kt:527-530` (`*_plain` strings). |
| H-D3 capital letter in the spoken label | "weekly off" and "holiday" in lower case. | **Verified.** `DateTimePickers.kt:559-560`. |
| H-D4 "Employee details" and "+₹0" | Heading "Staff details". The "+" shows only when the bills amount is above 0. | **Verified.** `strings_payslip.xml:7` and 43; `PayslipPdfGenerator.kt:272-277`. |
| F4 branding text in code | Phone, GSTIN, logo and length messages read from `strings_payslip.xml` through the existing `AppStrings.get` helper. The header says "Phone:", not "Ph:". | **Verified.** `strings_payslip.xml:69-74`; `DocumentBranding.kt:58-59, 64-65, 74-75`. |
| F3 last literal | "Your staff profile is not set up yet. Ask the owner." moved to `strings_staff.xml`. | **Verified.** `strings_staff.xml:139`; `SalarySaathiApp.kt:616, 1027, 1099`. |
| `formatInr` two paise digits | No code change; the fix was already in the tree. New `FormatInrTest`. | **Verified.** `SalarySaathiModels.kt:1066`. `FormatInrTest` has 3 tests. The large amount test checks only the end ",567.50", because the JVM and Android group lakhs in different ways (comment at line 21). So the lakh grouping is proven only on the phone (H-MONEY, M-MONEY). |

**Tests and build (verified):** 21 result files in `app/build/test-results/testDebugUnitTest`, all written at 07:52:09. They sum to 112 tests, 0 failures, 0 errors, 0 skipped. `FormatInrTest` is one of them (3 tests). `minor-fix.log` (07:52) is the last log of this round. The fix report gives "BUILD SUCCESSFUL in 3m 47s". Instrumented (`androidTest`) tests did not run.

**Changed after the last test run (verified at 08:16):** the APK is now from **08:11:55**, but no test result is newer than 07:52, and the reviewer found no log for an 08:11 build. After that APK, 9 files changed between 08:13 and 08:15: `DateTimePickers.kt`, `FinanceWidgets.kt`, `AdvancesExpensesScreen.kt`, `EmployeeLedgerScreen.kt`, `PayrollScreen.kt`, `StaffPortalScreens.kt`, `strings_components.xml`, `strings_payroll.xml` and a new test `CalendarDayStatusCountsTest.kt`. The edits were still going on while the reviewer read them. Facts: `FinanceWidgets.kt:33-35` has a new `signedInr` that shows "₹0" with no sign, and the new test checks per-status counts for one calendar day. **Guess:** another workflow is fixing M-D1 (signs on zero) and M-D2 (one spoken status on a mixed day). No build, test run or phone check covers these 9 files. Phone check M ran on the APK of 07:51 (phone report), so it does not cover them either.

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,730 lines added and 2,603 removed. `git status --porcelain` lists 75 entries. These counts include the unbuilt edits above.

**Phone check M (Samsung SM-M307F, APK of 07:51):** results as the report gives them. The report says that the APK was newer than all changed source files, `adb install -r` succeeded, the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, the owner ended on Field Ink and the Second Shop company, no share went out, and the camera and location were not used. `ls` shows 15 `M-*.png` files (the Phase 7 doc report says 16) and 299 PNG files in `evidence/`.

| Check | Result | Facts |
|---|---|---|
| SETUP | Pass | Setup, install and restore. |
| M-CHIP | Pass | At 1.0 and 1.3 the text size chips wrap to 2 lines. "Extra large" shows in full. Closes the last part of G-D6. |
| M-CAL | Pass | Weekly off cells show the "Off" mark; "Not marked" cells show a grey dot. The all-staff legend has no counts. One-staff and staff History counts match the cells. Spoken labels are in lower case. Closes H-D1 to H-D3. **Limit:** the APK of 07:51 comes from the fix run, so it has the cal-offmark-overflow fix (from the fix report and the phone report). But the report does not describe a mixed day with an off day at 130 %. So that layout is not proven on the phone. |
| M-PDF | Pass, text only | PDF text read with a PDF library, no screenshot. "Staff details", "Bills repaid (not salary): ₹0" with no "+", header "Phone: …" (no "Ph:"). Closes H-D4. **Not checked:** the "GSTIN:" label (the test company has no GSTIN). |
| M-MONEY | Pass | All amounts seen have 0 or 2 paise digits, for example ₹378.60 and ₹7,650. |
| M-TEXT | Pass | Sign-in note "Your records are saved to your account", one line at 1.0 and 1.3. Closes G-D5. |
| M-SMOKE | Pass | Owner, manager and staff home screens at 1.3. No crash. |

Totals: 7 Pass, 0 Fail (from the report).

**New defects found by check M (all minor, from the report):**

| Id (Phase 7) | Defect | Reviewer note |
|---|---|---|
| M-D1 | Payroll staff cards show "Reimbursements +₹0" and "Deductions -₹0". The finance ledger had the same "+" in `strings_finance.xml:29`. | **Verified:** `strings_finance.xml:29` no longer holds a "+" ("Bills repaid %2$s"). A fix is in progress (unbuilt edits above). |
| M-D2 | An all-staff calendar day with more than one status speaks only one status (for example "2 December 2026, present" with one staff absent). | **Guess:** older than this PR. A fix is in progress (unbuilt edits above). |
| M-D3 | Payroll staff card subtitle cut at 130 %: "EMP-001 • 25.5 payable ...". | Small loss of text at 130 %. Not checked on disk. |
| M-D4 | `DocumentBranding.DEFAULT_FOOTER` is still English text in code. | A test checks the constant (code agent report). Not a user text rule break: the footer is a default that the owner can change. |

**Evidence review (verified by this reviewer):**

- `G-F-PDF.png`, `H-PDF.png`, `C-PDF-1.3.png`, `C-PDF-sheet-1.3.png` and `V-final-payslip.png` are **not** in `evidence/` now. The Phase 7 doc agent reports that it deleted the last 3 because they showed the test company phone number.
- The reviewer opened 6 older files that can show company details. **None shows an address.** The address fields are empty in `v_edit_company.png` and `V-A11-company-form.png`. `v_join_found.png` and `v_switch_company.png` show no phone number and no address.
- **4 files still show the test company phone number "9876543210":** `v_payslip_sheet.png` and `v_branding.png` ("Ph: 9876543210" in the company header), `v_edit_company.png` and `V-A11-company-form.png` (the "Business phone" field). It is seed data, not a real person. But the evidence rule does not allow a phone number of a company, and the lead deleted 3 files for the same reason.
- **Not checked:** the other older files. The reviewer did not open all 299 files. The Phase 7 doc agent reports that it opened every file newer than `evidence-audit.md`.
- **Dangling links (verified with `grep`):** Phase 8 still names the deleted files `V-final-payslip.png` (lines 393 and 462) and `C-PDF-sheet-1.3.png` and `C-PDF-1.3.png` (lines 523, 527 and 785) as evidence. Phase 7 names them only in its deletion notes. Phase 6 names `G-F-PDF.png` and `H-PDF.png` only in its deletion note. No phase document links `G-F-PDF.png` or `H-PDF.png` as evidence now.

**Status of the earlier open items:** G-D5, G-D6, H-D1 to H-D4, F3 and F4 are fixed, built, tested (112 of 112) and passed on the phone (H-D4 and F4 as a text check only). Not proven on the phone: the "GSTIN:" label, the F3 message (the test data cannot reach that state), and the cal-offmark-overflow layout on a mixed day at 130 %.

**Update (09:05, section 1.8):** the 9 files that changed after 08:11 are now built and tested. The 4 files that showed the company phone number are deleted. Section 1.8 replaces the "Changed after the last test run" and "Evidence review" paragraphs above.

### 1.8 Zero-sign round and phone check Z (after phone check M)

Source: the reports of 3 code tasks, 1 confirmed review finding, the fix report, the phone check Z report and the doc reports for Phases 6, 7 and 8. The reviewer did not use the phone, did not run Gradle and did not run a git command that changes state. The reviewer checked the items marked **Verified** on disk at about 09:00 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Code changes: report against disk**

| Defect | Change (from the reports) | Checked on disk |
|---|---|---|
| M-D1 "+₹0" and "-₹0" on the payroll staff card | The card strip shows the sign only when the rounded amount is not 0. A sub-paisa correction is hidden. | **Verified** in part: `strings_payroll.xml:72-73` ("Reimbursements %1$s%2$s", "Deductions %1$s%2$s"). The sign logic in `PayrollScreen.kt` was not read line by line. Phone: Z-PAYCARD Pass. |
| M-D1, other screens | New shared helper `signedInr(amount, sign)`. A value that rounds to 0 shows "₹0" with no sign. Used in the ledger, finance and staff screens. | **Verified:** `FinanceWidgets.kt:35-42`. The callers in `EmployeeLedgerScreen.kt`, `AdvancesExpensesScreen.kt` and `StaffPortalScreens.kt` were not read line by line. Phone: Z-LEDGER Pass. |
| Review finding explanation-zero-sign ("View breakdown" and slip sheet) | `readableExplanation` changes "Reimbursements +₹0\n" and "Deductions -₹0\n" to the same text with no sign, at display time only. The match includes the newline, so "+₹0.50" does not match. Old stored records also get the fix. | **Verified:** `PayrollEngine.kt:510-511`. New test `readableExplanation_zeroAmountsHaveNoSign` (`PayrollEngineTest.kt:255`). The generated text at `PayrollEngine.kt:453` is not changed: it still writes "+" and "-". So no stored value or field format changes. |
| M-D2 one spoken status on a mixed day | New pure function `calendarDayStatusCounts`. The all-staff cell speaks each status with its count, for example "2 December 2026, 2 present, 1 absent". Zero counts are left out. 6 new plurals. | **Verified:** `DateTimePickers.kt:764`; `CalendarDayStatusCountsTest` has a result file. The plurals were not read line by line. Phone: Z-CAL Pass (UI dump, not TalkBack). |
| M-D3 card subtitle cut at 130 % | The staff code and the payable days are on two lines, each with at most 2 lines. | **Verified on evidence:** `Z-PAYCARD-f130.png` shows "EMP-001" and "25.5 payable days" in full. |

**Tests and build (verified):** 22 result files in `app/build/test-results/testDebugUnitTest`, all written at 08:39:27. They sum to 116 tests, 0 failures, 0 errors, 0 skipped. `CalendarDayStatusCountsTest` is one of them. The last lines of `zero-fix.log` read "BUILD SUCCESSFUL in 6m 1s". The APK is from 08:37:30. `find -newer` on the APK and on the test results lists no file in `app/src` (`.omc/` left out). So the tree is frozen, built and tested. Instrumented (`androidTest`) tests did not run.

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,744 lines added and 2,603 removed. `git status --porcelain` lists 75 entries. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD`. `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec.

**Phone check Z (Samsung SM-M307F, APK of 08:37):** results as the report gives them. The report says that the APK was newer than all source edits, the install succeeded, the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, the owner ended on Field Ink, no PDF was shared, and the selfie, location and gallery buttons were not tapped.

| Check | Result | Facts |
|---|---|---|
| START | Pass | Setup and install. Test data problem and workaround: see "Test environment" below. |
| Z-PAYCARD | Pass | At 360 dp, font 1.0 and 1.3: "Reimbursements ₹0", "Deductions ₹0", "Correction +₹500", "Deductions -₹1,000". No "+₹0" or "-₹0". The subtitle shows in full. The "View breakdown" text has no "+₹0" or "-₹0". Closes M-D1 and M-D3. |
| Z-LEDGER | Pass | Ledger, Finance and staff Requests: "Bills repaid ₹0", "Recovered ₹0", "+₹80", "+₹3,000 → ₹3,000". No "+₹0" or "-₹0". Checked at 1.3 only. |
| Z-CAL | Pass | Spoken labels from a UI dump: "2 December 2026, 2 present, 1 absent", "3 December 2026, 2 present, 1 half day", "6 December 2026, 3 on weekly off", "15 December 2026, today, 3 not marked". Closes M-D2. |
| Z-GSTIN | Pass, text only | A test GSTIN was saved. The PDF header line has "GSTIN: 27ABCDE1234F1Z5" (PDF read with a PDF library, no screenshot, the pulled PDF deleted). The test GSTIN was then removed from the emulator data. Closes the "GSTIN:" label item of section 1.7. |
| Z-SMOKE | Pass | Owner, manager and staff home screens at 1.3. No cut text. |
| END | Pass | Settings restored and read back. Night mode "yes" at start and end. Field Ink selected. |

Totals: 7 Pass, 0 Fail (from the report).

**New defects found by check Z (all minor; ids as in Phase 7):**

| Id | Defect | Reviewer note |
|---|---|---|
| Z-D1 | A cleared GSTIN, address or WhatsApp business number is not saved in Edit company. The old value stays in Firestore. | **Verified** in part: `SalarySaathiModels.kt:333` maps a blank GSTIN to null, and the map drops null values with `filterValues { it != null }`. The report says `HEAD` has the same code, so the defect is older than this PR (not checked by the reviewer). A fix must write a field delete, so it changes how a Firestore field is written. Not for this PR. |
| Z-D2 | Two minus signs: the payroll card and `signedInr` use a hyphen ("-₹1,000"); the ledger strings use U+2212 ("−₹1,000"). | **Verified:** `FinanceWidgets.kt:39` uses "-"; `Z-LEDGER-salary-f130.png` shows "−₹1,000". Look only. |
| Z-D3 | At 130 %, the last chip of some sideways-scrolling chip rows is cut at the screen edge (ledger "Expenses", Finance "Active" and "Approved"). | **Verified on evidence** for the ledger: `Z-LEDGER-salary-f130.png`. **Guess:** the rows scroll, so no function is lost. |
| Z-D4 | The ledger header shows "₹15,000/month" and wraps at 130 %. The staff card says "a month". | **Verified on evidence:** `Z-LEDGER-salary-f130.png`. Text style only. |

**Still in the code (from the code reports, verified on disk):** `strings_staff.xml:85` (`staff_salary_period_days`, "%1$s • %2$s payable days") is not a plural, so 1 day reads "1 payable days". **Guess:** a staff member with exactly 1 payable day is rare. No unit test exists for `signedInr`. **Correction (10:08, section 1.10):** this is wrong. The caller picks the singular string for 1 day.

**Test environment (not app code):** `app/google-services.json` was written at 08:10 and now names another Firebase project than the emulator data. The file is not tracked: `.git/info/exclude:49` hides it (verified). So it is not part of the change. The checker seeded the same test data under the second project id; the emulators were not stopped. Restore the earlier file, or seed both project ids, before the next phone run.

**Evidence review (verified by this reviewer):**

- `ls` shows 306 PNG files in `evidence/`, with 11 `Z-*.png` files.
- `v_payslip_sheet.png`, `v_branding.png`, `v_edit_company.png` and `V-A11-company-form.png` are **not** in `evidence/` now. The Phase 7 doc agent reports that it deleted them because they showed the test company phone number. `G-F-PDF.png`, `H-PDF.png`, `C-PDF-1.3.png`, `C-PDF-sheet-1.3.png` and `V-final-payslip.png` are also still gone.
- The reviewer opened `Z-SMOKE-owner-f130.png`, `Z-PAYCARD-f130.png` and `Z-LEDGER-salary-f130.png`. None shows an address, a phone number, a face, a chat, a selfie, a camera preview or a map. The Phase 7 doc agent reports that it opened all 11 `Z-*.png` files with the same result.
- **Address (fact):** every file that a review found with an address (`G-F-PDF.png`, `H-PDF.png`) is deleted. No later review found an address in a file that is still on disk. **Limit:** no single reviewer opened all 306 files. The older `v_*.png` files had a review in round 4 (Phase 7) and a part review in section 1.7.
- **Phone number (fact):** every file that a review found with the company phone number is deleted.
- **Dangling links (verified with `grep`):** Phase 8 still names the 4 deleted files as evidence: lines 281, 348, 349, 352 and 354. Its item 38a (line 889) still calls them open (**fixed later**, see section 1.9). Phases 6 and 7 name them only in deletion notes. Phase 8 no longer names `V-final-payslip.png`, `C-PDF-1.3.png` or `C-PDF-sheet-1.3.png` as evidence.

**Issue comment (verified at about 09:02 IST, read-only):** `gh issue view 15 --json comments` gives 1 comment. The deferral comment is not posted yet.

**Status of the earlier open items:** M-D1, M-D2 and M-D3 are fixed, built, tested (116 of 116) and passed on the phone. The "GSTIN:" label is proven in the PDF (text only). M-D4 (`DEFAULT_FOOTER` in code) stays open; it is not a rule break (section 1.7). Still not proven on the phone: the F3 message, a mixed day with an off day at 130 %, a correction under half a paisa, and the calendar labels with TalkBack.

**Update (09:50, section 1.9):** Z-D1 and Z-D2 are fixed, built, tested and passed on the phone. Z-D3 is now a note, not a defect. Section 1.9 replaces the Z-D1 reviewer note "Not for this PR": the fix is in the tree now, and the maintainer must decide if it stays (section 7.1).

### 1.9 Clear-fields and minus-sign round and phone check K (after phone check Z)

Source: the reports of 2 code tasks, 1 confirmed review finding, the test and fix report, the phone check K report and the doc reports for Phases 6, 7 and 8. The reviewer did not use the phone, did not run Gradle and did not run a git command that changes state. The reviewer checked the items marked **Verified** on disk at about 09:43 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Code changes: report against disk**

| Defect | Change (from the reports) | Checked on disk |
|---|---|---|
| Z-D1 a cleared optional company field keeps its old value | New helper `String?.orDelete()`. A blank optional field in an update map writes `FieldValue.delete()`; a filled field is written trimmed. Company: `address`, `whatsappBusinessNumber`, `gstin`. Staff: `branchId`, `branchName`, `whatsappNumber`, `department`, `designation`, `leavingDate`, `salaryEffectiveDate`, `bankAccountNumber`, `ifscCode`, `upiId`. Not changed on purpose: `Company.ownerEmail`, `Employee.staffUid`. | **Verified:** `SalarySaathiModels.kt:166` (helper), `:333, 335, 336` (company), `:446-466` (staff). Callers: `SalarySaathiRepository.kt:522` and `:761` (`batch.update`) and `:924` (`docRef.update`). No caller uses `set()` with these maps. The Edit staff form starts from a copy of the saved record (`EmployeesScreen.kt:958`), so fields that the form does not show keep their values. New `CompanyUpdateMapTest` (4 tests) has a result file. Phone: C-CLEAR Pass (GSTIN only). |
| Z-D2 two minus signs | `signedInr` shows U+2212 for every negative amount, and also when a caller passes "-". The payroll card strip, the ledger and the advance history use the helper. The 3 `payroll_part_*` strings now take one value. | **Verified:** `FinanceWidgets.kt:35-42` and `:118`; `PayrollScreen.kt:706`; `EmployeeLedgerScreen.kt:346`; `strings_payroll.xml:72-74`. `AdvancesExpensesScreen.kt:749` and `StaffPortalScreens.kt:1297-1299` still pass "-"; the helper shows it as U+2212. New `SignedInrTest` (3 tests) has a result file. Phone: C-MINUS Pass. |
| Review finding minus-explanation-hyphen ("View breakdown", slip sheet, staff payslip, PDF rule line) | `readableExplanation` changes "-₹" to "−₹" at display time, after the zero rule. The text that builds `explanationSummary` is not changed. | **Verified:** `PayrollEngine.kt:511` (zero rule) and `:514` (`text.replace("-₹", "−₹")`). Callers: `PayrollScreen.kt:742`, `SalarySlipSheet.kt:288`, `StaffPortalScreens.kt:1524`, `PayslipPdfGenerator.kt:398`. `PayrollEngineTest.kt:261` now expects "Deductions −₹0.50". |

**Tests and build (verified):** 24 result files in `app/build/test-results/testDebugUnitTest`. `CompanyUpdateMapTest`, `SignedInrTest` and `PayrollEngineTest` were written at 09:23:53. The files sum to 123 tests, 0 failures, 0 errors, 0 skipped. The APK is from 09:21:47. `find -newer` on the APK and on the test results lists no file in `app/src` (`.omc/` left out). So the tree is frozen, built and tested. Instrumented (`androidTest`) tests did not run. The build log of this round was not read; the test report gives "EXIT 0".

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,767 lines added and 2,617 removed. `git status --porcelain` lists 77 entries. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD`. `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec.

**Phone check K (Samsung SM-M307F, APK of 09:21):** results as the report gives them. The report says that the APK was newer than the source edits, the install succeeded, the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, the owner ended on Field Ink, and the camera and location were not opened.

| Check | Result | Facts |
|---|---|---|
| C-CLEAR | Pass, text only | At 360 dp, font 1.0 and 1.3: a test GSTIN was saved, then cleared in Edit company. A REST read of the emulator company document gave the GSTIN after the save and no `gstin` field after the clear. The form showed an empty GSTIN field when opened again. No screenshot, because the form shows the test phone number. The test data ends with no GSTIN. |
| C-MINUS | Pass | At 360 dp, font 1.0 and 1.3: "Deductions −₹1,000" on the payroll card, "Advance recovery (up to ₹3,000 due): −₹1,000" in the breakdown, "Advance cut −₹1,000" in the ledger. The UI dump bytes are E2 88 92 (U+2212). No hyphen in a money amount. Zero shows "₹0". |
| C-SMOKE | Pass | Owner, manager and staff home screens at 1.3. No cut text. Correct plurals. |

Totals: 3 Pass, 0 Fail (from the report).

**Reviewer check of the evidence (verified):** `K-C-MINUS-payroll-1.3.png` shows "Deductions −₹1,000" and "Deductions ₹0". `K-C-MINUS-ledger-1.0.png` shows "Advance cut" and "−₹1,000" on two lines (K-D2). The minus sign looks like U+2212 on screen; the reviewer did not read the bytes.

**New defects found by check K (both minor; ids as in Phase 7):**

| Id | Defect | Reviewer note |
|---|---|---|
| K-D1 | The Payroll summary shows "Advance recovery ₹1,000" with no sign. The staff card on the same screen shows "Deductions −₹1,000". | Text style only. Both use a plain label, so the meaning is clear. |
| K-D2 | At 360 dp and 1.0, the ledger line can break between "Advance cut" and "−₹1,000". | **Verified on evidence:** `K-C-MINUS-ledger-1.0.png`. Look only. A non-breaking space would keep them together. |

**Stored data (fact and decision):** the Z-D1 fix changes what Firestore keeps after an edit. Before, a cleared optional field kept its old value. Now the update removes the field. No field name or type changes. Kept text values are now saved trimmed. `firestore.rules` has no rule for these fields (Phase 6 report; the reviewer did not read the rules again). The rule of this work says "no Firestore field or stored-value change". The fix changes how a stored value is written, so the maintainer must accept it or undo it (section 7.1). **Guess:** the change is safe for readers, because the app reads a missing optional field as empty, the same as a blank value. The reviewer did not test an older app version against a deleted field.

**Not changed (verified):** `AttendanceRecord.toUpdateMap` (`SalarySaathiModels.kt:526-545`) still drops a blank `notes` or `rejectionReason`, so clearing them keeps the old value. `formatInr` still shows a hyphen for a negative amount ("-₹500", `FormatInrTest`). **Guess:** no screen calls `formatInr` on a negative amount now; phone check K saw no hyphen in a money amount.

**Not proven on the phone:** the clear fix for the company address and WhatsApp number and for the staff fields; the U+2212 sign on the manager salary card, the staff payslip, the salary slip sheet and the PDF rule line. **Guess:** the PDF font can draw U+2212, because the app uses the system font; nobody opened a PDF with a negative amount.

**Evidence review (verified by this reviewer):**

- `ls` shows 313 PNG files in `evidence/`, with 7 `K-*.png` files (written from 09:30 to 09:37).
- The 9 files deleted for privacy are still absent: `G-F-PDF.png`, `H-PDF.png`, `C-PDF-1.3.png`, `C-PDF-sheet-1.3.png`, `V-final-payslip.png`, `v_payslip_sheet.png`, `v_branding.png`, `v_edit_company.png`, `V-A11-company-form.png`.
- The reviewer opened `K-C-MINUS-payroll-1.3.png`, `K-C-MINUS-ledger-1.0.png`, `K-C-SMOKE-owner-1.3.png` and `K-C-SMOKE-staff-1.3.png`. None shows an address, a phone number, a face, a chat, a selfie, a camera preview or a map. The staff home shows the "Take selfie" and "Get location" buttons only. The Phase 7 doc agent reports that it opened all 7 `K-*.png` files and the 108 other newer files with the same result, except the "+91 9876543210" example hint in 3 files (see below).
- **Address (fact):** every file that a review found with an address is deleted. No review since then found an address in a file on disk. **Limit:** no single reviewer opened all 313 files.
- **Phone number example (from the Phase 7 doc report, not checked by this reviewer):** `C-VALID-1.0`, `G-F-OTERR` and `H-TEXT` show the input hint "+91 9876543210". It is a format example in the app, not the number of a company or a person. **Guess:** the evidence rule does not cover a format hint. The maintainer can ask for these to be blanked.
- **Dangling links (verified with `grep`):** Phase 8 names the 4 phone number files only in item 38a, as deleted files. Item 38a is "Done".

**Issue comment (verified at about 09:44 IST, read-only):** `gh issue view 15 --json comments` gives 1 comment. The deferral comment is not posted yet.

**Phase documents (verified with `grep`):** Phases 6, 7 and 8 have a section for this round and the total of 123 tests. Phase 6 has a "Clear fields round" section. It does not use the words "phone check K" and does not name a `K-*` file.

**Status of the earlier open items:** Z-D1 is fixed for the company and staff update maps (phone: GSTIN only). Z-D2 is fixed on the screens that phone check K saw. Z-D3 is a note: the chip rows scroll, so no function is lost. Z-D4 ("₹15,000/month" in the ledger header) stays open; `K-C-MINUS-ledger-1.0.png` still shows it. ~~"1 payable days" (`strings_staff.xml:85`)~~ (not a defect, section 1.10) and M-D4 stay open. The missing `signedInr` test is now `SignedInrTest`.

**Update (10:10, section 1.10):** K-D1 and K-D2 are fixed and passed on the phone. "1 payable days" is not a defect (section 1.10).

### 1.10 Sign and line-break round and phone check Q (after phone check K)

Source: the reports of 2 code tasks, the test report, the phone check Q report, the doc reports for Phases 6, 7 and 8, and the last critic pass of the previous run. The review found 0 confirmed findings for this round. The reviewer did not use the phone, did not run Gradle and did not run a git command that changes state. The reviewer checked the items marked **Verified** on disk at about 10:08 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Code changes: report against disk**

| Defect | Change (from the reports) | Checked on disk |
|---|---|---|
| K-D1 the Payroll summary shows "Advance recovery ₹1,000" with no sign | The summary uses `signedInr` for Reimbursements ("+"), Advance recovery ("−") and Other deductions ("−"). Zero shows "₹0" with no sign. Gross and Net pay keep `formatInr`, because they are totals. Labels and sums are not changed. | **Verified:** `PayrollScreen.kt:395-406`. The Correction row already used `signedInr`. |
| K-D2 the ledger line can break between "Advance cut" and "−₹1,000" | The 5 `finance_ledger_payroll_*` strings use a no-break space (U+00A0) inside each "label amount" pair, and a word joiner (U+2060) after the literal "−". The line can break only at the normal space before each "•". No key changed. The Kotlin code is not changed. | **Verified:** `strings_finance.xml:29-34`. |

**Tests and build (verified):** 24 result files in `app/build/test-results/testDebugUnitTest`, all written at 09:55:28. They sum to 123 tests, 0 failures, 0 errors, 0 skipped. This round added no test. `cosmetic-integrate.log` was written at 09:55:29. Instrumented (`androidTest`) tests did not run.

**A later edit after the tests (verified on disk, not in any report that this reviewer read):** `strings_finance.xml` was written again at 10:05:38. `finance_ledger_code_monthly_salary` (line 20) now reads "%1$s • %2$s a month", so the ledger header no longer shows "/month". This is the fix for Z-D4. The APK on disk is from 10:06:56, and `find -newer` on it lists no file in `app/src` (`.omc/` left out). No build log of 10:06 is in the session scratchpad. **Facts:** the 10:05 edit is a text-only change. No file in `app/src/test` contains "a month" or "/month". **Guess:** the 10:06 APK holds the edit and the unit tests would still pass. Nobody ran the tests on it, and nobody checked it on the phone. Phone check Q used the APK of 09:54, so `Q-LEDGER-*.png` still shows "₹15,000/month".

**Git (verified, read-only):** `git diff --stat HEAD` shows 46 changed tracked files, 4,769 lines added and 2,617 removed. `git status --porcelain` lists 77 entries. `strings_finance.xml` is a new file, so it is not in the diff count. `FinanceWidgets.kt` was last written at 09:06, so `signedInr` is not changed in this round.

**Phone check Q (Samsung SM-M307F, APK of 09:54):** results as the report gives them. The report says that the APK was newer than both source edits, the install succeeded, the settings were restored (font_scale 1.1, density 450, stay-on 0), night mode was not changed, the owner ended on Field Ink, and the camera, location, WhatsApp, a share target and a PDF were not opened.

| Check | Result | Facts |
|---|---|---|
| Q-SUMMARY | Pass | December 2026 at 360 dp, font 1.0 and 1.3: Gross ₹36,225.71, Reimbursements ₹0, Advance recovery −₹1,000 (U+2212 in the UI dump), Other deductions ₹0, Correction +₹500, Net pay ₹35,725.71. 36,225.71 − 1,000 + 500 = 35,725.71. The signs match the staff cards. |
| Q-LEDGER | Pass | Chotu Lal, Salary tab, at 1.0 and 1.3: "Earned ₹13,647.83 • Bills repaid ₹0 •" on line 1 and "Advance cut −₹1,000" on line 2. No label is split from its amount. |
| Q-SMOKE | Pass | Owner, manager and staff home screens at 1.3. No cut text. Correct plurals ("3 staff members not marked today", "1 expense claim waiting"). The top 300 px of each image are cut off to remove the company header. |

Totals: 3 Pass, 0 Fail (from the report).

**Reviewer check of the evidence (verified):** the reviewer opened all 7 `Q-*.png` files. `Q-SUMMARY-1.0.png` and `Q-SUMMARY-1.3.png` show "−₹1,000", "₹0" and "+₹500" in the summary. The summary uses the monospace number font, so the minus sign looks like a short dash; the reviewer did not read the bytes. `Q-LEDGER-1.0.png` and `Q-LEDGER-1.3.png` show "Advance cut −₹1,000" on one line. `Q-LEDGER-1.3.png` shows "₹15,000/" and "month" on two lines (Z-D4, before the 10:05 edit).

**Findings of the last critic pass of the previous run, for this document:**

| Id | Finding | Result of this review |
|---|---|---|
| F-ISSUE-COMMENT | The deferral comment is not posted on issue #15. | **Still open (verified at about 10:08, read-only):** the issue has 1 comment. Merge condition 1 stays open (section 7.1). |
| F-DOC-PAYABLE-DAYS | "1 payable days" is listed as open, but the code is correct. | **Verified, the finding is correct.** `StaffPortalScreens.kt:1507` picks `staff_salary_period_day` when `payableDays == 1.0`, and `strings_staff.xml:84` reads "payable day". The item is removed from the open lists below. The older sections keep it as history. |
| F-DOC-1.8-STALE | Section 1.8 still says that Phase 8 cites the 4 deleted files. | **Fixed:** section 1.8 now says "fixed later, see section 1.9". |
| F-WHATSAPP-MINUS | `messages_whatsapp_deductions` uses an ASCII hyphen. | **Fixed in the code (verified):** `strings_messages.xml:113` now has U+2212 (bytes E2 88 92). The file was written at 09:51:52, before the 09:54 APK and the 09:55 tests. Not checked on the phone: WhatsApp was not opened. |

**Evidence review (verified by this reviewer):**

- `ls` shows 320 PNG files in `evidence/`, with 7 `Q-*.png` files (written from 09:57 to 10:00).
- The 9 files deleted for privacy are still absent: `G-F-PDF.png`, `H-PDF.png`, `C-PDF-1.3.png`, `C-PDF-sheet-1.3.png`, `V-final-payslip.png`, `v_payslip_sheet.png`, `v_branding.png`, `v_edit_company.png`, `V-A11-company-form.png`.
- None of the 7 `Q-*.png` files shows an address, a phone number, a face, a chat, a selfie, a camera preview or a map. The manager and staff homes show the "Take selfie" and "Get location" buttons only. `Q-LEDGER-1.3.png` shows the phone's location icon in the status bar only.
- **Address (fact):** every file that a review found with an address is deleted. No review since then found an address in a file on disk. The Phase 7 doc agent reports that it found no address in the 115 older files that are newer than the evidence audit (reviewed in earlier rounds, not changed since 08:03). **Limit:** no single reviewer opened all 320 files in one pass.

**Issue comment (verified at about 10:08 IST, read-only):** `gh issue view 15 --json comments` gives 1 comment. The deferral comment is not posted yet.

**Still open after this round (minor, none breaks a rule of this PR):**

- `signedInr` (`FinanceWidgets.kt:35-42`) puts no word joiner between the sign and "₹". **Guess:** a narrow line can still break between "+" and "₹" in "Bills repaid" and "Correction" on the ledger. Phone check Q saw no such break. A fix changes every caller, so it needs a separate decision.
- Z-D4: fixed in the code at 10:05 (see above), not tested and not checked on the phone.
- M-D4 (`DEFAULT_FOOTER` in code); `AttendanceRecord.toUpdateMap` keeps a cleared note; `formatInr` shows a hyphen for a negative amount.

**Phase documents (from their reports, checked with `grep` for the forbidden word and local paths in section 8):** Phase 6 has a "Cosmetic round" section. Phase 7 has section 3.11.12. Phase 8 has sections 10.9 and 11.13. Phase 8 item 39 says that Phase 9 does not have this round yet; this section closes that gap. None of the 3 doc reports records the 10:05 edit of `strings_finance.xml`.

### 1.11 Closing round, phone check X and the commits (after phone check Q)

Source: see the last row of section 1. The reviewer did not use the phone, did not run Gradle, did not change code and did not run a git command that changes state. The reviewer checked the items marked **Verified** from 12:24 to 12:35 IST. Gradle was not running at that time (0 `GradleWrapperMain` processes).

**Code changes: report against disk**

| Item | Change (from the reports) | Checked on disk |
|---|---|---|
| Z-D4 (lead edit) | The ledger header says "a day" and "a month", not "/day" and "/month". | **Verified:** `strings_finance.xml:19-20`. |
| F-WHATSAPP-MINUS (lead edit) | The deductions line of the WhatsApp message uses U+2212. | **Verified:** `strings_messages.xml:113`. |
| F5 "Disbursed" | User text says "Advance paid", "Advances paid and payroll recoveries will show up here." and "Paid out {date} • {recovery plan}". Keys, enum names and stored codes are not changed. | **Verified:** `strings_common.xml:50`, `strings_finance.xml:40`, `strings_settings-sheets.xml:165`, `ReportsAndLogsScreen.kt:230`. `grep` finds no "Disbursed" in the text of `res/values` and no "Disbursed" in a text literal in the main code. Only key names and one code comment have it. |
| R1 (review finding) | The activity log says "Paid ₹X advance to {name} (recovery starts {readable month})". | **Verified:** `SalarySaathiRepository.kt:1692` (line 1688 in `HEAD`). New log entries only. |
| F6 font text | 3 font errors and the fallback name "Custom font" moved to the new `strings_fonts.xml`. | **Verified:** 4 strings, and 4 `context.getString` calls. **Still in code:** the size error at `UserAppearancePreferences.kt:401` ("exceeds the maximum supported size of 5MB"). |
| F7 fallback labels | "Team member" and "Salary advance paid". New records only. | **Verified:** `SalarySaathiRepository.kt:98` and `:1668`. |
| F8 validator example | No change. A comment gives the reason. | **Verified:** `FormValidators.kt:499-500`. The empty-field error formats the example as money. The reviewer agrees with "no change". |
| Sign break | `signedInr` puts a word joiner (U+2060) after the sign. "₹0" has no joiner. | **Verified:** `FinanceWidgets.kt:40-41`. This closes the `signedInr` item of section 1.10. |

**Tests and build of the closing round (verified):** `closing-fix.log` (11:01:30) has 123 `PASSED` lines, 0 `FAILED` lines and "BUILD SUCCESSFUL in 4m 28s". The APK is from 11:00:27. So the closing round, with the 10:05 edit, is built and tested. This answers critic finding F1 for the tree of 11:00. No instrumented (`androidTest`) test ran.

**Source edits after that test run (verified):**

- The doc reports say that `SalarySaathiApp.kt` (11:25) and `SalarySaathiRepository.kt` (11:40) changed before the commit. Both are in commit `b280a73` (11:54).
- The result files on disk are from a later run at 12:07:47. They have 8 classes and 52 tests, with 0 failures, 0 errors and 0 skipped. This is a partial run. It does not replace the run of 123 tests.
- 5 main source files were written from 12:15 to 12:19, after that partial run: `UserAppearancePreferences.kt`, `SalarySaathiRepository.kt`, `NotificationWebhookClient.kt`, `SalarySaathiApp.kt` and `strings_shell.xml`. At 12:24 they were not committed. At 12:33 they were staged.
- **Result: no full test run and no APK covers the current tree.**

**Commits (verified, read-only):** the branch is pushed. `HEAD` is the same as `origin/ux/issue-15-product-transformation`. The issue's repository has no open pull request.

| Commit | Content | Local-only files |
|---|---|---|
| `b280a73` (11:54) | The issue #15 work: 406 files, 320 of them PNG | None |
| `fd3abc2` (12:01) | Notification work: 13 files, in `functions/` and `firestore.rules` | None |

`git ls-tree` on `HEAD` finds no `app/src/debug`, no `debugharness`, no `.omc`, no `google-services.json`, no log file, no `G-F-PDF.png` and no `H-PDF.png`. This answers critic finding F4 for these 2 commits.

**New finding P9-N1: the branch now has work that is not in the issue #15 scope.** All of these are facts from the diffs:

1. `firestore.rules` is changed. One line allows an optional `rangeAuditId` (text, at most 40 characters) on attendance. Sections 1.8 to 1.10, 2 (R10), 3.1 and 7 say that the rules are not changed. That was true then. It is not true now.
2. The app writes a **new stored field**. `SalarySaathiRepository.kt` writes `rangeAuditId` on each attendance record of a range entry. The base commit `6b4883e` does not have it. It is in `b280a73`. So the rule "no Firestore field change" is not met. No issue #15 document of Phases 1 to 8 names this field.
3. `functions/` has new notices for join requests, attendance and salary reversal, a new region and a dependency update. The commit message reports 30 functions tests with 0 failures. The reviewer did not run them.
4. The staged edits add a notification question at the first start, for every role. Finding A4 of issue #15 asked for the opposite: a question only at a moment that makes sense. The later questions stay as a second chance. Phone check: none.

**Risk of item 2:** the old rules have no list of allowed attendance fields, so they also accept a record with `rangeAuditId` (verified in `firestore.rules`). **Guess:** the app works with the old and the new rules, so the deploy order is not critical. Nobody tested this.

**Phone check X (Samsung SM-M307F):** START is **Fail**. INSTALL, X-WORDS, X-SIGN, X-FONT, X-HINT and X-SMOKE are **Not run**. The report says that the phone was locked for about 35 minutes and then disconnected. The check stopped at 60 minutes. No setting was changed, and no screenshot was saved. So **nobody has seen a closing-round change on a phone.** The last phone result is phone check Q, on the APK of 09:54. The 11:00 APK is now older than the source. Build a new APK before the next phone check.

**Evidence review (verified by this reviewer):**

- `evidence/` has 320 PNG files. The closing round added none. The 9 files that were deleted for privacy are still absent.
- **Method:** a text recognition tool (the one in Windows) read all 320 files, with 0 errors. The reviewer then searched the text for address words (for example road, street, nagar, Pune, plot, PIN code) and for numbers of 10 digits or more. **Limit:** such a tool can miss text. It cannot find a face, a map or a photo. For those, this review depends on the earlier reviews.
- **Address: none found.** The word "address" shows only in labels: "Name, address and pay rules", "Registered Address" and "Address (optional)". The reviewer opened `V-A11-epf-on.png` and `v_add_branch.png`: the address fields are empty. This is the first check of all 320 files in one pass.
- **New finding P9-N2: 9 older files show a phone number of a test person.** The numbers are test data, not real persons. But the evidence rule does not allow a phone number of a person, and the lead deleted other files for a test company number. The reviewer opened 4 of the 9 files and saw the number in each. For the other 5, the result is from the text tool.

| File | Where the number shows | Opened |
|---|---|---|
| `S-NEEDS-ACTION-review.png` | Join request | Yes |
| `S-NEEDS-ACTION-approve-manager.png` | Join request | No |
| `V-A21-dialog.png` | Join request | No |
| `V-A5-join-dialog-home.png` | Join request | Yes |
| `V-A5-after-later-rotation.png` | Join request | No |
| `V-A5-state.png` (no phase document from 1 to 8 names it) | Join request | No |
| `V-B2-daily-hint.png` | Add staff form | Yes |
| `V-B2-no-pay-type.png` | Add staff form | No |
| `V-DISCARD-d.png` | Edit staff form | Yes |

- All 9 files are in the pushed commit `b280a73`. A new commit can remove them from the branch, but not from the history. **Reviewer opinion:** a history rewrite is not necessary, because the numbers are test data.
- `C-VALID-1.0.png`, `G-F-OTERR.png` and `H-TEXT.png` show only the format example "+91 9876543210" of the app (text tool; the Phase 7 doc agent opened them). No other file has a phone number that the tool found.

**Issue comment (verified at about 12:27 IST, read-only):** the issue has 2 comments. The tester posted the second one on 15 Dec 2026 at 11:57 IST. It has D1, D2, the cleared-field question, the camera and location deferral with the N6 cause, 5 design decisions and a test list. It asks the maintainer for answers. **There is no answer yet.** Three points in it need an update:

- It says that the ledger header still reads "₹15,000/month". The code is fixed.
- It does not name `rangeAuditId`, the `firestore.rules` change or the notification work.
- It says that the work is in a PR. No PR is open in the issue's repository now.

**Critic findings of the previous run**

| Id | Finding | Result of this review |
|---|---|---|
| F1 | No test run on the tree with the 10:05 edit | **Done for the 11:00 tree** (123 of 123). **Open again** for the current tree (condition 4). |
| F2 | Phases 6, 7 and 8 do not record Z-D4 | **Done** (verified with `grep` in all 3 documents). |
| F3 | The issue comment is not posted | **Done.** The maintainer's answer is open (condition 1). |
| F4 | Local files must not go into the commit | **Done** for the 2 commits (condition 2). |
| F5 | "Disbursed" in user text | **Fixed** with R1. Not seen on a phone. |
| F6 | Font text in code | **Fixed in part.** The 5 MB error is still in code. |
| F7 | Fallback labels in the repository | **Fixed in part.** Two texts are changed. "Head office", "Owner bulk entry", "Manual advance repayment" and "Manual adjustment" stay in code, because the app saves them as data. They are plain English. |
| F8 | Example numbers in the validator | **No change needed.** They stay in code as plain digits. |

**Small conflicts in the other documents (not changed here):** Phase 7, section 3.11.13, says that F3 is open, but the comment is posted. Phase 6 gives the "Paid out" line as "{date} • {amount}", but the second value is the recovery plan. Phase 8 has the correct text for both.

## 2. Does the change meet the rules of the issue?

| # | Rule of the issue | Result | Evidence |
|---|---|---|---|
| R1 | Investigate before redesign (Phase 1) | **Met in part** | `phase-1-baseline.md` maps screens, journeys J1–J17, states and the baseline tests (68 tests). The baseline walk with screenshots (`docs/issue-15/before/`) was not done. |
| R2 | Do not invent research, tests or user feedback | **Met** | Now (12:35): the closing round has 123 tests, 0 failures (`closing-fix.log`, 11:01). Later source edits have no full test run (section 1.11). At 10:08: the 24 XML files of 09:55:28 sum to 123 tests, 0 failures, 0 errors, 0 skipped (verified). One text-only edit of 10:05 (`strings_finance.xml`, Z-D4) is newer than the tests and has no test run (section 1.10). At 09:43: the 24 XML files sum to 123 tests, 0 failures, 0 errors, 0 skipped (verified). No file in `app/src` is newer (section 1.9). At 09:00: the 22 XML files of 08:39:27 sum to 116 tests, 0 failures, 0 errors, 0 skipped (verified). No file in `app/src` is newer (section 1.8). At 08:16: the 21 XML files of 07:52:09 sum to 112 tests, 0 failures, 0 errors, 0 skipped (verified). The 9 files changed after 08:11 have no test result yet (section 1.7). At 07:13: the 20 XML files of 06:59:36 sum to 109 tests, 0 failures, 0 errors (verified). At 06:42: the 20 XML files of 06:04:59 sum to 106 tests, 0 failures, 0 errors, 0 skipped (verified). After the fix round: 103. At 00:33: 19 files, 96 tests. Phase 8 says that no user test, no TalkBack pass and no performance measure was done. Each "Not run" row is marked as such. |
| R3 | Keep verified facts apart from guesses | **Met** | Phase 8, section 12 lists each guess, its basis and how to prove it. The N6 mechanism is marked as a guess. |
| R4 | Keep existing features and testTags | **Met** | All 189 testTag names of `HEAD` exist now. 187 are literals. 2 (`join_company_button`, `register_first_company_button`) are passed as `buttonTag` (`DashboardScreen.kt:867, 878`). The tree now has 241 distinct literal tags. |
| R5 | Implement, do not only recommend | **Met** | 44 changed files (3,962 lines added, 2,322 removed) and 21 new files outside `docs/` (verified). |
| R6 | Validate on a real app (Phase 7) | **Met in part** | Oppo phone at 360 dp, 4 rounds. Samsung phone: Field Ink theme, V-BAR and V-T1 at 130 % ran, their defects were fixed, and the recheck passed (section 1.3). TalkBack, layout bounds, form rotation, offline per form, other screen sizes and performance were not checked. TH-130 was not run as a separate check. **Update (06:42):** phone check G passed 14 of 16 checks on the current code, including Add staff Cancel, the config change, the PDF, Adjust with a ₹3,000 limit and N43. G-R13-OWNER failed (staff card, G-D1). **Update (07:13):** phone check H passed 7 of 7 checks on the 06:56 APK, including the staff card at 130 % (G-D1 closed). **Update (08:16):** phone check M passed 7 of 7 checks on the 07:51 APK (section 1.7). The edits made after 08:11 are not checked on the phone. **Update (09:05):** phone check Z passed 7 of 7 checks on the 08:37 APK, which holds those edits (section 1.8). **Update (09:50):** phone check K passed 3 of 3 checks on the 09:21 APK, which holds every edit (section 1.9). **Update (10:10):** phone check Q passed 3 of 3 checks on the 09:54 APK (section 1.10). The Z-D4 text edit of 10:05 is not checked on the phone. **Update (12:35):** phone check X did not run (phone locked, then disconnected). No closing-round change is checked on the phone (section 1.11). |
| R7 | Accessibility from the start | **Met in part** | Roles (`Role.Button`, `selectable`, `toggleable`), 48 dp chips, rows and buttons, contrast tokens with unit tests. Bar label: test at 1.0, 1.3 and 1.5, and phone Pass at 1.0 and 1.3. On-screen contrast: lowest 9.28 (Field Ink). No TalkBack pass. N41 is fixed and passed on the phone (section 1.4). N43 is fixed and passed on the phone (G-F-MGRCARD, section 1.5). ~~G-D1~~ fixed and passed on the phone (H-STAFFCARD, section 1.6). The calendar now speaks "Weekly off" or "Holiday" (G-D2). **Update (08:16):** the text size chips wrap at 130 % (M-CHIP); off days have an "Off" text mark, not only a colour (M-CAL); the spoken labels are in lower case. Open: a mixed-status day speaks only one status (M-D2, a fix is in progress and not built). **Update (09:05):** M-D2 is fixed. A mixed day now speaks each status with its count (Z-CAL Pass, from a UI dump). TalkBack itself was not used. |
| R8 | Fix remaining high-priority issues (Phase 9) | **Not met in full** | N6 (P0 for staff) is not fixed. The tester moved it to the next PR. The maintainer has not agreed to this on the issue. |
| R9 | Do not add needless dependencies | **Met** | `app/build.gradle.kts` is not changed (verified). |
| R10 | Keep API and backend compatibility | **Met in most parts** (12:35) | `firestore.rules`, `AndroidManifest.xml`, `app/build.gradle.kts` and `res/values/strings.xml` are not changed (verified with `git diff --quiet`). `app/src/debug` is local-only and outside the change set (section 3.8). No stored field is added or renamed. Enum names (the stored codes) are not changed. **Update (09:50):** an edit now deletes a cleared optional company or staff field, where before the old value stayed (section 1.9). No field name or type changes. The maintainer must accept this write change (section 7.1). **Update (12:35): the first part of this row is out of date.** `firestore.rules` has one new optional field check, and the app now writes a new field `rangeAuditId` on range attendance. `functions/` is also changed (P9-N1, section 1.11). The manifest and `app/build.gradle.kts` are still not changed (verified). |
| R11 | Plain English UI text in resources (maintainer scope, D2) | **Met in most parts** | After the close-out round: 12 `strings_*.xml` files, English only (section 3.4). The ViewModel messages, the validator and error text, the PDF labels and the theme and font names are now in resources (section 1.4). "OT", "Adv" and "&" are gone, except the deferred "selfie & GPS". Still in code: the camera and location text (deferred), the `AppErrorHandler` operation labels from callers, the "OT" text in the audit log (`SalarySaathiRepository.kt:1129`), and model enum labels inside some messages and the PDF. **Update (06:42):** C-VALID passed on the phone (G-F-OTERR). The text size names, the WhatsApp message and share titles are now in resources. "Staff" replaces "employee" in the user text that the review found. About 17 repository error messages are plain English but stay in Kotlin, not in resources. "cloud ledger" is still in two strings (G-D5). **Update (07:13):** the error strings use plain words, and money in validator errors goes through `formatInr` (section 1.6). "Private cloud ledger" (`strings_home.xml:244`) and the PDF heading "Employee details" are still open. **Update (08:16):** both are fixed (M-TEXT, M-PDF). The branding labels and the logo and length errors (F4) and the last staff message (F3) are now in resources (section 1.7). Left in code: `DocumentBranding.DEFAULT_FOOTER` (M-D4), the camera and location text (deferred), and the items above. **Update (12:35):** "Disbursed" is gone from user text, and 4 font texts are in resources. The 5 MB font error is still in code (section 1.11). |

### 2.1 Phase 9 review questions (short answers)

| Question | Answer |
|---|---|
| Can a first-time user see the purpose and the next action? | Yes, for the owner: Welcome screen with two equal choices, then a 3-row checklist (S-WELCOME, S-CHECKLIST Pass on the Oppo phone). |
| Is navigation predictable? | Yes. One bottom-bar pattern for each role; Settings holds account items (S-SETTINGS, S-BARS-* Pass). |
| Does the app give feedback, and can users recover? | Mostly. Forms stay open until the server answers. Sign-out checks unsent writes. Expense Approve now asks to confirm (N41, C-N41 Pass). Add staff now asks before it discards typed data, and keeps the data on a font scale change (G-F-OTERR, G-F-ROTATE Pass). |
| User with a slow connection | Attendance is queued offline (V-N1 Pass). Other forms were not tested offline. The offline banner was not seen. |
| User on a small phone or with large text | 360 dp at 100 % Pass on the Oppo phone. 130 % on the Samsung phone at 360 dp: 6 defects found, fixed and rechecked (Pass). N43 is fixed (G-F-MGRCARD Pass). Bar label Pass at 1.0 and 1.3. ~~G-D1~~ fixed: the staff card shows the rate and "Advance ₹3,000" in full at 130 % (H-STAFFCARD Pass). |
| User with accessibility needs | Roles and contrast are in the code. TalkBack was not used. |
| Staff user | The selfie and the bill photo can be lost (N6). Deferred. Today, Requests and History read correctly at 130 % (G-R13-STAFF Pass). ~~G-D2~~ fixed: the History calendar shows a weekly off in its own neutral tone and reads it as "Weekly off" (H-CAL Pass). |

## 3. Risk review

### 3.1 Data safety (Firestore writes and rules)

| Item | Risk | Evidence | Action |
|---|---|---|---|
| `firestore.rules` | Low. **Changed in `fd3abc2` (12:01):** one new check for the optional `rangeAuditId` on attendance. It was not changed before that commit. | Diff of `fd3abc2` (verified) | Maintainer decision (section 7.1, condition 5) |
| New stored field `rangeAuditId` (P9-N1) | Low for data safety. It is optional, and it is the id of the activity log entry. The old rules have no list of allowed fields. **Guess:** older app versions ignore it. Not tested. | `SalarySaathiRepository.kt` in `b280a73`; not in `6b4883e` (verified) | Maintainer decision (section 7.1, condition 5) |
| `cancelJoinRequest` (new) | Low. One batch deletes the join request and the pending membership. If the owner approves at the same time, the whole batch fails. No half state. | Repository diff; S-JOIN-WAIT Pass | Accept |
| `recordAttendance` offline fallback (N1) | Medium, documented. A record that is on the server but not in the cache is treated as new. The queued `set()` can be refused at sync, and the write is lost with no message. | `shortcut:` comment in `SalarySaathiRepository.kt`; V-N1 Pass | Accept for #15. Watch error logs. |
| Sign-out wait (A19) | Low. Waits up to 3 s, then warns. It does not drop data. | `pendingWritesSent(timeoutMs = 3_000L)` in the ViewModel; V-A19 Pass | Accept |
| Enum labels (`EnumLabels.kt`) | Low. Only screen text. The stored value is the enum `name`. The model `label` stays for PDF, WhatsApp and logs (comment in `EnumLabels.kt`). | 13 files call `displayLabel()` | Accept. Phone: L-ENUM Pass (check B). |
| Manager review window (C6) | Low. `MANAGER_REVIEW_WINDOW_MS` mirrors the 24 h rule in `firestore.rules`. If the rule changes, the two can differ. | ViewModel diff; `ManagerReviewWindowTest` | Accept |
| Expense "Deduct" for staff (C2) | Low. Only the UI blocks it. The rules do not check the settlement type. | Phase 6, Batch 1 | Rule check in a later change |
| Expense Approve (N41) | Low now. Approve opens a confirm dialog. A deduction expense has its own message. The write path did not change. | `AdvancesExpensesScreen.kt:725, 791, 809-821` (verified); C-N41 Pass | Done |
| Text lookup without a passed Context (close-out round) | Low to medium. The ViewModel reads text through `FirebaseApp`; the validators read it through the hidden `ActivityThread.currentApplication()` by reflection. **Guess:** a future Android version can block the hidden method; then the validator text is empty. Validation results do not change. | `FormValidators.kt:14-17` (`shortcut:` comment), `SalarySaathiViewModel.kt:88, 91` | Accept for #15. Replace with a passed Context or `@StringRes` in a later change. |
| WhatsApp message text (last text round) | Low. `buildPayslipMessage` reads text through a default `FirebaseApp` context (agent report, `shortcut:` comment). **Guess:** it throws in a test that has no `FirebaseApp`. No test calls it (agent report). | `WhatsAppDeliveryHelper.kt` (not read by the reviewer) | Accept for #15 |
| Cleared optional fields (Z-D1 fix, section 1.9) | Low for data safety. A blank optional company or staff field in an update now writes `FieldValue.delete()`. Only `update()` calls use the maps (verified). The Edit staff form starts from the saved record, so hidden fields are kept. **Guess:** an older app version reads a missing field as empty. Not tested with an older app. | `SalarySaathiModels.kt:166, 333-336, 446-466`; `CompanyUpdateMapTest`; C-CLEAR Pass | Maintainer decision: it changes how a stored value is written (section 7.1) |
| Repository error text (last text round) | Low. Only the message text changed. The `require` condition for a slip that is not PENDING is the same. | `SalarySaathiRepository.kt:2197-2203` (verified) | Accept |

### 3.2 Offline behaviour

- A new attendance mark is queued offline and reaches the server after reconnect (V-N1 Pass).
- Forms that wait for the server stay open and show "Saving...". Only attendance was tested offline. V-T5 was not run.
- The offline banner was not seen, because the phone network stays on in this setup.
- `workspaceState` uses the same sharing as at `HEAD` (`SalarySaathiViewModel.kt:536` and `:550`). This is the N6 cause (section 4).

### 3.3 Permissions

- `AndroidManifest.xml` is not changed. No new permission.
- The notification question now comes after the first staff request or when a reviewer has waiting items. S-NOTIF-PROMPT was not run (the permission was already given). **Update (12:35):** staged edits add a question at the first start for every role. This changes the A4 result. It has no phone check (section 1.11).
- Camera and location: deferred to the next PR. On the Oppo phone `pm revoke` was blocked. Nobody checked this on the Samsung phone.

### 3.4 Strings migration

| Item | Result |
|---|---|
| Entry count | **Verified now:** 9 files, 1,043 strings, 24 plurals, 2 string-arrays = 1,069 entries. Per file (strings + plurals + arrays): common 73; components 44 + 2 arrays; finance 112; home 195 + 6; payroll 128 + 6; people 127 + 11; settings-sheets 160; shell 99; staff 105 + 1. |
| Duplicate names across the files | **None** (verified). |
| `strings.xml` | Not changed. `splash_tagline` ("Smart Payroll &amp; Staff Ledger") is not used by any code or XML (verified). |
| Plural rule | `payableDaysLabel` follows the English rule only and has a `shortcut:` comment. Some ViewModel messages build the plural in code ("employee" or "employees"). Both are correct for English only. |
| Text still in code | Camera and location literals (on purpose), the theme enum text (protected), the ViewModel messages, and the fallback email `member@salarysaathi.app` (`SalarySaathiApp.kt:319`). |
| **Update after the close-out round** | 12 `strings_*.xml` files now. New: `strings_messages.xml`, `strings_validation.xml`, `strings_payslip.xml` (verified on disk). The Phase 6 and Phase 8 doc agents report 1,340 entries (1,307 strings, 31 plurals, 2 string-arrays) from an XML parse. The reviewer did not count them again. `strings.xml` changed: `splash_tagline` is removed (verified). The ViewModel and validator text is now in resources. The theme enum text stays in the enum, but the screen no longer shows it (C-THEMES). `strings_validation.xml` and `strings_payslip.xml` changed again after the last build (section 1.4). |
| **Update after the last text round (06:42)** | The Phase 8 doc agent reports 1,363 entries (1,330 strings, 31 plurals, 2 string-arrays) from an XML parse. The reviewer did not count them again. The 06:04 build covers all string files (no newer file, verified). |
| **Update after the closing round (12:35)** | 13 `strings_*.xml` files (verified). New: `strings_fonts.xml`, 4 strings. Text that stays in code: the 5 MB font error; the labels that the repository saves as data ("Team member", "Head office", "Owner bulk entry", "Salary advance paid", "Manual advance repayment", "Manual adjustment"); the activity log sentences; and the validator examples "650" and "18000". |

### 3.5 Accessibility

| Item | Result |
|---|---|
| TalkBack | **Not run.** |
| Text at 130 % | **Ran on the Samsung phone (check B), then rechecked.** V-T1-OWNER and V-T1-MANAGER failed first (word break in "Save 7 entries", cut date fields, Payroll title touching the pill, and others). All were fixed and passed the recheck. V-T1-STAFF Pass. ~~N43~~ fixed (G-F-MGRCARD Pass). **Update (06:42), phone check G at 130 %:** owner Home, Attendance, Finance and Payroll, manager Approvals and the 3 staff screens pass. ~~G-D1~~, the owner Staff list card: **fixed** and passed at 130 % (H-STAFFCARD, section 1.6). Not seen at 130 %: the Adjust dialog. |
| Bottom-bar label | Oppo phone before the fix: 100 % Pass, 130 % Fail ("Attenda..."). Fix: fixed 8 dp lower limit (`SalarySaathiApp.kt:200`) and the real slot width (`navBarLabelSlot`, line 179). `BottomBarLabelFitTest` passes at 1.0, 1.3 and 1.5. **Phone (Samsung): Pass** at 1.0 and 1.3, "Attendance" in full. The labels look the same size at both scales. **Guess:** the 8 dp lower limit and the slot width cap the label size. |
| N41 | **Fixed and retested.** Before: the pill, Reject and Approve were in one row, and "Approve" broke into 3 lines on the Oppo phone at 100 % (`v_expenses.png`). Now: the pill is on its own row and the buttons are on a row below it (`AdvancesExpensesScreen.kt:766-797`, verified). C-N41 Pass at 1.0 and 1.3 on the Samsung phone at 360 dp. |
| Touch targets | Many buttons have `heightIn(min = 48.dp)` (for example `DashboardScreen.kt:491`, the expense buttons). The gallery button (camera code) is deferred. Not measured with layout bounds. |
| Contrast | Token and Field Ink pairs are unit-tested (`ContrastTest`, `FieldInkThemeTest`). **On screen (TH-CONTRAST): Pass** in Field Ink on Payroll, Staff and Home. Lowest ratio 9.28. Other themes were not measured on screen. |

### 3.6 Field Ink default and the system bar icons

| Item | Result |
|---|---|
| Default and fallback | `FIELD_INK` is first (`UserAppearancePreferences.kt:30`), the default (line 159, 316) and the fallback for an unknown id (lines 202-205). Users with a saved theme keep it. No migration. Verified. |
| Light only | Field Ink stays light on a dark phone. System Auto still follows the phone. `FieldInkThemeTest` and `ThemeSystemModeTest` pass. **Phone: TH-DEFAULT Pass** (phone dark, app light, choice kept after restart). System Auto followed the dark phone (TH-SWITCH). |
| System bar icons | `SideEffect` in `Theme.kt:395-399` sets `isAppearanceLightStatusBars` and `isAppearanceLightNavigationBars` from the app theme. `FollowAppThemeNightMode` (`AppNightMode.kt:19-26`) sets the night bits from the background luminance (N42). **Phone:** TH-SHEET and TH-SCREENS Pass. TH-SWITCH Fail: a sheet that stays open kept its old icon style after a light/dark change (ratios 1.14 and 1.00). Fix: a `SideEffect` in `AppearanceSettingsSheet.kt` sets the icons on the dialog window. **Recheck: Pass** (ratios 10.12 and 15.29). |
| `values-night` | Not in the tree and never in `HEAD` (verified). **Known effect:** a user with a dark theme can see a short light frame at start-up. Cold start with a dark app theme was not checked on a phone. |
| Risk | Low for data. Low to medium for looks. The phone checks cover Field Ink, Quiet Paper, Midnight Graphite and System Auto. Not checked: High Contrast and other themes on the phone, and other sheets that stay open during a theme change. **Guess:** only the Appearance sheet can change the theme while a sheet is open, so other sheets are not affected. |

### 3.7 Performance and stability

- Not measured after the change. The cold start baseline (1,247 ms median, from #13) was not measured again.
- The Compose splash is off. The time gain is a guess.
- The bar-label measure runs in a `remember` block. **Guess:** the cost is small.
- Builds on this PC are slow and short of memory. The polish round test run first hit the 2-minute timeout. This is a PC limit, not an app crash.

### 3.8 Files that must not be committed

- `app/src/debug/` and `app/src/test/java/com/example/debugharness/` (local test harness). **Verified:** git tracks no file in them (`git ls-files` is empty), and only the local `.git/info/exclude` hides them (lines 52 and 53). They are not in `.gitignore`. So git cannot show if they changed, and "not changed" cannot be verified with git. They are local-only, excluded, and must not be committed. In another clone, nothing hides them. Do not use `git add -f` on them.
- `docs/issue-15/.omc/` and `docs/issue-15/evidence/.omc/` (local tool state). Git ignores them now only through the local exclude file (`.git/info/exclude:51`). Check the staged list before `git add docs/issue-15`.
- **New at 06:42 (verified):** `.omc/` folders inside `app/src/main` (for example `app/src/main/.omc/`, `app/src/main/java/com/example/.omc/`, `.../ui/screens/.omc/`, `.../ui/viewmodel/.omc/`). They are local tool state. Git ignores them only through `.git/info/exclude:51` (`**/.omc/`). Two of them hold the forbidden word (section 8). Delete them before the commit, or check the staged list.
- `firebase-debug.log` and `firestore-debug.log` in the project root. `.gitignore:19` (`*-debug.log`) ignores them (verified).
- The JVM crash logs and `page.html` are gone (verified). `.gitignore:27-28` now ignores new crash logs.

- **Update (12:35):** the 2 commits of the branch hold none of these files (verified with `git ls-tree` on `HEAD`). Check the staged list again before each new commit, because only the local exclude file hides them.

## 4. Check of claims in Phases 6 to 8

The reviewer checked 37 claims from 00:17 to 00:22 IST. Results: **Supported**, **Partly supported**, **Out of date** (true when written, not true now), **Not supported**, **Cannot check**.

| # | Document | Claim | Result | What the reviewer found |
|---|---|---|---|---|
| 1 | P6, P8 §2 | 96 tests in 19 classes, 0 failures, 0 errors, 0 skipped | Supported | 19 XML files of 00:20:47 sum to 96 / 0 / 0 / 0. Source: 96 `@Test` in 19 classes. |
| 2 | P8 §1.3 | `polish-fix.log`: BUILD SUCCESSFUL in 1 m 32 s | Supported | Last lines of the log |
| 3 | P8 §2 | `leftovers-integrate.log`: BUILD SUCCESSFUL in 2 m 25 s | Supported | Log line |
| 4 | P8 §2, task facts | The APK of 23:44 (later 00:03) matches the code | Out of date | APK is now 00:19:03 from `leftovers-fix.log` (BUILD SUCCESSFUL in 4 m 4 s). No source is newer. The Samsung phone has the 23:44 APK. |
| 5 | P6 open question | `SalarySaathiViewModel.kt` changed at 00:07 | Out of date | It changed again at 00:16:34. The diff has text, C6, A19, `cancelJoinRequest` and a range-preview reset. The N6 lines keep the `HEAD` pattern. |
| 6 | P8 §8 | 44 changed files, 3,943 added, 2,311 removed | Partly supported | 44 files is correct. Now 3,962 added, 2,322 removed. |
| 7 | P8 §8 | 21 new files | Supported | `git ls-files --others` outside `docs/`: 21 |
| 8 | P8 §8 | `build.gradle.kts`, `app/src/debug`, `firestore.rules`, `strings.xml` not changed | Partly supported | `git diff --quiet` is true for `build.gradle.kts`, `firestore.rules`, `strings.xml` and `AndroidManifest.xml`. For `app/src/debug` the check proves nothing: git tracks no file there, and `.git/info/exclude:52` hides the folder. Git cannot see a change in a hidden folder. See section 3.8. |
| 9 | P6 A20, P8 §8 | `res/values-night/` is removed and was never in `HEAD` | Supported | Not in the tree; `git ls-tree HEAD` has none |
| 10 | P8 §4 D2 | 965 entries in 8 files, plus `strings_common.xml` | Out of date | Now 1,069 entries in 9 files (section 3.4). Other files grew after that count. |
| 11 | P8 §7 | 22 `common_tour_*` and 51 `common_enum_*` entries | Supported | `grep -c` |
| 12 | P6, P8 §11.3 | Bar lower limit is a fixed 8 dp | Supported | `SalarySaathiApp.kt:200` (`8.dp.toSp()`) |
| 13 | P8 §7 | `navBarLabelSlot` 179, `rememberNavBarLabelStyle` 187, `AppBottomBar` 214, wrapper 306, bar call 728 | Supported | Exact lines |
| 14 | P8 §7 | Night when the background luminance is 0.5 or less | Supported | `AppNightMode.kt:19` (`> 0.5f` is light) |
| 15 | P6, P8 §11.4 | `SideEffect` sets the bar icons from the app theme | Supported | `Theme.kt:395-399` |
| 16 | P8 §11.4 | Field Ink at lines 30, 159, 202-205, 316 | Supported | Exact lines |
| 17 | P8 §11.3 | "Extra large" at `UserAppearancePreferences.kt:150` | Supported | Exact line |
| 18 | P8 §5.4 A3 | Tour fields are `@StringRes`; read at lines 170, 179, 189 | Supported | Lines 52-54 and 170, 179, 189 |
| 19 | P8 §11.3 | `payroll_approve_all` plural at `strings_payroll.xml:56-59`, used at `PayrollScreen.kt:479` | Partly supported | XML exact. Use is at line 480. |
| 20 | P8 §5.3 A18 | "Staff paid" counts PAID at `ReportsAndLogsScreen.kt:169`; Total earned and Net pay add all records | Supported | Line 170 (one line off); sums at 171 and 175 |
| 21 | P6 | Payslip header says "Phone:" | Supported | `DocumentBranding.kt:73` |
| 22 | P8 §11.3 | `strings_settings-sheets.xml:51, 120-122, 126` | Supported | Field Ink in the delete message; lower case after a colon; "attendance and WhatsApp" |
| 23 | P8 §13.2 #6 | "OT" and "&" at `strings_people.xml` 57, 86, 118, 122, 123 | Supported | Exact lines |
| 24 | P8 §13.2 #8 | "&" at `strings_home.xml:236-237` | Supported | Exact lines |
| 25 | P6, P7 N35, P8 §13.2 #7 | Plan prices "₹0/mo", "₹199/mo", "₹499/mo" are still open | Out of date | `SalarySaathiModels.kt:21-23` now say "₹0 a month", "₹199 a month", "₹499 a month" |
| 26 | P8 §13.2 #7 | Theme enum text "System Auto", "High Contrast", "WCAG AAA…", "&" | Supported | `UserAppearancePreferences.kt:31, 34, 35, 37, 100` |
| 27 | P6 | `splash_tagline` is not used | Supported | No reference outside its definition |
| 28 | P8 §5.6, §12 | N6 lines `SalarySaathiViewModel.kt:535, 549`; `SalarySaathiApp.kt:408` is `is UiState.Loading ->` | Out of date | Now lines 536 and 550; the Loading branch is at line 488. Line 408 is other code. |
| 29 | P8 §13.3 #16 | `notificationsState` has the same pattern at 1238 and 1249 | Partly supported | Same pattern, now at 1240 and 1251 |
| 30 | P8 §13.3 #19 | Gallery button at `StaffPortalScreens.kt:845` | Out of date | Now line 852 |
| 31 | P8 §12 | `pendingCameraUriString` uses `remember` at `AdvancesExpensesScreen.kt:1073` | Partly supported | Same code, now line 1074 |
| 32 | P8 §1.2 | Home button `heightIn(min = 48.dp)` at `DashboardScreen.kt:491` | Supported | Exact line |
| 33 | P6, P8 §11.2 | No testTag removed | Supported | Section 2, R4 |
| 34 | P6, P8 top | "This PR does not change the camera or location code or text" | Partly supported | True for the late rounds. Against `HEAD`, `StaffPortalScreens.kt` has 124 changed lines with camera, selfie, location or bill words, including `selfieToProcess` with `rememberSaveable`. The ViewModel toast "Attendance submitted with Selfie, GPS & Time…" is now "Attendance sent for approval". |
| 35 | P7 §5.1, P8 §13 | Crash logs, `page.html` and the temporary copy of `V-B5-dialog-filled.png` are gone | Supported | Not on disk |
| 36 | P7, P8 §11.4 | 9 `theme-before-*.png` and 6 `theme-after-*.png`; 202 PNGs | Out of date | True at 00:22. At 00:35, `ls` shows 204 PNGs and 8 `theme-after-*.png`: 2 new files were written at 00:34 and 00:35, while this update ran. This reviewer did not open them or find which run wrote them. |
| 37 | P7 §4 N41 | Expense Approve label wraps; no confirm step; open | Supported | `AdvancesExpensesScreen.kt:764-794`: pill and two buttons in one row; `onApprove` acts at once |

Summary: 24 supported, 6 partly supported (#6, #8, #19, #29, #31, #34), 7 out of date (#4, #5, #10, #25, #28, #30, #36), 0 not supported, 0 cannot check. Total: 37. No claim invents a result. Every out-of-date claim comes from edits made after the document was written. The line-number drift is small, but Phase 8 must not quote the old N6 lines as exact.

**Note after the fix round:** claims #1 and #36 are now out of date too. Tests: 103 in 20 files. Evidence: 240 PNG files. The fix round changed `AppearanceSettingsSheet.kt`, `DashboardScreen.kt`, `BulkAttendanceRangeSheet.kt`, `EmployeesScreen.kt`, `DateTimePickers.kt`, `EmployeeLedgerScreen.kt`, `ReportsAndLogsScreen.kt`, `PayrollScreen.kt`, `StaffPortalScreens.kt`, `SalarySlipSheet.kt`, `PayslipPdfGenerator.kt`, `RazorpayBillingSheet.kt`, `PayrollEngine.kt` and the string files (as the fix report gives them). So line numbers quoted in this section for these files can be out of date. The reviewer did not check the 37 claims again.

## 5. Deferred work and maintainer decisions

### 5.1 Deferred to the next PR (camera and location)

The tester moved all camera and location work to the next PR. The reviewer agrees that these items are not failures of the late rounds. But the maintainer must agree, because N6 blocks a P0 staff task.

| Item | What it is | Status |
|---|---|---|
| **N6** | The selfie and the staff bill photo are lost when the camera stays open for more than 5 s. The typed note is lost, and the Claim expense sheet closes. | V-N6 Fail in rounds 1, 2 and 3 (Oppo phone). Not changed. |
| C4, B11, C6, C7, C11 | Phone checks that need a sent check-in. A check-in needs a location. C7 (manager rejects a check-in in flight mode) also needs flight mode, which the test phone does not allow. | Not run. C6 has 3 unit tests. |
| Bill photo flow, C20 | Owner "Take bill photo" and staff "Snap bill". Same camera path as N6. | Not run |
| Camera and location text | 8 literals stay in code (for example `StaffPortalScreens.kt:852`). Also the bill photo description "Expense bill receipt" in `AdvancesExpensesScreen.kt` (close-out report), and "selfie &amp; GPS" in `strings_home.xml:236`. | Move to resources in the next PR |
| Gallery button size | No 48 dp minimum (`StaffPortalScreens.kt:852`) | Next PR |
| Owner bill camera state | `remember`, not `rememberSaveable` (`AdvancesExpensesScreen.kt:1074`). **Guess:** activity recreation can lose the photo. | Next PR |
| Camera permission | Must be revoked by hand before the camera checks. Not yet tried on the Samsung phone. | Next PR |

**N6 root cause (verified in code; the mechanism is a guess):**

1. `workspaceState` uses `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)` (`SalarySaathiViewModel.kt:550-551`). Its upstream has `.onStart { emit(UiState.Loading) }` (line 536).
2. While the camera app is in front, the app stops collecting. After 5 s, the upstream stops.
3. When the app comes back, the upstream starts again and emits `UiState.Loading`.
4. `SalarySaathiApp.kt:488` (`is UiState.Loading ->`) replaces the Success tree. This removes the staff screen, every `rememberSaveable` value under it and the camera launchers. The camera result has no receiver.

Verified facts (Oppo phone): a capture under 5 s attaches; captures of 8 to 12 s fail; the photo file is written; there is no process restart. Not verified: nobody saw the Loading state in a log. **Guess:** N6 is older than this PR, because the same lines exist at `HEAD` (514, 528).

**Proposed fix (next PR):**

1. In `SalarySaathiViewModel.kt`, do not emit Loading when the last value is a Success value. Keep the last Success until new data comes. Or keep sharing for longer than a camera session (for example `WhileSubscribed(5 * 60_000L)`), or both.
2. Apply the same change to `notificationsState` (lines 1240 and 1251).
3. Clear any kept state on sign-out, so a new account never sees the old workspace.
4. Add a unit test with a fake flow: stop collecting for more than 5 s, start again, and check that no Loading comes after a Success.
5. On the Samsung phone: repeat V-N6 with captures of 10 s and 60 s, for the selfie and for "Snap bill". The photo and the typed note must stay. Then run C4, B11, C6, C7, C11 and C20 with location on.

### 5.2 Decisions for the maintainer

| # | Item | Status | What the maintainer must decide |
|---|---|---|---|
| D1 | Phone number + OTP sign-in | Out of #15 (scope decision). Google sign-in is the only path. Asked on the issue on 15 Dec, 11:57 IST. No answer yet. | Staff without a Google account cannot join. Record on the issue: a later issue, or no. |
| D2 | Hindi or other translation | Out of #15. English only. No `values-hi` folder. Recorded on the issue on 15 Dec, 11:57 IST. | Record on the issue. A translation also needs the English-only plural code fixed (section 3.4). |
| — | Camera and location deferral, with N6 open | Decided by the tester | Accept a PR that leaves N6 (P0 for staff) open, or ask for the fix in this PR. |
| — | Camera and location changes already in the diff (claim #34) | Built; some tested (C4 form, N5) | Accept them here, or move them out with the rest of the camera work. |
| — | Field Ink is the default and stays light on a dark phone; bar icons follow the app theme; short light start-up frame for dark-theme users | Built, unit-tested and checked on the Samsung phone (TH-DEFAULT, TH-SHEET, TH-SCREENS, TH-CONTRAST Pass; TH-SWITCH Pass after the fix). The start-up frame was not checked. | Accept the design change. |
| — | Staff lose three choices (C2, C3, C4) | Done | Accept |
| — | Staff advance is always "full amount from next payroll" | Done | Accept, or add a choice to the approval dialog |
| — | The automatic join dialog is removed | Done (S-NEEDS-ACTION Pass) | Accept |
| — | Settings screen holds sign-out, company, appearance; Reports opens from Payroll | Done (S-SETTINGS, S-REPORTS Pass) | Accept |
| — | Expense Approve with no confirm step (N41) | **Done.** Confirm step added; deduction expenses have their own message (section 1.4). C-N41 Pass. | No decision needed |
| — | Reports: "Staff paid" counts paid records, but Total earned and Net pay add all records | Open. The fix round added a "Correction from last month" row, so the summary now adds up for the test data (recheck). A negative net that is carried forward can still make the rows differ (fix report). | One rule, or accept |
| — | Old stored text ("Head Office", old payroll notes) | Payroll notes: fixed at display time (`PayrollEngine.readableExplanation`); the stored data does not change. Phone Pass on owner Payroll and manager Approvals. Slip sheet and PDF not seen. "Head Office": not checked in this update. | Accept display mapping, or recalculate drafts |
| — | B6 (net pay preview in Adjust; error above the maximum recovery) | **Done.** Built and unit-tested (06:04 run, 106 of 106). C-B6 Pass with a ₹0 limit. G-F-ADJUST Pass with a ₹3,000 limit: the error, the new net pay with the over-limit recovery (C-D6) and the disabled Apply. | Accept. No decision needed. |
| — | Staff card text wrap at 130 % (G-D1) | **Done.** `FlowRow` in `EmployeesScreen.kt`, built and tested (109 of 109), H-STAFFCARD Pass (section 1.6). | No decision needed |
| — | Notification work, the `firestore.rules` change and the new field `rangeAuditId` on this branch (P9-N1) | In `b280a73` and `fd3abc2`, with more edits staged. Not named in the issue comment. | Accept them in this PR, or move them to a separate PR. |

## 6. Other open items

### 6.1 Not tested on a phone

- Now run (section 1.3): V-BAR, V-T1 at 130 %, TH-SHEET, TH-SCREENS, TH-SWITCH, TH-CONTRAST, the leftover text labels.
- Now run (section 1.4): C-N41, C-B6 (limit ₹0 only), C-MSG, C-VALID (Fail), C-THEMES, C-JARGON, C-PDF.
- Now run (section 1.5, phone check G): the C-VALID, C-D2 to C-D6 and N43 fixes (all Pass), B6 with a ₹3,000 limit (Pass), the text size names, the staff word, the join error, and the 130 % pass on owner, manager and staff screens (owner Staff list Fail, G-D1). The "Advance ₹X" row text was seen (it is the G-D1 defect).
- Now run (section 1.6, phone check H): the staff card and the pay type chips at 130 %, the weekly off tone and the legend, overtime money with two paise digits, the PDF overtime line, and the "₹18,000" example (all Pass).
- Still not run: the holiday tone (no holiday record in the test data); the offline error text on screen (code check only); G-L-SHARE (the share titles and the WhatsApp message; WhatsApp opens directly on the test phone); TH-130 as a separate check; L-LEDGER with a paid record; the "Other cuts" ledger line and summary row (value 0); "1 claim" on screen; the slip sheet with old draft text; the expense deduction confirm message; the overtime row button ("2 hours overtime"); cold start with a dark app theme; High Contrast and other themes on the phone; the repository error messages on screen (only the join error was seen).
- Now run (section 1.7, phone check M): the text size chips, the calendar "Off" mark and the legends, the PDF text (text only), money digits, the sign-in note and the 3 home screens at 1.3 (all Pass).
- Not run after phone check M: the "GSTIN:" label; the F3 message; a mixed day with an off day at 130 % in the all-staff calendar; the 9 files changed after 08:11 (section 1.7).
- Now run (section 1.8, phone check Z): the payroll card signs and subtitle at 1.0 and 1.3, the ledger, finance and staff signed amounts at 1.3, the all-staff calendar spoken counts (UI dump), the "GSTIN:" PDF label (text only) and the 3 home screens at 1.3 (all Pass).
- Not run after phone check Z: the F3 message; a mixed day with an off day at 130 %; a correction under half a paisa; the calendar labels with TalkBack.
- Now run (section 1.9, phone check K): clearing the GSTIN in Edit company (REST read, text only), the U+2212 sign on the payroll card, the breakdown and the ledger at 1.0 and 1.3, and the 3 home screens at 1.3 (all Pass).
- Not run after phone check K: clearing the company address and WhatsApp number; clearing the staff fields; the U+2212 sign on the manager salary card, the staff payslip, the salary slip sheet and the PDF rule line.
- Now run (section 1.10, phone check Q): the Payroll summary signs and the ledger line breaks at 1.0 and 1.3, and the 3 home screens at 1.3 (all Pass).
- Not run after phone check Q: the Z-D4 edit of 10:05 ("a month" in the ledger header); the WhatsApp message with U+2212; the items not run after phone check K.
- Not run (section 1.11, phone check X): X-WORDS ("Advance paid", "a month"), X-SIGN (the sign and "₹" stay together), X-FONT, X-HINT ("₹18,000", "₹650") and X-SMOKE. The WhatsApp message with U+2212 and the new notification question are also not seen.
- Built and tested (update 12:35): the closing round (APK 11:00:27, 123 of 123). The source edits after 11:00 have no full test run and no APK that this review found.
- Built (update 10:10): APK 10:06:56; `find -newer` lists no file. Tested: 09:55:28, 123 of 123. The 10:05 text edit of `strings_finance.xml` has no test run (section 1.10).
- Built and tested (update 09:50): every edit in `app/src`. APK 09:21:47, tests 09:23:53, 123 of 123; `find -newer` lists no file (section 1.9).
- Built and tested (update 09:05): every edit in `app/src`. APK 08:37:30, tests 08:39:27, 116 of 116; `find -newer` lists no file (section 1.8).
- Built and tested (update 08:16): every edit up to 07:52. The 9 files changed from 08:13 to 08:15 are not built into a tested APK and not tested (section 1.7).
- Built and tested (at 07:13): every edit up to 06:56. The only file in `app/src` that is newer than the APK is `PayrollEngineTest.kt`, and the test results are newer than it (verified at 07:13).
- Never run: V-B1, V-B3 (3 forms), V-B8, V-C7, V-C19, V-A12, A17, B12, B14, B16, B18, B19, C10, C14, C21, A18 month bar, B7 "Recover from pay", S-UNLINKED, S-NOTIF-PROMPT, the offline banner.
- Device-wide: TalkBack, layout bounds, rotation of forms, offline per form, a tablet or 600 dp width, the release build, performance, user tests, instrumented (`androidTest`) tests.

### 6.2 Text and layout defects still in the code (verified at 02:32, updated at 06:42 and 07:13)

Fixed in the close-out round (verified on disk): "OT" and "Adv" in `strings_people.xml`; "&" in "payroll and login" and "Advances and expenses"; the unused `splash_tagline`; the ViewModel messages (now in `strings_messages.xml`); the screen text of the theme and font names (now in `strings_common.xml`).

Still open:

- "selfie & GPS" in `strings_home.xml:236`. Deferred with the camera and location work.
- "OT" in the audit log text at `SalarySaathiRepository.kt:1129` ("(OT ...h)").
- The `AppErrorHandler` operation labels are English text from the callers (for example "register company"). Banner text such as "Unable to save company" is built from them.
- The theme enum text stays in `UserAppearancePreferences.kt` (protected). The screen does not show it now.
- ~~Payslip PDF (C-D2 to C-D4)~~, ~~C-VALID~~, ~~C-D5~~, ~~C-D6~~: **fixed** in the final fix round, built and tested (106 of 106), and passed in phone check G (G-F-PDF, G-F-OTERR, G-F-ROTATE, G-F-ADJUST).

**Update at 06:42 (phone check G):**

- G-D1: staff card "Advance ₹3,000" wrap at 130 % (layout, section 1.5). This is the only open item that breaks a rule of this PR (360 dp and 130 % text).
- G-D2: weekly off and holiday use the half-day tone (older than this PR, verified).
- G-D3: "₹378.6" in the manager Salary breakdown.
- G-D4: the PDF calculation has no overtime line before gross pay.
- G-D5: "cloud ledger server" (`strings_validation.xml:99`) and "Private cloud ledger" (`strings_home.xml:244`).
- G-D6: "₹18000" with no comma; the "Monthly salary" chip at 130 %; the "Extra large" chip cut at the screen edge.
- The repository error messages are plain English but stay in Kotlin.

**Update at 07:13 (phone defect round 2, section 1.6):**

- **Fixed, built, tested and passed on the phone:** G-D1 (H-STAFFCARD), G-D2 for the weekly off (H-CAL; the holiday tone is not seen on the phone), G-D3 (H-MONEY), G-D4 (H-PDF), the "₹18000" example and the "Monthly salary" chip of G-D6 (H-TEXT, H-STAFFCARD), and the error words of G-D5 (code check; the offline text was not seen on the phone).
- **Still open (verified on disk):** "Private cloud ledger synced to your account" (`strings_home.xml:244`); the PDF heading "Employee details" (`strings_payslip.xml:7`) and "+₹0" on a zero amount (H-D4). **Still open (from the reports, not checked on disk):** the "Extra large" chip cut at the screen edge (G-D6); H-D1, H-D2 and H-D3 (calendar look, all-staff legend count, capital letter in the spoken label).
- **Known limit (fix report):** the PDF "How this was calculated" box has at most 5 lines. The net pay line and the carry-forward line are now always kept, and middle lines are cut when there is no room. A record with many parts can lose a middle line.
- The reviewer counts none of these items as a break of a rule of this PR. The "Extra large" chip sits in a row that scrolls (phone check G report). **Guess:** the user can scroll to it, so it is a look defect and not a lost function.

**Update at 08:16 (last minor round, section 1.7):**

- **Fixed, built, tested and passed on the phone:** "Private cloud ledger" (M-TEXT), the "Extra large" chip (M-CHIP), H-D1 to H-D3 (M-CAL), H-D4 "Staff details" and no "+" on ₹0 bills (M-PDF, text only), F3 and F4 (code; F3 not seen on the phone).
- **Still open (from the report of phone check M):** M-D1 "+₹0" and "-₹0" on the payroll staff cards; M-D2 one spoken status on a mixed-status day; M-D3 the payroll card subtitle cut at 130 %; M-D4 `DEFAULT_FOOTER` in code. A fix for M-D1 and M-D2 is in progress and is not built, tested or checked on the phone.
- The reviewer counts none of these items as a break of a rule of this PR. M-D3 comes near the "360 dp and 130 %" rule. **Guess:** the user can still read the payable days in the salary breakdown, so no function is lost.

**Update at 09:05 (zero-sign round, section 1.8):**

- **Fixed, built, tested and passed on the phone:** M-D1 (Z-PAYCARD, Z-LEDGER; the "View breakdown" text through `readableExplanation`), M-D2 (Z-CAL), M-D3 (Z-PAYCARD at 1.3).
- **Update at 09:50 (section 1.9):** Z-D1 and Z-D2 are fixed, built, tested and passed on the phone (C-CLEAR, C-MINUS). `signedInr` has a unit test. Z-D3 is a note, not a defect. Still open (minor): M-D4; Z-D4; "1 payable days"; K-D1 (no sign on the Payroll summary deduction); K-D2 (the ledger line breaks between label and amount); `AttendanceRecord.toUpdateMap` keeps a cleared note; `formatInr` shows a hyphen for a negative amount.
- **Update at 10:10 (section 1.10):** K-D1 and K-D2 are fixed, built, tested and passed on the phone (Q-SUMMARY, Q-LEDGER). Z-D4 is fixed in the code at 10:05, not tested and not checked on the phone. "1 payable days" is not a defect: the caller picks the singular string. The WhatsApp deduction line now uses U+2212. Still open (minor): M-D4; no word joiner in `signedInr`; `AttendanceRecord.toUpdateMap` keeps a cleared note; `formatInr` shows a hyphen for a negative amount.
- **Still open at 09:05 (minor, none breaks a rule of this PR):** M-D4 `DEFAULT_FOOTER` in code; Z-D1 a cleared optional company field is not saved (older than this PR, needs a Firestore write change); Z-D2 two minus signs; Z-D3 the last chip of a scrolling chip row cut at 130 %; Z-D4 "₹15,000/month" in the ledger header; "1 payable days" in `strings_staff.xml:85`; no unit test for `signedInr`.
- **Update at 12:35 (section 1.11):** fixed, built and tested, not seen on the phone: Z-D4, "Disbursed", the font text (4 of 5), the fallback labels, the sign break in `signedInr` and the WhatsApp minus sign. Still open (minor): the 5 MB font error in code; M-D4; `AttendanceRecord.toUpdateMap` keeps a cleared note; `formatInr` shows a hyphen for a negative amount.

## 7. Merge recommendation

### 7.1 Final verdict (15 Dec 2026, about 12:35 IST)

**Verdict: do not merge yet.** The closing round is good and needs no new code. But the branch changed after its tests, it has new work that the maintainer has not seen, and 9 screenshots break the evidence rule. Merge when the open conditions below are met.

**Answer to "is the closing round done?": yes in the code, no on the phone.** F5, F6 (4 of 5 texts), F7, R1, Z-D4 and the sign break are in the code, built and tested (123 of 123). Phone check X did not run.

- **Facts (verified):** see section 1.11. The main ones: 123 tests passed at 11:01; 5 main source files are newer than every test result; both commits have no local-only file; the text search of all 320 PNG files found no address; the issue comment is posted and has no answer.
- **Not proven:** every closing-round change on a phone; the notification work on a phone; TalkBack; instrumented tests; G-L-SHARE; the F3 message "Your staff profile is not set up yet"; the items of section 1.9 "Not proven on the phone".
- **Guesses:** the closing-round text edits are low risk. The old and the new rules both accept `rangeAuditId`. An older app version reads a deleted optional field as empty.

| # | Condition | Status | Who and what |
|---|---|---|---|
| 1 | The tester posts the issue comment, and the maintainer accepts the deferral. | **Half done.** Posted on 15 Dec, 11:57 IST (verified). **Open:** the maintainer's answer on N6 and the camera and location deferral, D1 and the design decisions. | The tester posts a short update with the 3 points of section 1.11. The maintainer answers. |
| 2 | Do not commit local files. | **Met** for `b280a73` and `fd3abc2` (verified). | Check the staged list again before each new commit. |
| 3 | The maintainer accepts the cleared-field write change, or it is undone. | **Open.** Asked in the issue comment. | The maintainer answers. **Reviewer opinion:** keep the change. If the answer is no, see condition 3 of section 7.1.3. |
| 4 | All unit tests pass on the final tree. | **Open again.** The 123 tests are older than the last source edits. | First finish or undo the notification edits. Then run `testDebugUnitTest` and `assembleDebug` on the tree that is merged. No file in `app/src` can be newer than the results. Also run the functions tests if `functions/` stays in the PR. |
| 5 | The maintainer accepts the notification work, the `firestore.rules` change and the new field `rangeAuditId` in this PR, or they move to a separate PR (P9-N1). | **Open (new).** | **Reviewer opinion:** a separate PR is better, because this is not issue #15 work and the change is already large. If it stays, Phases 6 to 8 must describe it, and the first-start question needs a phone check. |
| 6 | No screenshot shows a phone number of a person (P9-N2). | **Open (new).** 9 files. | Delete the 9 files of section 1.11 or blank the numbers. Then correct the cells in Phases 7 and 8 that name a deleted file. |

**Address in the evidence: closed.** This was condition 2 of section 7.3. The 2 files with an address are deleted, are not in `HEAD`, and the text search of all 320 files found no address (section 1.11, with its limit).

**Recommended, not a condition:** run phone check X on the new APK of condition 4. The closing round changed only text and one invisible character, so the risk is low. But X-SMOKE is useful, because source files changed after phone check Q.

**Next PR (not changed):** N6, C4, B11, C6, C7, C11, C20, the bill photo flow, the camera and location text with "selfie & GPS", the gallery button size, the owner bill camera state and the camera permission check (section 5.1). D1 (no phone OTP) and D2 (English only) stay as decided.

**Can wait for a later issue:** the 5 MB font error in code; M-D4; `AttendanceRecord.toUpdateMap`; `formatInr` with a hyphen for a negative amount; the 5-line limit of the PDF calculation box; G-L-SHARE on a phone with no WhatsApp; the repository error text in resources; the reflection and `FirebaseApp` text lookups; and the items at the end of section 7.5.

### 7.1.3 Verdict at 10:10 IST (kept as history)

**Answer to "is the sign and line-break round done?": yes.** K-D1 and K-D2 are fixed in the code, built, tested (123 of 123) and passed on the phone (phone check Q, 3 of 3). The review of this round has 0 confirmed findings. The 4 critic findings for this document are handled (section 1.10).

**Verdict: ready to merge after 4 conditions. None needs new code.** Condition 3 is a decision. Condition 4 is one test run.

- **Facts (verified on disk at about 10:08):** 24 test result files of 09:55:28 sum to 123 tests, 0 failures, 0 errors, 0 skipped. The fixes of section 1.10 are in the code. The APK is from 10:06:56, and no file in `app/src` is newer. `strings_finance.xml` (10:05:38) is newer than the test results. `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD`. The 9 files deleted for privacy are still absent. The reviewer opened all 7 `Q-*.png` files; none shows an address, a phone number, a face, a chat, a selfie, a camera preview or a map. The issue still has 1 comment.
- **Facts (from the phone report):** phone check Q passed 3 of 3 on the APK of 09:54.
- **Not proven (not merge blockers):** the Z-D4 edit on the phone; the WhatsApp message with U+2212; the items of section 1.9 "Not proven on the phone"; TalkBack; instrumented tests; G-L-SHARE; the F3 message; a one-reviewer pass over all 320 PNG files.
- **Guesses:** the 10:05 text edit does not change a test result. Z-D1 is older than this PR. An older app version reads a deleted optional field as empty.

The 4 conditions:

1. **The tester posts the issue comment, and the maintainer accepts the deferral.** **Open** (1 comment, verified at about 10:08 IST, read-only). This review does not post the comment. The comment must record: the camera and location deferral with N6 and its cause (section 5.1); C4, B11, C6, C7, C11, C20 and the bill photo flow; D1 (no phone OTP); D2 (English only); the design changes of section 5.2; and the answer to condition 3.
2. **Do not commit local files:** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, every `.omc/` folder (also the ones inside `app/src/main`), the emulator logs (section 3.8) and `app/google-services.json` (hidden by `.git/info/exclude:49`; it is the tester's own Firebase config and not part of this PR). Check the staged list before the commit. This condition stays open until the commit, because only the staged list can prove it.
3. **The maintainer accepts the cleared-field write change, or it is undone.** **Open.** No change since section 7.1.1. **Reviewer opinion:** keep it. If the maintainer says no: undo the `orDelete()` uses in `SalarySaathiModels.kt`, delete `CompanyUpdateMapTest.kt`, build and test again, and move Z-D1 to a later issue.
4. **Run the unit tests once on the current tree.** **Open (new).** The 10:05 edit of `strings_finance.xml` (Z-D4) has no test run. Run `testDebugUnitTest` once, and check that no file in `app/src` is newer than the test results. If a file changes after that, run it again. A phone look at the ledger header at 1.3 is useful but not a condition.

Closed since 09:50:

- ~~Remove the address from the evidence.~~ **Stays closed.** Every file that a review found with an address is deleted. All 7 new `Q-*.png` files show none (opened by this reviewer). The Q-SMOKE files start below the company header. **Limit:** no single reviewer opened all 320 files in one pass; the older files had reviews in earlier rounds.
- ~~K-D1 and K-D2.~~ **Done** (Q-SUMMARY, Q-LEDGER).
- ~~"1 payable days".~~ **Not a defect** (critic finding F-DOC-PAYABLE-DAYS, verified).
- ~~The WhatsApp message uses an ASCII hyphen.~~ **Fixed in the code** (`strings_messages.xml:113`, verified). Not seen on the phone.

Before the PR (not a merge condition for the code):

- The draft commit and PR texts must give 123 tests (or the total of condition 4), phone checks H, M, Z, K and Q, the cleared-field write change, and no local path.
- Phases 6, 7 and 8 do not record the 10:05 Z-D4 edit. Phase 8 item 39 says that Phase 9 does not have phone check Q; section 1.10 now has it.
- **From the Phase 7 doc report, not checked by this reviewer:** `C-VALID-1.0`, `G-F-OTERR` and `H-TEXT` show the input hint "+91 9876543210". It is a format example, not the number of a company or a person. Blank or delete them if the maintainer reads the evidence rule strictly.

Can wait for a later issue (not merge blockers): M-D4; no word joiner in `signedInr` (a decision, because it changes every caller); `AttendanceRecord.toUpdateMap` (a cleared note or rejection reason keeps the old value); `formatInr` with a hyphen for a negative amount; the 5-line limit of the PDF calculation box; G-L-SHARE on a phone with no WhatsApp; the repository error text in resources; the reflection and `FirebaseApp` text lookups; and the items at the end of section 7.5. Z-D3 is a note, not a defect: the chip rows scroll.

### 7.1.1 Verdict at 09:50 IST (kept as history)

**Answer to "is the zero signs workflow done?": yes.** The zero-sign round (section 1.8) and its follow-up round (clear fields and one minus sign, section 1.9) are done. Their fixes are in the code, built, tested (123 of 123) and passed on the phone (phone check K, 3 of 3). The tree is frozen: no file in `app/src` is newer than the APK of 09:21 or the test results of 09:23 (verified).

**Verdict: ready to merge after 3 conditions. None needs new code.** Condition 3 is a decision. If the maintainer says no, the fix must be undone, and then the tree must be built and tested again.

- **Facts (verified on disk at about 09:43):** 24 test result files sum to 123 tests, 0 failures, 0 errors, 0 skipped. The fixes of section 1.9 are in the code. `readableExplanation` changes the sign at display time only; the text that builds `explanationSummary` is not changed. `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD`. The 9 files deleted for privacy are still absent. The 4 `K-*.png` files that the reviewer opened show no address, phone number, face, chat, selfie, camera preview or map. No phase document has the forbidden word or a local path (section 8). The issue still has 1 comment.
- **Facts (from the phone report):** phone check K passed 3 of 3 on the APK of 09:21. C-CLEAR is proven by a REST read of the emulator data, for the GSTIN only.
- **Not proven (not merge blockers):** the clear fix for the address, the WhatsApp number and the staff fields on the phone; the U+2212 sign on the manager salary card, the staff payslip, the slip sheet and the PDF; TalkBack; instrumented tests; G-L-SHARE; the F3 message; a full one-reviewer pass over all 313 PNG files.
- **Guesses:** Z-D1 is older than this PR (the Z report says `HEAD` has the same code; the reviewer did not compare). An older app version reads a deleted optional field as empty.

The 3 conditions:

1. **The tester posts the issue comment, and the maintainer accepts the deferral.** **Open** (1 comment, verified at about 09:44 IST, read-only). This review does not post the comment. The comment must record: the camera and location deferral with N6 and its cause (section 5.1); C4, B11, C6, C7, C11, C20 and the bill photo flow; D1 (no phone OTP); D2 (English only); the design changes of section 5.2; and the answer to condition 3.
2. **Do not commit local files:** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, every `.omc/` folder (also the ones inside `app/src/main`), the emulator logs (section 3.8) and `app/google-services.json` (hidden by `.git/info/exclude:49`; it is the tester's own Firebase config and not part of this PR). Check the staged list before the commit.
3. **The maintainer accepts the cleared-field write change, or it is undone.** **Open (new).** The Z-D1 fix deletes a cleared optional company or staff field and saves kept text values trimmed (section 1.9). This breaks the letter of the rule "no Firestore field or stored-value change": no field is added, renamed or retyped, but a stored value is now removed when the user clears it. **Reviewer opinion:** keep it. It fixes a real data bug, and the stored data then matches what the user sees. If the maintainer says no: undo the `orDelete()` uses in `SalarySaathiModels.kt`, delete `CompanyUpdateMapTest.kt`, build and test again, and move Z-D1 to a later issue.

Closed since 09:05:

- ~~Remove the address from the evidence.~~ **Stays closed.** Every file that a review found with an address is deleted, and the new `K-*.png` files show none (the reviewer opened 4 of 7; the Phase 7 doc agent reports all 7). **Limit:** no single reviewer opened all 313 files.
- ~~Phase 8 cites the 4 deleted phone number files as evidence.~~ **Done.** Phase 8 names them only in item 38a, which is "Done" (verified with `grep`).

Before the PR (not a merge condition for the code):

- The draft commit and PR texts must give 123 tests, phone checks H, M, Z and K, the cleared-field write change, and no local path.
- **From the Phase 7 doc report, not checked by this reviewer:** `C-VALID-1.0`, `G-F-OTERR` and `H-TEXT` show the input hint "+91 9876543210". It is a format example, not the number of a company or a person. Blank or delete them if the maintainer reads the evidence rule strictly.

Can wait for a later issue (not merge blockers): M-D4; Z-D4; K-D1; K-D2; "1 payable days"; `AttendanceRecord.toUpdateMap` (a cleared note or rejection reason keeps the old value); `formatInr` with a hyphen for a negative amount; the 5-line limit of the PDF calculation box; G-L-SHARE on a phone with no WhatsApp; the repository error text in resources; the reflection and `FirebaseApp` text lookups; and the items at the end of section 7.5. Z-D3 is a note, not a defect: the chip rows scroll.

### 7.1.2 Verdict at 09:05 IST (kept as history)

**Answer to "is the fix workflow done?": yes.** The zero-sign round is done. Its fixes are in the code, built, tested (116 of 116) and passed on the phone (phone check Z, 7 of 7). The tree is frozen: no file in `app/src` is newer than the APK of 08:37 or the test results of 08:39 (section 1.8).

**Verdict: ready to merge after 2 conditions. Neither needs a code change.**

- **Facts (verified on disk at about 09:00):** 22 test result files of 08:39:27 sum to 116 tests, 0 failures, 0 errors, 0 skipped. `zero-fix.log` ends with "BUILD SUCCESSFUL in 6m 1s". The reported fixes of section 1.8 are in the code. The review finding explanation-zero-sign is fixed at display time only; `PayrollEngine.kt:453` and the stored values are not changed. `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD`. No phase document and no file in `app/src/main` or `app/src/test` (`.omc/` left out) has the forbidden word or a local path. The files that showed an address or the company phone number are deleted. The issue still has 1 comment.
- **Facts (from the phone report):** phone check Z passed 7 of 7 on the APK of 08:37.
- **Not proven (not merge blockers):** TalkBack, instrumented tests, G-L-SHARE, the F3 message on screen, a mixed day with an off day at 130 %, and a full one-reviewer pass over all 306 PNG files.
- **Guess:** Z-D1 is older than this PR (the report says `HEAD` has the same code; the reviewer did not compare).

The 2 conditions:

1. **The tester posts the issue comment, and the maintainer accepts the deferral.** **Open** (1 comment, verified at about 09:02 IST, read-only). This review does not post the comment. The comment must record: the camera and location deferral with N6 and its cause (section 5.1); C4, B11, C6, C7, C11, C20 and the bill photo flow; D1 (no phone OTP); D2 (English only); and the design changes of section 5.2.
2. **Do not commit local files:** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, every `.omc/` folder (also the ones inside `app/src/main`), the emulator logs (section 3.8) and `app/google-services.json` (hidden by `.git/info/exclude:49`, section 1.8). Check the staged list before the commit.

Closed since 08:20:

- ~~Freeze the tree, then build and test again.~~ **Done** (section 1.8).
- ~~Remove the address and the company phone number from the evidence.~~ **Done.** The address files and the 4 phone number files are deleted (verified absent).

Before the PR (not a merge condition for the code):

- Phase 8 still cites the 4 deleted files as evidence (lines 281, 348, 349, 352 and 354) and still calls item 38a open. Change those cells to "None (deleted: showed the test company phone number)".
- The draft commit and PR texts must give 116 tests, phone checks H, M and Z, and no local path.
- Restore `app/google-services.json` or seed both project ids before the next phone run (test setup only).

Can wait for a later issue (not merge blockers): M-D4; Z-D1 to Z-D4; "1 payable days"; a unit test for `signedInr`; the 5-line limit of the PDF calculation box; G-L-SHARE on a phone with no WhatsApp; the repository error text in resources; the reflection and `FirebaseApp` text lookups; and the items at the end of section 7.5.

### 7.2 Verdict at 08:20 IST (kept as history)

**Answer to "is the fix workflow done?":** the last minor round is done. Its fixes are in the code, built, tested (112 of 112) and passed on the phone (phone check M, 7 of 7). But the tree is not frozen: 9 files changed after 08:11 and are not built, tested or checked on the phone (section 1.7). So the work is done for the 07:52 tree, and not done for the current tree.

**Verdict: ready to merge after 4 conditions.** Condition 1 is not a code task. Condition 2 is a build and test step.

- **Facts (verified on disk at 08:16):** the 21 test result files of 07:52 sum to 112 tests, 0 failures, 0 errors, 0 skipped. The reported fixes of section 1.7 are in the code. No testTag is lost in the changed lines that the reviewer read (`font_size_<preset>` is kept). `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD`. No phase document and no file in `app/src/main` or `app/src/test` (`.omc/` left out) has the forbidden word or a local path. `G-F-PDF.png` and `H-PDF.png` are gone, and no PNG that the reviewer opened shows an address.
- **Facts (from the phone report):** phone check M passed 7 of 7 on the APK of 07:51.
- **Not proven:** the "GSTIN:" label, the F3 message on screen, a mixed day with an off day at 130 %, TalkBack, instrumented tests and G-L-SHARE. These are not merge blockers.
- **Guess:** the edits after 08:11 fix M-D1 and M-D2. The reviewer did not see a report for them.

The 4 conditions:

1. **The tester posts the issue comment, and the maintainer accepts the deferral.** **Not checked now** (at 07:13, `gh issue view` failed with a network error; at 06:42 the issue had 1 comment). This review does not post the comment. The comment must record: the camera and location deferral with N6 and its cause (section 5.1); C4, B11, C6, C7, C11, C20 and the bill photo flow; D1 (no phone OTP); D2 (English only); and the design changes of section 5.2.
2. **Freeze the tree, then build and test again.** **Done at 09:05** (section 1.8). Finish or undo the edits made after 08:11 (section 1.7). Then run `testDebugUnitTest` and `assembleDebug` once, and check that no file in `app/src` is newer than the APK and the test results. If the edits stay, check the payroll staff cards, the finance ledger and the all-staff calendar (mixed day, with an off day, at 130 %) on the phone.
3. **Remove the company phone number from the evidence.** **Done at 09:05** (section 1.8). ~~Remove the address from the evidence.~~ **The address part is done** (`G-F-PDF.png` and `H-PDF.png` are deleted; no opened PNG shows an address). Still open: `v_payslip_sheet.png`, `v_branding.png`, `v_edit_company.png` and `V-A11-company-form.png` show the test company phone number. Delete them or blank the number, and set the evidence cells that cite them to "None". Also change the Phase 8 cells that still cite the deleted `V-final-payslip.png`, `C-PDF-sheet-1.3.png` and `C-PDF-1.3.png` (section 1.7).
4. **Do not commit local files:** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, every `.omc/` folder (also the ones inside `app/src/main`), and the emulator logs (section 3.8). Check the staged list before the commit.

Before the PR (not a merge condition for the code): the draft commit and PR texts must give the final test total of condition 2, phone checks H and M, and no local path.

Can wait for a later issue (not merge blockers): M-D1 to M-D4 if the edits after 08:11 are undone; the "GSTIN:" label check (add a GSTIN to the test data); the 5-line limit of the PDF calculation box; G-L-SHARE on a phone with no WhatsApp; the repository error text in resources; the reflection and `FirebaseApp` text lookups; and the items at the end of section 7.5.

### 7.3 Verdict at 07:15 IST (kept as history)

**Ready to merge after 3 conditions. None of them needs a code change.** The code is in a good state:

- **Facts (verified on disk at 07:13):** the current tree is built and tested. 109 of 109 unit tests pass (results of 06:59). The APK of 06:56 is newer than every main source file. The 5 defects of phone check G that this review listed for this PR (G-D1 to G-D4, and the parts of G-D5 and G-D6 above) are fixed in the code. No testTag, Firestore field or stored value is changed. `Theme.kt` and `AppNightMode.kt` were last written at 23:36 on 14 Dec, before this round. `app/build.gradle.kts`, `firestore.rules` and `AndroidManifest.xml` are not changed against `HEAD` (`git diff --quiet`). The theme decision is kept.
- **Facts (from the phone report):** phone check H passed 7 of 7 checks on the 06:56 APK. The staff card passes at 130 % and 360 dp, so the last item that broke a rule of this PR (G-D1) is closed.
- **Limits:** the holiday tone and the offline error text were not seen on the phone. Instrumented tests, TalkBack and G-L-SHARE did not run. These are not merge blockers.

The 3 conditions:

1. **The tester posts the issue comment, and the maintainer accepts the deferral.** At 06:42 the issue had 1 comment (verified then). At 07:13 the reviewer could not check again: `gh issue view` (read-only) failed with a network error. **Not checked now.** This review does not post the comment. The comment must record: the camera and location deferral with N6 and its cause (section 5.1); C4, B11, C6, C7, C11, C20 and the bill photo flow; D1 (no phone OTP); D2 (English only); and the design changes of section 5.2.
2. ~~Remove the address from the evidence.~~ **Done at 08:16** (section 1.7). Blank the header line of `docs/issue-15/evidence/H-PDF.png` or delete the file (section 1.6). If the file is deleted, change the H-PDF evidence cells in Phases 7 and 8 to "None".
3. **Do not commit local files:** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, every `.omc/` folder (also the ones inside `app/src/main`), and the emulator logs (section 3.8). Check the staged list before the commit.

Before the PR (not a merge condition for the code): correct the draft commit and PR texts. They must say 109 tests, G-D1 fixed and phone check H all Pass, and they must not hold a local path (section 1.6).

Can wait for a later issue (not merge blockers): "Private cloud ledger" (`strings_home.xml:244`), the PDF heading "Employee details" and "+₹0", the "Extra large" chip, H-D1 to H-D3, the 5-line limit of the PDF calculation box, G-L-SHARE on a phone with no WhatsApp, the repository error text in resources, the reflection and `FirebaseApp` text lookups, and the items at the end of section 7.5.

### 7.4 Verdict at 06:42 IST (kept as history)

**Not ready to merge yet. Ready after 3 short conditions.** The code is in a good state. The current tree is built and tested: 106 of 106 unit tests pass, and no source file is newer than the 06:04 APK (verified). Phone check G passed 14 of 16 checks on that code. All phone check C defects, N41, N43 and B6 are fixed and passed on the phone. No testTag, Firestore field or stored value is changed, and the theme decision is kept.

The 3 conditions:

1. ~~Fix G-D1 or accept it.~~ **Done at 07:13** (section 1.6). The owner Staff card breaks the "360 dp and 130 % text" rule. **Recommended:** fix it in this PR, because the cause is small (`EmployeesScreen.kt:350-371`, a plain `Row`). For example, put the advance text on its own line or use a `FlowRow`. Then build, test and recheck the Staff list at 1.3 on the phone.
2. **The tester posts the issue comment, and the maintainer accepts the deferral.** The issue still has 1 comment (verified at 06:42 with `gh issue view`, read-only). This review does not post it. **The tester posts the comment.** It must record: the camera and location deferral with N6 and its cause (section 5.1); C4, B11, C6, C7, C11, C20 and the bill photo flow; D1 (no phone OTP); D2 (English only); and the design changes of section 5.2.
3. **Do not commit local files:** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, every `.omc/` folder (also the new ones inside `app/src/main`), and the emulator logs (section 3.8).

Can wait for a later issue (not merge blockers): G-D2 (older than this PR), G-D3, G-D4, G-D5, G-D6, G-L-SHARE on a phone with no WhatsApp, the repository error text in resources, the reflection and `FirebaseApp` text lookups, and the items at the end of this section.

### 7.5 Earlier verdicts (kept as history)

**Do not merge yet. Merge when the conditions below are met.** The direction is good. Most of the work is real, built, unit-tested and, for rounds 1 to 4, checked on a phone. The documents keep facts apart from guesses. No testTag and no backend contract is lost. The tests pass on the current tree (103 of 103, after the fix round). The Samsung phone checks now cover the new default theme, the bar label, the 130 % text and the leftover text, and the recheck passed for all 11 fixes. The open problems are: a P0 staff defect that is deferred without the maintainer's consent; N41; and N43 (minor).

**Update after the close-out round (02:32 IST):** N41 is fixed and passed on the phone. B6 is built, unit-tested and passed on the phone with a ₹0 limit. Most hard-coded text (F4 to F6) is now in resources, and phone check C passed 6 of 7 checks. The verdict stays **do not merge yet**, for these reasons:

- C-VALID failed on the phone. A code edit exists, but it is not built, not tested and not rechecked.
- 9 source and test files changed after the last build (section 1.4). The last test pass (103 of 103) does not cover them.
- N6 is still deferred without the maintainer's consent.
- **The issue comment is not yet posted.** The issue still has 1 comment (verified with `gh issue view`, read-only, at 02:32). This review does not post it. The tester posts it, after the build passes. It must record the camera and location deferral with N6, D1, D2 and the accepted design changes.

Conditions (status at 06:42 IST):

1. **Open.** **The maintainer accepts the camera and location deferral on the issue,** including N6. If not, build the fix of section 5.1 in this PR. The tester posts the issue comment; it is not posted now (1 comment, verified at 06:42).
2. **Phone check on the Samsung SM-M307F: done** (sections 1.3 and 1.5). V-BAR, V-T1 at 130 % (with the 3 tour steps), TH-SHEET, TH-SCREENS, TH-SWITCH and TH-CONTRAST ran, and the recheck passed. N43 is fixed (G-F-MGRCARD Pass). New: G-D1 (see section 7.4). Can wait: a cold start with a dark app theme; record the Samsung Android version in Phase 7. TH-130 can be accepted as covered in part, because check B ran at 1.3 with Field Ink as the owner theme at the end. **Guess:** Field Ink was also the theme at the start of check B; the report does not say.
3. ~~Fix N41~~ **Done** (section 1.4, C-N41 Pass).
4. **Describe the late edits** in Phases 6 and 8. **Update:** the doc agents report a close-out section in Phases 6, 7 and 8 (Phase 7 section 3.11.5, Phase 8 sections 10.3 and 11.6). This reviewer did not read them. They do not describe the 9 files changed after the last build. Phase 8 records only `StaffPortalScreens.kt` (its item 6b). **Update (06:42): done in most parts.** The doc agents report a final round and last text round section in Phase 6, section 3.11.6 in Phase 7 and sections 10.4, 11.7 and 11.8 in Phase 8. This reviewer did not read them line by line. Known gap (Phase 7 doc report): the C-VALID row in Phase 7 section 3.11.5 still says "Fail"; the newer status table there says Pass.
5. **Correct the out-of-date claims** of section 4 (#4, #5, #8, #10, #25, #28, #30) in Phases 6 to 8. B6 must not be listed as "not built" anywhere. Phase 8 reports that it fixed this. Not checked by this reviewer.
6. **Open.** **Record D1 and D2 (English only) on the issue,** and the accepted design changes of section 5.2. Not done: the tester posts this comment.
7. **Do not commit** `app/src/debug/`, `app/src/test/java/com/example/debugharness/`, `docs/issue-15/.omc/` or `docs/issue-15/evidence/.omc/` (section 3.8).
8. ~~Build and test again.~~ **Done.** APK 06:04:20, tests 06:04:59, 106 of 106, and `find -newer` on the APK lists no file in `app/src` (verified at 06:42). If G-D1 is fixed, build and test once more. **Done** (06:56 APK, 109 of 109 tests, section 1.6).
9. ~~Recheck C-VALID on the phone.~~ **Done.** G-F-OTERR, G-F-CANCEL, G-F-ROTATE, G-F-PDF, G-F-ADJUST and G-F-MGRCARD Pass (section 1.5). Add staff Cancel is no longer open.
10. ~~Remove the forbidden word from Phase 8.~~ **Done** (section 8, check at 06:42).

Items that can wait for a later issue: the text defects of section 6.2 (except G-D1), G-D2 to G-D6, the `AppErrorHandler` operation labels, the reflection text lookup (section 3.1), old stored text, the Reports total rule, TalkBack pass, performance measure, tablet layout, C5, branch rename, declined reason, A22.

## 8. Check for the forbidden word

Command: `grep -il` (case-insensitive) for the word on every changed and new file (`git diff --name-only HEAD` and `git ls-files --others --exclude-standard`: 276 paths, including the docs and evidence files), `grep -ril` on all of `docs/issue-15/` (also ignored folders), and `find -iname` on the file names. Run at 00:19 IST.

| Scope | Result |
|---|---|
| Changed and new source, resource and test files | **None found** |
| Phase documents 1 to 9 and the evidence files and names | **None found** |
| `docs/issue-15/.omc/state/subagent-tracking.json` | **Found.** This is local tool state. Git ignores it, and it is not part of the change. Delete `docs/issue-15/.omc/` before the commit. |

Result: no file in the change set has the word. Run the check again on any file that changes before the commit.

**Check again after the fix round** (same file list, `grep -il`, evidence folder left out):

| Scope | Result |
|---|---|
| Changed and new source, resource and test files | **None found** |
| `docs/issue-15/phase-8-proof-of-completion.md` | **Found, line 75.** The log path of the fix round includes the scratchpad folder name, which has the word in lower case. Replace the path with "`phone-fix.log` in the session scratchpad". This reviewer edits only Phase 9 and did not change it.

**Check again after the close-out round (02:32):** `grep -i` on Phases 6, 7 and 8. Phases 6 and 7: **none found**. Phase 8: **found, lines 79 and 80.** Both are log paths that include the scratchpad folder name. Replace each path with the log name only, for example "`closeout-fix.log` in the session scratchpad". The 9 files of section 1.4, all `res/values/*.xml` files and `app/src/test/java/com/example/*.kt` at 02:32: **none found**. Check again on any file that changes before the commit. |

**Check again after the last text round (06:42):** `grep -ril` (case-insensitive) on `docs/issue-15/*.md` (Phases 1 to 9), on `app/src/main` and on `app/src/test`.

| Scope | Result |
|---|---|
| Phase documents (Phases 6, 7 and 8 included) | **None found.** The Phase 8 log paths are fixed. |
| Source, resource and test files | **None found.** |
| `.omc/state/` files inside `app/src/main` (for example `app/src/main/java/com/example/.omc/state/subagent-tracking.json`) | **Found.** Local tool state. Git ignores these folders only through `.git/info/exclude:51`. They are not in the change set. Delete them before the commit (section 3.8). |

**Check again after phone defect round 2 (07:13):** `grep -il` (case-insensitive) on `docs/issue-15/*.md` (Phases 1 to 9) and `grep -ril` on `app/src/main` and `app/src/test`, with the `.omc/` folders left out. A second `grep` looked for Windows user folder paths in `docs/issue-15/*.md`.

| Scope | Result |
|---|---|
| Phase documents (Phases 6, 7 and 8 included) | **None found.** No local path found. |
| Source, resource and test files | **None found.** |
| `.omc/` folders | Not checked again. Delete them before the commit (section 3.8). |
| Draft commit and PR texts in the session scratchpad | Not checked for the word. They hold a local log path (section 1.6). |

**Check again after the last minor round (08:16):** `grep -il` (case-insensitive) on `docs/issue-15/*.md` (Phases 1 to 9) and `grep -ril` on `app/src/main` and `app/src/test`, with the `.omc/` folders left out. A second `grep` looked for Windows user folder paths in `docs/issue-15/*.md`.

| Scope | Result |
|---|---|
| Phase documents (Phases 6, 7 and 8 included) | **None found.** No local path found. |
| Source, resource and test files | **None found.** |
| `.omc/` folders | Not checked again. Delete them before the commit (section 3.8). |
| Files changed after 08:11 (section 1.7) | Covered by the `grep` above at 08:16. Check again if they change. |

**Check again after the zero-sign round (09:05):** `grep -il` (case-insensitive) on `docs/issue-15/*.md` (Phases 1 to 9, this update included) and `grep -ril` on `app/src/main` and `app/src/test`, with the `.omc/` folders left out. A second `grep` looked for Windows user folder paths in `docs/issue-15/*.md`.

| Scope | Result |
|---|---|
| Phase documents (Phases 6 to 9) | **None found.** No local path found. |
| Source, resource and test files (the 9 files of the zero-sign round included) | **None found.** |
| `.omc/` folders | Not checked again. Delete them before the commit (section 3.8). |

**Check again after the clear-fields and minus-sign round (09:50):** `grep -il` (case-insensitive) on `docs/issue-15/*.md` (Phases 1 to 9, this update included) and `grep -ril` on `app/src/main` and `app/src/test`, with the `.omc/` folders left out. A second `grep` looked for Windows drive and user folder paths in `docs/issue-15/*.md`.

| Scope | Result |
|---|---|
| Phase documents (Phases 6 to 9) | **None found.** No local path found. |
| Source, resource and test files (`CompanyUpdateMapTest.kt` and `SignedInrTest.kt` included) | **None found.** |
| `.omc/` folders | Not checked again. Delete them before the commit (section 3.8). |

**Check again after the sign and line-break round (10:10):** `grep -il` (case-insensitive) on `docs/issue-15/*.md` (Phases 1 to 9, this update included) and `grep -ril` on `app/src/main` and `app/src/test`, with the `.omc/` folders left out. A second `grep` looked for Windows drive and user folder paths in `docs/issue-15/*.md` (web links left out).

| Scope | Result |
|---|---|
| Phase documents (Phases 6 to 9) | **None found.** No local path found. |
| Source, resource and test files (`PayrollScreen.kt`, `strings_finance.xml` and `strings_messages.xml` included) | **None found.** |
| `.omc/` folders | Not checked again. Delete them before the commit (section 3.8). |

**Check again after the closing round (12:35):** `grep -il` (case-insensitive) on `docs/issue-15/*.md` (this update included), `git grep -il` on `HEAD` for `app/src`, `functions`, `firestore.rules` and `docs/issue-15`, and `grep` on the messages of the 2 commits. A second `grep` looked for Windows user folder paths in `docs/issue-15/*.md`.

| Scope | Result |
|---|---|
| Phase documents (Phases 1 to 9) | **None found.** No local path found. |
| Committed source, resource, test, functions and rules files | **None found.** |
| Messages of `b280a73` and `fd3abc2` | **None found.** |
| `.omc/` folders | Not checked again. They are not in the commits. |
