# Feature Brief 02: Staff Directory, Ledger & Two-Mode Staff Deletion

## Target Screens
- `EmployeesScreen` (`nav_staff` / `rail_staff`)
- Add/Edit Staff modal form
- `EmployeeLedgerScreen` (secondary full-screen route with BackHandler)
- Delete Staff confirmation dialog (Keep financial history vs Delete fully)

## Starting Conditions
- Signed into a staging `[QA-TEST]` company as `OWNER`.

## Workflows to Explore
1. **Add Daily-Wage Staff**:
   - Attempt to submit an empty staff form to check required field validation.
   - Enter invalid values (e.g., negative wage or non-numeric text) and check error handling.
   - Create synthetic daily staff: `[QA-TEST] Raju Daily`, Mobile `9000000011`, Type `DAILY`, Daily Wage `650`, OT Rate `90`.
2. **Add Monthly-Salary Staff**:
   - Create synthetic monthly staff: `[QA-TEST] Meera Monthly`, Mobile `9000000012`, Type `MONTHLY`, Monthly Salary `18500`, toggle EPF applicable on/off and verify form updates clearly.
3. **Search, Filter & Edit**:
   - Search by name and test a query with zero matches to inspect the empty state.
   - Edit `[QA-TEST] Raju Daily` wage from `650` to `700`, save, and verify updated wage persists across tab switches.
4. **Employee Ledger & Back Navigation**:
   - Tap a staff member to open `EmployeeLedgerScreen`.
   - Verify attendance, advance, expense, and payslip sections render cleanly.
   - Press Android Back button and verify clean return to `EmployeesScreen` (must not exit the app).
5. **Two-Mode Delete Staff (Synthetic Records Only)**:
   - On `[QA-TEST] Meera Monthly`, open Delete Staff dialog and verify both options are clearly explained:
     - **Keep previous financial history** (archives/removes active staff while retaining ledger/payroll records).
     - **Delete fully** (removes staff and linked records).
   - Test deleting a freshly created `[QA-TEST]` record and verify list updates cleanly.

## Edge Cases
- Switching between `DAILY` and `MONTHLY` employment types mid-form.
- Long staff names and ₹ currency formatting at 200% font scale (`grace`) and RTL (`layla`).
- Double-tapping Save on flaky network (`kenji`).

## Safety Guards
- **NEVER** delete any employee not prefixed with `[QA-TEST]`.
