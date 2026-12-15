# Issue #15 — Phase 3: UX audit and problem register

This document lists the usability problems found in SalarySaathi, with evidence and a priority for each. It uses the map in [Phase 1](phase-1-baseline.md) and the research in [Phase 2](phase-2-research.md).

## 1. Method

- **Three separate code audits**, one for each part of the app. Each auditor worked read-only, read every screen file in its scope, and gave a file and line for each finding:
  - **A:** app shell, first use, owner Home, settings, design system
  - **B:** owner core screens: Staff, Attendance, Finance, Payroll, Ledger, salary slip
  - **C:** staff and manager portal, join flow, notifications
- **Frameworks:** Nielsen's 10 heuristics; a walkthrough of each journey in Phase 1, section 6; WCAG 2.2 AA; and the Android guidance in Phase 2, section 6.
- **Not reported again:** everything that #11 and #13 already fixed ([ux-audit.md](../ux-audit.md), [product-redesign-issue-13.md](../product-redesign-issue-13.md)).
- **Second check:** all the P0 findings, and the findings that change colour tokens, were checked again in the code by a second reader. Contrast ratios were calculated with the WCAG 2 formula. These have "Confirmed" in the **Check** column. "Audit" means one auditor checked it in the code. "Needs device" means the code shows the risk, but only a phone can prove it.
- **Limits:** no device and no users. A device test or real use can lower or raise any rating.

## 2. Scoring

Priority = severity × frequency ÷ effort. User impact is part of severity.

| Severity | Points | Meaning |
|---|---|---|
| Must | 4 | Money risk, data loss, privacy or a blocked user |
| High | 3 | Clear usability or accessibility failure |
| Medium | 2 | Friction or confusion |
| Low | 1 | Polish |

| Frequency | Points |
|---|---|
| Daily | 4 |
| Weekly | 3 |
| Monthly (payroll) | 2 |
| First use, rare | 1 |

| Effort | Divisor |
|---|---|
| S (hours) | 1 |
| M (a day or two) | 2 |
| L (more) | 3 |

Tiers: **P0** = every Must finding, whatever the score. **P1** = score 8 or more. **P2** = 4 to 7. **P3** = less than 4.

## 3. Summary

- **65 findings:** 21 owner, 22 staff and manager, 22 shell and design system.
- **6 are P0.** Five of them are money or privacy errors that one tap or one default can cause (B2, B3, C2, C1, B1). One is possible data loss at sign-out that needs a device to confirm (A19).
- **Common causes.** Most findings come from four causes. Fixing a cause fixes many findings at once:
  1. **Risky defaults** (B1, B2, B3, B13, B19): forms preselect who, how paid or how much.
  2. **Forms that close before the save answers**, in the dialogs that #11 did not cover (B4, C7, C16, B1).
  3. **Money shown without its parts** (B5, B6, B8, B9, C8, C9, C17, A9, A18): totals that do not add up, or that mix money in and money out.
  4. **No single structure** (A1, A2, A5, A6, C15, C10): the first screen, settings and manager navigation (covered by the [Phase 4](phase-4-redesign.md) design).
- **Trust in attendance** (C4, C5, B11): a check-in time, a photo or a location can be wrong, and the approver cannot see it. This affects pay.

## 4. Problem register

Sorted by priority, then by score. Evidence paths are relative to `app/src/main/java/com/example/`.

| Priority | ID | Area | Problem | Severity | Frequency | Effort | Score | Evidence | Fix | Check |
|---|---|---|---|---|---|---|---|---|---|---|
| P0 | B2 | Owner | Add Staff preselects 'Daily Wage', so a monthly salary is saved as a daily wage | Must | weekly | S | 12 | `EmployeesScreen.kt:401` | No default pay type; show '≈ ₹X per month' | Confirmed |
| P0 | B3 | Owner | Advance, expense, bulk range and salary slip forms preselect the first staff member | Must | weekly | S | 12 | `AdvancesExpensesScreen.kt:758, 990; BulkAttendanceRangeSheet.kt:57-58; SalarySlipSheet.kt:84` | Start with no one selected | Confirmed |
| P0 | C2 | Staff/Manager | Staff can choose 'Deduct from salary' on their own expense claim | Must | weekly | S | 12 | `StaffPortalScreens.kt:1854-1859; FinanceWidgets.kt:36-44` | Hide the type chips for staff; always reimburse | Confirmed |
| P0 | C1 | Staff/Manager | Manager's 'My Payslips' lists the whole team; the PDF prints the manager's name on a teammate's salary | Must | monthly | S | 8 | `StaffPortalScreens.kt:1173-1175, 1217-1221; SalarySaathiRepository.kt:401-404` | Filter records to the user's own, like myExpenses | Confirmed |
| P0 | A19 | Shell | Sign-out does not check for unsent offline writes but says data is safe | Must | rare | S | 4 | `SalarySaathiApp.kt:309-320; GoogleAuthHelper.kt:186-193` | waitForPendingWrites with timeout; warn if pending | Needs device |
| P0 | B1 | Owner | Delete dialog preselects 'delete everything permanently' for archived staff; closes before the save answers | Must | rare | S | 4 | `EmployeesScreen.kt:886-887, 275-276` | Start on 'Keep'; pass onResult | Confirmed |
| P1 | A13 | Design system | Green and amber tokens fail text contrast (3.77:1, 3.19:1) | High | daily | S | 12 | `Color.kt (EmeraldAccent, AmberAccent); Theme.kt:25-30` | #047857 (5.48:1), #B45309 (5.02:1) | Confirmed |
| P1 | B11 | Owner | Tapping a status chip on a pending selfie row approves it silently | High | daily | S | 12 | `AttendanceScreen.kt:334-347; SalarySaathiRepository.kt:1089-1092` | Disable chips on pending rows | Audit |
| P1 | C4 | Staff/Manager | Staff can edit their check-in time; approver cannot see it | High | daily | S | 12 | `StaffPortalScreens.kt:864-870, 930, 1603` | Read-only time; show server time to approver | Audit |
| P1 | A5 | Shell | Join request dialog interrupts any task; 'Later' is forgotten on rotation | High | weekly | S | 9 | `SalarySaathiApp.kt:299, 1074-1106` | Home row instead; rememberSaveable | Audit |
| P1 | B10 | Owner | Approve Advance dialog describes recovery wrongly | High | weekly | S | 9 | `AdvancesExpensesScreen.kt:638; SalarySaathiRepository.kt:1687-1688` | Show the real recovery plan | Audit |
| P1 | B8 | Owner | Ledger 'Net Earned' counts drafts; 'Reimbursed' counts deductions | High | weekly | S | 9 | `EmployeeLedgerScreen.kt:90-91; SalarySaathiRepository.kt:2757` | Count PAID only; exclude deductions | Audit |
| P1 | B9 | Owner | 'Approved for Payroll' total mixes reimbursements and deductions | High | weekly | S | 9 | `AdvancesExpensesScreen.kt:310` | Show 'To reimburse' and 'To deduct' | Audit |
| P1 | C6 | Staff/Manager | Manager sees only today's pending check-ins | High | weekly | S | 9 | `SalarySaathiViewModel.kt:116-123` | Show older pending items | Audit |
| P1 | C7 | Staff/Manager | Manager reject dialogs close before the save answers | High | weekly | S | 9 | `StaffPortalScreens.kt:1564-1580; SalarySaathiApp.kt:883-897` | Pass onResult; close on success | Audit |
| P1 | A12 | Shell | Home rows not announced as buttons; tile labels read twice | Medium | daily | S | 8 | `MinimalComponents.kt:288-293; DashboardScreen.kt:303-307, 746` | role = Button; null icon description | Audit |
| P1 | A14 | Design system | Grey hint text on grey panels is 4.39:1 | Medium | daily | S | 8 | `Color.kt (TextSecondaryLight); OnboardingTourDialog.kt:181-189` | #4B5563 (6.87:1) | Confirmed |
| P1 | A16 | Design system | Calendar ignores the theme; 'not filled' dot 2.34:1 | Medium | daily | S | 8 | `DateTimePickers.kt:81-91, 605` | Colour roles (Phase 5) | Confirmed |
| P1 | A8 | Shell | Home 'unmarked today' uses the Attendance tab's selected date | Medium | daily | S | 8 | `DashboardScreen.kt:274-275, 504` | Use today's date | Audit |
| P1 | A9 | Shell | Home hero amount has no label; ₹0 before payroll runs | Medium | daily | S | 8 | `DashboardScreen.kt:282, 446-451` | 'Net pay' caption; 'Not calculated yet' | Audit |
| P1 | C11 | Staff/Manager | Daily check-in: about 5 taps; GPS not fetched automatically; 'Why we ask' every day | Medium | daily | S | 8 | `StaffPortalScreens.kt:750-794` | Auto GPS; numbered steps | Audit |
| P2 | A10 | Shell | Razorpay Test/Live mode, API key preview and raw status shown to owners; 'Test' pill on Home | High | daily | M | 6 | `RazorpayBillingSheet.kt:141-278; DashboardScreen.kt:617-624` | Hide gateway mode; plain plan text | Audit |
| P2 | A11 | Shell | Plan radios and the EPF switch are not tied to their labels | High | monthly | S | 6 | `RazorpayBillingSheet.kt:205-214; CompanyFormSheet.kt:317-331` | selectable / toggleable rows | Audit |
| P2 | A17 | Shell | Ledger, branding text, report choice and join wage lost on rotation | Medium | weekly | S | 6 | `SalarySaathiApp.kt:293; BrandingSheet.kt:63-64; JoinRequestApprovalDialog.kt:50-53` | rememberSaveable | Audit |
| P2 | B12 | Owner | Declined advances show an amount due | Medium | weekly | S | 6 | `AdvancesExpensesScreen.kt:565-581` | Hide Due for rejected | Audit |
| P2 | B13 | Owner | Blank installment recovers the full advance next month; repayment prefilled with full balance | Medium | weekly | S | 6 | `AdvancesExpensesScreen.kt:885, 946, 1367` | Require installment; empty repayment | Audit |
| P2 | B14 | Owner | Raw codes and ISO dates remain (QUEUED, BANK_TRANSFER, TEST, 2026-12) | Medium | weekly | S | 6 | `EmployeeLedgerScreen.kt:210-369; PayrollScreen.kt:831-1109; BulkAttendanceRangeSheet.kt:182-206` | Use .label and formatIsoDateForDisplay | Audit |
| P2 | B16 | Owner | Bulk range review: no way back, no weekday, one-letter P/A chips | Medium | weekly | S | 6 | `BulkAttendanceRangeSheet.kt:203, 232, 249-261` | Edit selection; 'Sun, 14 Dec'; full words | Audit |
| P2 | B19 | Owner | New staff silently get the first branch, inside a collapsed section | Medium | weekly | S | 6 | `EmployeesScreen.kt:418, 421` | Require branch when >1 | Audit |
| P2 | B5 | Owner | Payroll totals (Gross, Reimb, Adv Rec) do not add up to Net Pay | High | monthly | S | 6 | `PayrollScreen.kt:366-374` | Add 'Other deductions'; spell out labels | Audit |
| P2 | B7 | Owner | Correction amounts need a minus sign but use a Number keyboard | High | monthly | S | 6 | `PayrollScreen.kt:894-896, 1005-1009` | Add to pay / Recover toggle | Needs device |
| P2 | C14 | Staff/Manager | Manager notification does not open the matching Approvals sub-tab | Medium | weekly | S | 6 | `SalarySaathiApp.kt:487-489; StaffPortalScreens.kt:1278` | requestedTabEvent | Audit |
| P2 | C16 | Staff/Manager | Expense 'Forward' has no busy state; double taps possible | Medium | weekly | S | 6 | `StaffPortalScreens.kt:1419-1429` | Disable while saving; onResult | Audit |
| P2 | C17 | Staff/Manager | Rejected or pending claim shows a green '+₹' | Medium | weekly | S | 6 | `StaffPortalScreens.kt:1052-1055` | Neutral colour by status | Audit |
| P2 | C19 | Staff/Manager | Settlement switch not tied to its label; label flips with state | Medium | weekly | S | 6 | `FinanceWidgets.kt:46-60` | toggleable row, fixed label | Audit |
| P2 | C20 | Staff/Manager | Bill photo path lost if the activity is recreated during camera | Medium | weekly | S | 6 | `StaffPortalScreens.kt:1705-1709` | rememberSaveable | Needs device |
| P2 | C3 | Staff/Manager | Advance request: 'installment' is the same as 'full'; request date can be backdated | High | monthly | S | 6 | `StaffPortalScreens.kt:2121-2127, 2169, 2108-2114` | Remove mode and date from the staff dialog | Audit |
| P2 | C5 | Staff/Manager | Gallery selfie and old GPS fix look the same as live ones | High | daily | M | 6 | `StaffPortalScreens.kt:838-850; LocationAndImageHelper.kt:58-68` | Gallery only after camera error; source and age pills | Audit |
| P2 | C8 | Staff/Manager | Manager approves a salary seeing only the net amount | High | monthly | S | 6 | `StaffPortalScreens.kt:1448-1469, 1541` | Reuse the payslip breakdown | Audit |
| P2 | C9 | Staff/Manager | Staff payslip: unlabelled amount, dense breakdown, draft looks final | High | monthly | S | 6 | `StaffPortalScreens.kt:1185-1203; SalarySaathiRepository.kt:405` | 'Take-home pay'; rows; 'Not final' | Audit |
| P2 | A6 | Shell | No single Settings place; sign-out next to the gear on Home | High | weekly | M | 4.5 | `DashboardScreen.kt:391-405, 569-663` | Settings screen (Phase 4, 2.2) | Audit |
| P2 | A18 | Shell | Reports cannot change month; 'Unreimbursed' includes unapproved claims | Medium | monthly | S | 4 | `ReportsAndLogsScreen.kt:83, 138, 158-165` | Month bar; split total | Audit |
| P2 | A20 | Shell | Two splash screens; colour flash; progress bar tracks nothing | Low | daily | S | 4 | `values-v31/themes.xml:5-6; SplashScreen.kt:64-161` | Remove the Compose splash | Audit |
| P2 | B15 | Owner | 'Pending' and 'Draft' both name the same salary state | Medium | monthly | S | 4 | `PayrollScreen.kt:421, 634; SalarySlipSheet.kt:252` | Use 'Draft' everywhere | Audit |
| P2 | B17 | Owner | Missing-attendance warning on Payroll has no names and no link | Medium | monthly | S | 4 | `PayrollScreen.kt:257-289` | List names; 'Open Attendance' | Audit |
| P2 | B18 | Owner | Salary slip sheet changes the global month; silent dismiss block; replaces draft without asking | Medium | monthly | S | 4 | `SalarySlipSheet.kt:77-80, 120, 154-159, 251-252` | Discard dialog; confirm replace | Audit |
| P2 | B20 | Owner | Unclear labels ('Empty', 'Show Cal'); unexplained red carry-forward line | Low | daily | S | 4 | `AttendanceScreen.kt:140, 213; PayrollScreen.kt:643-648` | Plain labels; one-line reason | Audit |
| P2 | B21 | Owner | Red delete icon on every staff row next to Edit | Low | daily | S | 4 | `EmployeesScreen.kt:364-371` | Delete only in the edit sheet | Audit |
| P2 | C10 | Staff/Manager | Payslips at the bottom of History, oldest first | Medium | monthly | S | 4 | `StaffPortalScreens.kt:1115-1175; SalarySaathiRepository.kt:408` | Newest first; latest payslip on top | Audit |
| P2 | C15 | Staff/Manager | Manager navigation split over two levels; 'Team' inside Approvals; jargon | Medium | daily | M | 4 | `SalarySaathiApp.kt:162-165; StaffPortalScreens.kt:1298-1335` | Bottom bar (Phase 4, 2.1) | Audit |
| P2 | C21 | Staff/Manager | Developer text: raw coordinates, 'Branded Payslip PDF', retention text | Low | daily | S | 4 | `StaffPortalScreens.kt:646, 889, 909, 1237, 1620, 1639; SalarySaathiViewModel.kt:850` | Plain words; address only | Audit |
| P3 | A1 | Shell | A user with no company gets the owner role, owner tour and 'Register' as the main action | High | first use | S | 3 | `SalarySaathiViewModel.kt:380-381; DashboardScreen.kt:185-229; OnboardingTourDialog.kt:55-90` | Neutral first screen; join and register equal | Confirmed |
| P3 | A21 | Shell | Jargon: raw role, 'Step-1', 'OT Multiplier', 'Attend', fallback email | Low | weekly | S | 3 | `DashboardScreen.kt:251; CompanyFormSheet.kt:62, 287; SalarySaathiApp.kt:157, 204` | Plain words | Audit |
| P3 | B4 | Owner | Payroll, finance and attendance dialogs close before the save answers (input lost on error) | High | monthly | M | 3 | `PayrollScreen.kt:466-512; AdvancesExpensesScreen.kt:439-464; AttendanceScreen.kt:389-417` | Use the onResult pattern from #11 | Audit |
| P3 | B6 | Owner | Adjust dialog hides the new net pay; advance recovery above the maximum is cut silently | High | monthly | M | 3 | `PayrollScreen.kt:937, 979; PayrollEngine.kt:427-430` | Preview new net; field error above max | Audit |
| P3 | C18 | Staff/Manager | Expense success message always says 'same-month payroll' | Low | weekly | S | 3 | `SalarySaathiViewModel.kt:990` | Build from settlementMonth | Audit |
| P3 | A15 | Design system | Custom themes can undo the contrast fixes | Medium | rare | S | 2 | `Theme.kt:206, 224, 256-287; AppearanceSettingsSheet.kt:763, 795` | Derive outline; block low contrast | Audit |
| P3 | A22 | Design system | Shape and spacing tokens defined but not used (211 literal shapes) | Low | daily | M | 2 | `Theme.kt:310-315; MinimalComponents.kt:52-58` | Phase 5 tokens; migrate in Phase 6 | Confirmed |
| P3 | A3 | Shell | Tour is about themes, not the first task; restarts on rotation | Medium | first use | S | 2 | `OnboardingTourDialog.kt:84-89, 134` | 3 task steps; rememberSaveable | Audit |
| P3 | A4 | Shell | Notification permission asked at sign-in, on top of the tour | Medium | first use | S | 2 | `SalarySaathiApp.kt:262-269` | Ask in context (Phase 4, J15) | Audit |
| P3 | A7 | Shell | Branches can be added but not viewed, renamed or removed | Medium | monthly | M | 2 | `DashboardScreen.kt:340; SalarySaathiApp.kt:1148` | Branch list in Settings | Audit |
| P3 | C12 | Staff/Manager | Unlinked profile still shows the full check-in form; Requests disabled with no reason | Medium | first use | S | 2 | `StaffPortalScreens.kt:652-665, 975, 996` | One empty state | Audit |
| P3 | C13 | Staff/Manager | Pending join shows raw role and no next step | Medium | first use | S | 2 | `DashboardScreen.kt:251; JoinCompanySheet.kt:330` | Waiting message (Phase 4, J2) | Audit |
| P3 | A2 | Shell | New owner with no staff gets no setup path; Home shows ₹0 and 'Calculate Payroll' | High | first use | M | 1.5 | `DashboardScreen.kt:446-477, 483` | First-run checklist | Audit |
| P3 | C22 | Staff/Manager | Company switcher under 48 dp, no button role; staff offered 'Register company' | Low | rare | S | 1 | `StaffPortalScreens.kt:476-553` | heightIn 48 dp; role | Audit |

Totals: P0: 6, P1: 15, P2: 30, P3: 14; all: 65

## 5. Areas with no finding

- **Typography:** all text uses the theme styles, and the in-app text size works through one scale.
- **Offline and slow saves:** these were covered by #13. They are not audited again here, but the offline banner is still not seen on a device.
- **Edge-to-edge and insets:** correct in the code. To be checked on a device in Phase 7.

## 6. Next step

[Phase 4](phase-4-redesign.md), section 7, maps each finding to a design decision or a Phase 6 fix.
