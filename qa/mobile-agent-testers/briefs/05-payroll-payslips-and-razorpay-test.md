# Feature Brief 05: Payroll Calculation, PDF Payslips & Razorpay TEST Mode

## Target Screens
- `PayrollScreen` (`nav_payroll` / `rail_payroll`)
- `RazorpayBillingSheet` (from Dashboard)
- `ReportsAndLogsScreen` (secondary full-screen route with BackHandler)

## Starting Conditions
- Signed into a staging `[QA-TEST]` company as `OWNER` with synthetic attendance/advances/expenses recorded for the selected month.
- Company Razorpay environment **MUST remain `TEST`**.

## Workflows to Explore
1. **Generate Draft Payroll**:
   - Select the current month and tap Generate/Calculate Payroll.
   - Verify each active `[QA-TEST]` staff member displays payable days, gross earnings, approved reimbursements, advance recovery, deductions, and net payable cleanly.
2. **Manual Payroll Adjustment & Approval**:
   - Apply a synthetic bonus or deduction adjustment with a reason (`[QA-TEST] QA bonus check`) and verify Net Payable recalculates accurately.
   - Approve the draft payroll period and verify status updates from `DRAFT` -> `APPROVED`.
3. **Mark Salary Paid & Current-Month Payslip Resend**:
   - Mark one `[QA-TEST]` record paid via `CASH` or `UPI`.
   - Verify PDF payslip generation succeeds without crashing.
   - Verify that for the current month, the **Resend Payslip** option is visible and interactive.
   - If tapping WhatsApp share, verify Android share/chooser or missing-app feedback handles gracefully and **immediately cancel** — never dispatch an external message.
4. **Reverse Record (Synthetic Only)**:
   - Test reversing a `[QA-TEST]` payroll record with a reason and verify immutable audit trail entry in `ReportsAndLogsScreen`.
5. **Razorpay Billing Sheet (TEST Mode Inspection Only)**:
   - Open `RazorpayBillingSheet`, confirm `TEST` mode badge and key status indicator are clear.
   - Verify switching/UI controls are readable in Dark Mode and 200% font scale.

## STRICT SAFETY GUARDS
- **NEVER** switch Razorpay environment to `LIVE`.
- **NEVER** enter real bank, card, or UPI credentials.
- **NEVER** complete a real financial payout or send real WhatsApp messages.
