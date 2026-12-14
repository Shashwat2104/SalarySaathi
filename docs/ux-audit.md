# UX audit and fixes (issue #11)

This document records the end-to-end UX audit of SalarySaathi, the fixes in this change, how they were tested, and what is still open.

## 1. Product diagnosis

SalarySaathi helps small Indian businesses run payroll. It has three roles:

- **Owner:** runs the company, staff, attendance, advances, expenses and payroll.
- **Manager:** approves team attendance, expenses and salaries for the staff assigned to them.
- **Staff:** checks in with a selfie and GPS, claims expenses, asks for advances and sees payslips.

The core flows are sound. The main problems were in how the app handles failure and risk:

1. **Lost input.** Most sheets and dialogs closed as soon as the user tapped Save, before the server answered. If the save failed, the user saw a snackbar and had to type everything again.
2. **Silent money changes.** Recalculate, Approve all and bulk attendance changed many records with one tap and no confirmation.
3. **False status.** WhatsApp sharing was logged as "Sent" or "Delivered" when the app only opened WhatsApp. The app cannot know if the user tapped Send.
4. **Accessibility gaps.** Input borders had 1.47:1 contrast, date fields read as "disabled" in TalkBack, calendar status was colour only, and several targets were under 48dp.
5. **Developer text shown to users.** For example "Add RAZORPAY_TEST_KEY_ID in Secrets", raw enum names ("MISCELLANEOUS") and ISO dates ("2026-12-14").

## 2. Audit method

- Three read-only code audits: (A) app shell, auth, dashboard, sheets and reports; (B) owner core screens; (C) staff and manager portal plus the design system. They produced 70 findings with file and line evidence.
- A run on a real phone (OPPO CPH2625, Android 15, 1080×2412) against the Firebase emulators with seeded demo data (owner, manager and staff accounts). Before and after screenshots were taken from the same data.

Priority levels: **Must** = data loss, money risk, false records or a blocked user. **High** = clear accessibility or usability failure. **Enhancement** = polish.

## 3. Findings and what changed

### Must fix (all fixed)

| ID | Problem | Fix |
|----|---------|-----|
| A2, B6, B15, C2 | Company, branch, join, staff, salary slip, expense and advance forms closed before the save finished, so an error lost the input. | ViewModel save functions take `onResult: (String?) -> Unit`. Forms stay open, disable Save while saving, show the error inline and close only on success. |
| B1 | Recalculate replaced manual adjustments without warning. | Confirmation that says adjustments will be replaced. |
| B3 | "All Present" / "Weekly Off" changed a day for all staff with one tap. Existing marks that are not approved were replaced. | Confirmation with the date, the staff count and which existing marks are kept. |
| B2, A1 | WhatsApp hand-off was logged as SENT or DELIVERED. Past months then showed a disabled "Sent". | The app logs QUEUED, shown as "Opened in WhatsApp". "Send again" stays enabled. Reports retry never writes DELIVERED. |
| A3 | After the user edited the join code, the request could go to the company found earlier. | Editing the code clears the result. Send is enabled only when the found code matches the typed code. |
| A4 | Razorpay Test/Live switch had no confirmation. | Confirmation; the Live text says it charges real money. |
| A5 | Join request Decline had no confirmation; the wage was prefilled with 800/18000. | Decline confirmation; the wage starts empty and must be valid. |
| C1 | Camera and location permission had no reason and no way out after a permanent deny. | A short reason is shown, and an "Open settings" button appears after a permanent deny. |

### High impact (fixed)

| ID | Problem | Fix |
|----|---------|-----|
| C8 | Input border colour was 1.47:1 on white (WCAG 1.4.11 needs 3:1). | Outline colours changed in every built-in theme: light 4.83:1, dark 3.70:1, Warm Sand 3.98:1, Forest 3.56:1, Ocean 3.65:1. |
| C9 | Neutral status pill text was 4.39:1. | Uses `onSurface`. |
| A10, C19 | Section headers were not announced as headings; the header action was about 28dp. | `heading()` semantics and a 48dp target. |
| C12 | Disabled cards looked tappable. | Disabled cards are drawn at 50% opacity. |
| C7 | Date and time fields used `enabled = false`, so TalkBack read them as disabled. | Read-only fields with a button role and a "Choose …" click label. |
| C10 | Calendar status was colour only. | Each day has a description such as "13 December 2026, today, present". |
| B5, C14 | Approve all, and manager approval of attendance and salary, had no confirmation. | Confirmations that name the person, amount and month. |
| B22 | UPI was preselected when marking a salary paid. | No preselection; Confirm stays disabled until a method is chosen. |
| B7 | A new staff ID came from `size + 1` and could repeat an existing ID. This also applied to staff added by approving a join request. | One shared `nextEmployeeNumber()` (highest number + 1) used for both paths. |
| B8 | The overtime dialog silently marked unmarked staff Present and silently clamped hours. | The dialog says so; invalid hours show a field error. |
| B12, B13, B20 | Amount prefills dropped paise (`toInt`) or showed "5000.0"; a blank amount became 0. | Exact prefill without ".0"; an invalid amount shows an error. |
| B14 | Save was possible while the receipt image was still compressing. | Save is disabled and shows "Preparing receipt…". |
| B11, B23, A9 | Switches and radio buttons were not tied to their labels; colour swatches were 28dp. | `toggleable` / `selectable` rows with roles; 48dp swatch targets with descriptions. |
| B4 | Four equal buttons on each payroll card; WhatsApp shown on drafts. | One filled button per card; WhatsApp hidden on drafts; buttons wrap at large text sizes. |
| C4, C16 | PDF errors were swallowed; raw exception text and an "emulator" message were shown. | Plain, actionable messages; failures are logged. |
| C5, C6 | "Submit Attendance" was disabled with no reason; the check-in error was not announced. | The reason is shown under the button; errors use a polite live region. |
| A22 | System Back on any tab closed the app. | Back returns to Home first. |
| A12, A11 | Billing showed developer text about secrets; a pending payment showed as an error. | Plain wording ("Not set up"); pending uses the warning colour. |
| — | At 130% font size, the payroll totals ran together and the card buttons were cut off ("Mark …", "Pay…"). Found on the phone. | The totals and buttons wrap to the next line. |

### Enhancements (fixed)

C11 tabs wrap instead of clipping · C15 readable dates and labels ("10 Dec 2026", "Miscellaneous") · C17 no "->" in text · C18, A8 `rememberSaveable` for form and tab state · A6 snackbars on the Reports screen · A14 join dialog buttons disabled while busy · A17 "saved privately to your account" corrected to "Saved on this device only" · A20 unread notifications announced · A25 an outside tap no longer marks the tour completed · B16 shorter "Salary slip for one person" label.

The shared `ConfirmActionDialog` had a bug: after an error, its buttons stayed disabled and the dialog could not be closed. It now resets when `errorMessage` changes.

## 4. Design system notes

- Use `ConfirmActionDialog` for every destructive, bulk or money action. Pass `isProcessing` and `errorMessage`.
- Forms that save use the `onResult` pattern: keep the form open, disable Save while saving, show `FieldValidationText` on error and close on `null`.
- `outline` is for input borders and needs 3:1 contrast. Use `outlineVariant` for decorative hairlines.
- Show enum `.label` values, never `.name`. Show dates as "d MMM yyyy".
- Interactive rows use `toggleable` / `selectable` with a role, and the inner control gets `onClick = null`.
- Action rows that can grow at large font sizes use `FlowRow`.

## 5. Testing evidence

| Check | Result |
|-------|--------|
| `:app:compileDebugKotlin`, `:app:assembleDebug` | Pass |
| `:app:testDebugUnitTest` (Firestore and Auth emulators with the real rules) | 59 of 59 pass, including the new `SaveResultCallbackEmulatorTest` and `NextEmployeeNumberTest` |
| Independent code review of the diff | 2 high and 3 medium findings (forms stuck in "saving" on early returns, a double save in the branding sheet, swipe-dismiss during a save, a staff ID repeat on join approval, and a reset of the saving flag on live updates). All are fixed. |
| On the phone, owner | Recalculate, bulk attendance and Live switch confirmations show (Approve all was not tapped on the phone); Mark Paid Confirm is disabled until a method is chosen; drafts have no WhatsApp button; a new staff member saved and got a unique ID; an empty staff form stayed open with inline errors; Back on a tab returns to Home |
| On the phone, manager | Salary approval asks first; after confirming, the dialog closed and the pending list went from 4 to 3; dates and categories are readable |
| On the phone, staff | Permission reason shows; after a permanent deny, "Open settings" opens the app's permission screen; Submit gives its reason ("Take a selfie first.") |
| Font scale 130% | Payroll totals and card buttons wrap; nothing is cut off |

`firestore.rules` did not change, so the rules test suite was not run again.

**Not tested:**
- A full TalkBack walkthrough. The semantics were checked in the accessibility tree only.
- Light theme on the phone. The phone was in dark mode.
- A server failure while a form is open. This is covered by the new unit test for the callback, not on the phone.

## 6. Outstanding issues

- **Fixed header at large text.** On the payroll screen at 130% font size, the month bar, warning, buttons and totals stay fixed and take about 65% of the screen. They should scroll with the list.
- **ISO date inside date fields.** Date picker fields still show "2026-12-14" as their value.
- **Staff ID after a permanent delete.** If the highest-numbered person is deleted permanently, the next person gets that number again. A company-level counter would stop this.
- **Not done:** A13 (a notification stream error shows an empty list), A15 (plan tier can be changed for free in the company form; needs a product decision), A7, A16, A18, A19, A21, A23, A24, A26–A28, B9, B10, B17–B19, B21.

## 7. Future opportunities

- Hindi (and other Indian language) strings (C3). Most users are small-shop staff.
- A camera option for expense bills, not only the gallery (C13).
- Move shape and button-height literals (185 `RoundedCornerShape` uses, buttons of 44–50dp) into `MaterialTheme.shapes` and shared button styles.
- A payment provider callback to confirm WhatsApp or payment delivery, instead of local "opened" status.
