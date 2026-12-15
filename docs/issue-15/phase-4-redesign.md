# Issue #15 — Phase 4: redesigned product experience

> **Status:** this design uses the evidence from [Phase 1](phase-1-baseline.md), [Phase 2](phase-2-research.md) and the [Phase 3 register](phase-3-ux-audit.md). Section 7 maps each Phase 3 finding to this design or to a Phase 6 fix. Nothing here has been tested with users or on a device.

## 1. Design principles

1. **One structure for all roles.** Owner, manager and staff use the same pattern: a bottom bar for daily work and one Settings screen for everything else.
2. **Daily work first.** The first screen for each role answers "What must I do now?"
3. **Settings are not work.** Plan, branding, appearance, company details and sign-out move out of the daily screens.
4. **Small, reversible steps.** No change to the data model or Firestore rules for navigation and layout changes. Each decision that depends on a hypothesis is marked and can be undone.
5. **Keep what works.** Forms that stay open until saved, the confirmations, the offline banner, the slow-save message and the date format (from #11 and #13) do not change.

## 2. Navigation and information architecture

### 2.1 Before and after

| Role | Before (Phase 1) | After (proposed) |
|---|---|---|
| Owner | Bottom bar: Home, Staff, **Attend**, Finance, Payroll. Settings are cards on Home. Reports is a card on Home. | Bottom bar: Home, Staff, **Attendance**, Finance, Payroll. A **profile button** in each top bar opens **Settings**. Reports opens from the Payroll top bar. |
| Manager | Bottom bar with 2 items: Check-In (the whole staff screen with its 3 inner tabs), Approvals | Bottom bar with 4 items: **Today**, **Approvals**, **Requests**, **History**. Profile button → Settings. |
| Staff | No bottom bar. Top row: company switcher, bell, palette icon, sign-out icon. Segmented buttons: Check-In, Requests, History. | Bottom bar with 3 items: **Today**, **Requests**, **History**. Profile button → Settings. The company name stays in the top bar. |

Reasons:

- The Android guidance is 3 to 5 bar destinations and labels that are not cut short (Phase 2, section 6). The manager bar had 2 items, and the owner label "Attend" was shortened.
- With this change, a manager learns one structure: the staff structure plus Approvals.
- A sign-out icon next to the bell in the staff top row is easy to tap by mistake. It moves into Settings, and the confirmation stays.

Decision on the owner's 5 tabs: **keep 5** and use the full label. Combining Finance with Payroll would remove a tab, but it would mix two different jobs (paying out money today against month-end salary) and change many screens. This is a reversible decision. If the full label "Attendance" is cut short at 130% text on a 360 dp-wide screen (device check in Phase 7), use the label "Attendance" with `maxLines = 1` and a smaller label style for that screen size only.

### 2.2 Settings (new screen, all roles)

A full screen, opened from the profile button. It uses the same pattern as Reports and Ledger today: it replaces the content, and `BackHandler` returns to the previous tab.

| Group | Items | Roles |
|---|---|---|
| Account | Name and email, Sign out (with the existing confirmation) | All |
| Company | Current company; Switch company; Join another company; Register my own company | All |
| Company setup | Edit company, Add branch, Team invite code, Salary statement branding | Owner |
| Plan and billing | Plan and Razorpay | Owner |
| Appearance and help | Theme, fonts, text size; Show the guide again | All |
| Notifications | Permission state and a button to turn notifications on (see J15) | All |
| Language | Only if decision D2 (section 5) is yes | All |

All the items already exist as sheets. Settings only collects their entry points. No sheet changes.

### 2.3 Owner Home: a "today" screen

Home keeps only work items, in this order:

1. **Needs your action** (shown only when there is something): join requests, staff not marked today, attendance waiting for approval, expenses and advance requests waiting, payroll for last month not finished. Each row opens the right tab.
2. **Quick actions:** Add staff, Mark attendance, Give advance, Add expense.
3. **This month:** the existing metrics.
4. **Recent activity.**

The plan, Reports, Appearance and Branding cards move to Settings (2.2) and to Payroll (Reports).

### 2.4 Navigation implementation

Keep the current state-based navigation (tab index and flags in `SalarySaathiApp.kt`). Add Settings as one more full screen. Reason: moving to `NavHost` is a large architecture change, and the issue asks to avoid those unless they are needed. If Phase 3 finds Back or state-loss defects that the flag approach cannot fix, move to `NavHost` then.

## 3. User journeys

Each journey gives the start, the objective, the steps, what the system does, the decision points and the end states. "New" marks a step that changes.

### J1 — Owner: first launch to first staff member

| Part | Definition |
|---|---|
| Start | App installed, signed out |
| Objective | Register the company and add the first staff member |
| Steps | Splash (shorter: no fixed Compose delays, **new**) → Continue with Google → empty workspace → Register company → Home shows a short checklist: "Add your first staff member", "Share the invite code", "Mark today's attendance" (**new**) |
| System | Shows the company form; saves; selects the new company; shows the guide once |
| Decisions | Register a company or join one |
| Success | The company exists, and Home shows the checklist with step 1 done |
| Failure | Sign-in cancelled; save fails; offline |
| Recovery | Sign-in screen stays with the error text; the form stays open with the error (exists); offline banner (exists) |

### J2 — Staff: join a company

| Part | Definition |
|---|---|
| Start | Staff member has the invite code from the owner |
| Objective | Become a member and check in |
| Steps | Sign in → "Join a company" → enter the code → the company name is shown → send the request → **new**: a waiting screen that says "Waiting for <owner/company> to approve you", with Refresh and Cancel request |
| System | Looks up the code; writes the join request; the owner gets a notification |
| Decisions | Wrong company shown → change the code |
| Success | Owner approves → the Today screen opens |
| Failure | Wrong code; request declined; no Google account (**D1**) |
| Recovery | Code error inline (exists); declined → the reason and "Try another code" |

### J3 — Owner: approve a join request

Change: the request **does not open a dialog by itself** over the owner's current work. It appears at the top of "Needs your action" on Home and as a notification. Tapping it opens the existing `JoinRequestApprovalDialog`. Reason: an automatic dialog interrupts the task in progress (Phase 1, observation 11).

### J5 / J6 — Daily attendance

| Part | Owner (J5) | Staff (J6) |
|---|---|---|
| Start | Home → "N staff not marked today" | Today tab |
| Objective | Everyone has a status for today | My check-in is recorded |
| Steps | Attendance tab, today selected; mark each person, or "All present" (with the existing confirmation) | One button: "Check in" → selfie → location → confirm |
| System | Saves the marks; the counter on Home goes down | Saves; status "Waiting for approval" |
| Success | Counter at 0 | Status "Approved" on Today; notice when approved |
| Failure | Offline; save error | Permission denied; GPS off; rejected |
| Recovery | Offline banner, slow-save message (exist) | Reason and "Open settings" (exists); rejected → the reason and "Check in again" |

### J8 / J9 — Advance and expense requests

Start: staff Requests tab. Steps: choose "Ask for an advance" or "Claim an expense" → form → send. System: the request is shown in Requests with a status, and the owner (or manager for expenses) sees it in "Needs your action". Success: approved → status changes, notice to staff. Failure: declined → the reason is shown on the request. No other change is proposed until Phase 3 results are in.

### J10 — Owner: month-end payroll

Start: Payroll tab, or the Home row "Payroll for <month> not finished". Steps: choose the month → Generate → check the totals → Approve (one or all, with confirmations) → Mark paid → Send payslips. Decisions: recalculate (confirmation exists), custom slip. Success: all records paid, payslips opened in WhatsApp. Failure: offline, save error. Recovery: the existing error and slow-save messages. **New:** Reports opens from the Payroll top bar, because the EPF summary and the delivery logs belong to payroll work.

### J15 — Notifications

Change: do not ask for the permission at sign-in. Ask when there is a reason:

- Staff: after the first check-in or the first request — "Get a notice when your request is approved?"
- Owner or manager: when the first item arrives that needs approval.
- Always: from Settings → Notifications.

Reason: Android guidance (Phase 2, section 6).

### J17 — Sign out and switch company

Both move to Settings for all roles. The company name in the top bar stays tappable, so switching takes the same number of taps as today.

Journeys J4, J7, J11–J14 and J16 do not change in this draft. Phase 3 findings can add changes.

## 4. Visual design direction

The visual system is already consistent in colour and type: no hard-coded font sizes, raw colours only in the calendar (Phase 1, section 7). This phase does **not** propose a new look. Phase 5 does these things:

- Shape tokens: replace 11 corner sizes with 4 (small 8 dp, medium 12 dp, large 16 dp, full).
- Calendar status colours become theme tokens, so they follow the dark mode and the colour themes.
- One top bar pattern for all roles: title or company name, bell, profile button.
- 48 dp calendar cells.

## 5. Decisions that need the maintainer

These have the most user value, but they also have the most effort and risk. They depend on hypotheses that this study could not test.

| # | Decision | Value | Effort and dependencies | Proposal |
|---|---|---|---|---|
| D1 | Add phone number + OTP sign-in (Firebase Phone Auth), in addition to Google | Staff without a Google account can join (O1) | Medium. Firebase console set-up, SMS cost, App Check, account linking for existing users, Firestore rules check | **Decided: not in #15.** Raise it on the issue as an open product decision for the maintainer. |
| D2 | Move all UI text to `strings.xml` and add Hindi | Users who prefer Hindi (O2) | Large. About 300 strings; a native speaker must review the Hindi; text length changes the layouts | **Decided: move the text to `strings.xml` in #15. No Hindi until a native speaker can review it.** The Language item in Settings (2.2) is not added yet. |
| D3 | Leave management, statutory filing, web client | Competitor parity | Large; new product areas | Out of scope for #15. Record as product opportunities. |

## 6. Features: add, change, remove

| Feature | User problem | Value | Complexity | Priority |
|---|---|---|---|---|
| Settings screen (2.2) | Settings mixed with daily work; sign-out easy to tap | Clear place for set-up; fewer mistakes | M | High |
| Bottom bar for staff and manager (2.1) | Different structure for each role; 2-item bar | One pattern to learn | M | High |
| "Needs your action" on owner Home (2.3) | Owner must check each tab for pending work | Fewer taps for daily work | M | High |
| Join request on Home, not an automatic dialog (J3) | Interrupts the task in progress | Owner controls when to decide | S | Medium |
| Notification permission in context (J15) | Prompt before the user knows why | More people allow it, fewer deny | S | Medium |
| Join waiting screen (J2) | Staff do not know what happens after "Send" | Less confusion, fewer repeat requests | S | Medium |
| First-run checklist on Home (J1) | A new owner does not know the next step | Faster first success | S | Medium |
| Shorter splash (J1) | About 1 s of wait on each cold start | Faster start | S | Low |
| Reports from Payroll (J10) | Reports are a Home card, away from payroll | Easier to find | S | Low |
| Remove: sign-out icon and palette icon from the staff top row | Easy to tap by mistake; unclear icon | Fewer mistakes | S | (part of Settings) |

Nothing is removed without a new place to reach it.

## 7. Phase 3 findings: how this design covers them

Source: the register in [phase-3-ux-audit.md](phase-3-ux-audit.md) (65 findings).

| Group | Findings | Where it is handled |
|---|---|---|
| Navigation and structure | A6, C15, A21 ("Attend") | Section 2.1 (bottom bars) and 2.2 (Settings) |
| First use | A1, A2, A3, C13, C12 | J1 (checklist), J2 (neutral first screen, join and register with equal weight, waiting screen, unlinked-profile empty state), shorter task-based tour |
| Interruptions and permission | A5, A4 | J3 (join request on Home), J15 (permission in context) |
| Owner Home | A8, A9, A10 (Home pill) | Section 2.3: today's count uses today's date; "Net pay" caption and "Not calculated yet"; no Test pill |
| Billing | A10, A11 | Settings → Plan and billing shows the plan in plain words. Test/Live mode is hidden from owners. Radios become `selectable` rows. |
| Branches | A7 | Settings → Company setup gets a branch list (rename). Delete is not added: staff records point to branches. |
| Manager | C6, C8, C14, C16 | Approvals tab: older pending items, salary breakdown, open the right sub-tab, busy state on Forward |
| Staff money | C9, C10, C17, C18 | History: latest payslip first, labelled "Take-home pay", drafts marked "Not final"; neutral colour for pending and rejected claims; correct message |
| Check-in | C11, C4, C5 | Today tab: GPS fetched automatically, numbered steps; time read-only. C5 (photo source and location age) needs new stored fields; see below. |
| Risky defaults (P0) | B1, B2, B3, B13, B19 | Phase 6, first. Pattern in [Phase 5](phase-5-design-system.md), section 3.1. |
| Save closes too early | B4, C7, C16 | Phase 6: the `onResult` pattern from #11 |
| Money shown without its parts | B5, B6, B8, B9, B10, B12, A18 | Phase 6: totals that add up, separate money-in and money-out, real recovery plan |
| Staff money input | C2, C3 | Phase 6: staff cannot choose "Deduct"; the advance dialog drops the mode and date that the owner sets |
| Privacy | C1 | Phase 6, first: filter payslips to the user's own |
| Attendance trust | B11, C4 | Phase 6: chips disabled on rows waiting for approval; time read-only for staff |
| Developer text and labels | B14, B15, B20, C21, A21 | Phase 6: `.label`, date formatter, "Draft" everywhere, plain words; done together with the move to `strings.xml` (D2) |
| Accessibility and contrast | A13, A14, A16, A12, A11, C19, C22, A15 | Phase 5 (tokens, calendar) and Phase 6 (roles, `toggleable`) |
| State loss | A17, C20, A3 | Phase 6: `rememberSaveable` |
| Payroll forms | B6, B7, B16, B17, B18 | Phase 6 |
| Other | B21, A20 | Phase 6: delete only inside the edit sheet; one splash |

Not done in #15, with the reason:

| Finding | Reason |
|---|---|
| A19 (sign-out with unsent writes) | Only a device can confirm it. Phase 6 adds the cheap guard (`waitForPendingWrites` with a time limit, and a warning). If the device test shows no loss, the guard stays as a safety check. |
| C5 (photo source and location age) | Needs new fields in the attendance record and in the Firestore rules. It is a data-model change and goes to a separate issue. Phase 6 only stops offering the gallery before the camera fails. |
| A15 (custom-theme contrast) | Rare. Recorded for a later change. |
