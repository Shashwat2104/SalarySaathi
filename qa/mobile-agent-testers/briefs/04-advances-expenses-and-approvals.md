# Feature Brief 04: Advances, Expenses & Approval Workflows

## Target Screens
- `AdvancesExpensesScreen` (`nav_finance` / `rail_finance`)
- Disburse Advance dialog/sheet
- Manual Repayment dialog
- Submit Expense dialog/sheet (category, date picker, amount, optional receipt)
- Pending Approvals sections (`OWNER` & `MANAGER`)

## Starting Conditions
- Signed into a staging `[QA-TEST]` company as `OWNER` with at least 1 active `[QA-TEST]` staff member.

## Workflows to Explore
1. **Disburse Advance & Validation**:
   - Open Disburse Advance form and test validation with empty amount, `0`, or negative numbers.
   - Disburse a synthetic advance of `₹500` to `[QA-TEST] Raju Daily`, testing recovery modes (`FULL_NEXT_PAYROLL`, `FIXED_INSTALLMENT`, `MANUAL`) and Date Picker selection.
   - Confirm outstanding advance balance updates on the card and in Employee Ledger.
2. **Manual Advance Repayment**:
   - Record a partial manual repayment (e.g., `₹200`) and verify remaining balance reduces accurately to `₹300`.
   - Test entering a repayment higher than remaining balance to verify boundary validation.
3. **Expense Submission & Categories**:
   - Submit a synthetic expense (`FUEL` or `TOOLS`, amount `₹350`, description `[QA-TEST] Site fuel`, date via Date Picker).
   - Verify expense appears in the list with correct status badge and amount formatting.
4. **Approval & Rejection Paths**:
   - Where pending staff/manager requests exist, test Approve and Reject (with rejection reason) and verify status badges update immediately.

## Edge Cases
- Switching between Advances and Expenses sub-tabs rapidly (`malik`).
- Dark mode contrast on status chips (`PENDING_OWNER`, `APPROVED`, `REJECTED`, `SETTLED`).
- Large ₹ amounts (`100000`+) formatting without clipping at 1.3x and 2.0x text scale.

## Safety Guards
- Use synthetic `[QA-TEST]` descriptions and small dummy INR amounts only.
