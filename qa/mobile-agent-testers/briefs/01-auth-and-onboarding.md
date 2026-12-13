# Feature Brief 01: Authentication, Splash & Workspace Onboarding

## Target Screens
- `SplashScreen`
- `AuthScreen` (`google_sign_in_button`)
- `DashboardScreen` (empty company state & company switcher)
- `CompanyFormSheet` (Register Company / Edit Company)
- `JoinCompanySheet` (Lookup Join Code & Submit Join Request)
- `JoinRequestApprovalDialog`

## Starting Conditions
- App launched fresh (`com.aistudio.salarysaathi.kmpvqr`).
- Staging Google test account signed into the Android emulator (or unauthenticated for Auth-error boundary testing).

## Workflows to Explore
1. **Splash Transition**: Verify animated logo, `Smart Payroll & Staff Ledger` tagline, and clean transition without crash or stuck progress spinner.
2. **Google Sign-In Flow**:
   - Inspect Auth screen readability, feature card spacing, and `Continue with Google` touch target.
   - Trigger Credential Manager sign-in. Also test cancelling the Google account chooser once to confirm loading indicator resets cleanly and retry works.
3. **Register New Staging Company**:
   - Open Register Company sheet, attempt saving with blank required fields (company name, business type, phone) to check validation.
   - Enter synthetic details: Name `[QA-TEST] Horizon Works`, Business Type `Construction`, Phone `9000000001`, Head Office branch `[QA-TEST] Main Site`.
   - Confirm company is created, appears in switcher, and generates a Join Code (`SS...`).
4. **Join Company Lookup Validation**:
   - Open Join Company sheet, enter an invalid join code (e.g. `INVALID999`) and confirm clear error feedback without crash.
5. **Session Persistence & Sign-Out**:
   - Background and reopen app to verify authenticated session persists.
   - Test Sign Out and verify return to `AuthScreen` without stale company data flashing.

## Edge Cases
- Very long company names (80+ chars) on narrow screen (`anna`) and 200% font scale (`grace`).
- Dismissing sheets via Android hardware/gesture Back button.
- Flaky network (`kenji`) during company creation or join-code lookup.

## Safety Guards
- Only create/edit companies prefixed with `[QA-TEST]`.
- Do not expect email/password registration or password reset — SalarySaathi uses Google Sign-In only.
