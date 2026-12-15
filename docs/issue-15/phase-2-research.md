# Issue #15 — Phase 2: product and user research

This document records what is known about the users of SalarySaathi, how the app compares with similar apps, and which platform rules apply. It builds on the map in [phase-1-baseline.md](phase-1-baseline.md).

## 1. Evidence labels

Each statement has one of these labels:

- **Verified (primary):** from an official source, such as Android or W3C documentation, or from the SalarySaathi code.
- **Vendor claim:** from a competitor's own website, help pages or store listing. It was not tested.
- **Secondary:** from news, review sites or aggregators. It was not checked against the original source.
- **Hypothesis:** a reasoned guess. It must be tested with real users before it counts as a finding.

## 2. Limits of this research

- No real users were interviewed or observed. No analytics, store reviews or support tickets for SalarySaathi are available.
- The competitor apps were **not installed or used**. All competitor data comes from their websites, help pages and review listings. The issue asks to "inspect actual competing applications wherever possible". That is still open (section 9).
- Each statement about SalarySaathi users is therefore a **hypothesis** until Phase 7 user validation, or until the maintainer confirms it.

## 3. Target audience and segments

| Segment | Description | Label |
|---|---|---|
| Owner | Owner of a small Indian business (shop, workshop, restaurant, small office, contractor) with a small team, paid daily or monthly. Runs payroll on a phone. | Hypothesis (from the app's features: daily wage and monthly salary, advances, WhatsApp payslips, rupees, EPF summary) |
| Manager | Supervisor or senior staff member who approves the attendance and expenses of a team. Also checks in as staff. | Verified (code): `WorkspaceRole.MANAGER` |
| Staff | Worker who checks in with a selfie and GPS, asks for advances, claims expenses and reads payslips. Often less comfortable with technology than the owner. | Role verified (code); the comfort level is a hypothesis |

Context for the Indian market:

- In the IAMAI–Kantar "Internet in India 2024" study, 57% of internet users prefer to use the internet in Indian languages, and Hindi is the most preferred. News reports do not agree on whether the 57% applies to all users or to urban users only. — Secondary ([Business Standard](https://www.business-standard.com/india-news/use-of-indian-languages-key-for-internet-access-in-india-report-124031000395_1.html), [Statista](https://statista.com/statistics/1459294/india-internet-access-by-language), [Entrepreneur India](https://india.entrepreneur.com/news-and-trends/internet-users-in-india-set-to-cross-900-mn-led-by-indic/485634))
- SalarySaathi has no translations. All its text is in English (Phase 1, section 7). — Verified (code)

## 4. Jobs to be done (hypotheses)

| Role | Job | Today in SalarySaathi |
|---|---|---|
| Owner | "At month end, pay each person the correct amount, quickly and without arguments." | Payroll tab: generate, approve, pay, payslip |
| Owner | "Every morning, know who came to work." | Home card "N staff unmarked today" → Attend tab |
| Owner | "Give an advance today and get it back from later salaries without doing the maths myself." | Finance tab + payroll recovery |
| Owner | "Show staff proof of what they were paid and why." | Payslip PDF, WhatsApp hand-off |
| Staff | "Mark my attendance in a few seconds when I arrive." | Check-In tab: selfie + GPS |
| Staff | "Know how much I will get and why something was cut." | History tab, payslips |
| Staff | "Ask for money before payday without an awkward talk." | Requests tab: advance request |
| Manager | "Clear my team's approvals quickly." | Approvals tab |

## 5. Competitor comparison

All the rows below are **vendor claims or secondary sources**. They were not tested in the apps.

| Capability | SalarySaathi (verified, code) | PagarBook | SalaryBox | OkStaff (OkCredit) | Zoho Payroll |
|---|---|---|---|---|---|
| Selfie / GPS attendance | Yes (selfie + GPS) | Yes, selfie or location; face biometric on a paid tier | Yes, selfie, geofence, GPS tracking | Daily attendance (method not stated) | Through Zoho People |
| Salary calculation, advances | Yes | Yes, with allowances, deductions, loans | Yes, with overtime, loans | Yes, with advances and bonuses | Yes |
| Statutory deductions (PF, ESI, PT) | EPF summary in Reports only | PF, ESI, PT, LWF (vendor claim) | PF, ESI, LWF, TDS (listing) | Not stated | Yes, its main strength |
| Leave management | No | Not stated in the sources | Yes, leave tracker and requests | Not stated | Through Zoho People |
| Sign-in | Google account only | Not confirmed | Mobile number + 6-digit OTP (on WhatsApp), then a 4-digit PIN | Mobile number + OTP | Not checked |
| Payment notice to staff | WhatsApp hand-off (the app opens WhatsApp) | SMS / notice "in the language he reads" (vendor claim) | Not stated | Automatic WhatsApp; SMS to staff without a smartphone | Not stated |
| UI language | English only | Not confirmed | No Hindi UI found | English UI; Hindi SMS | Not checked |
| Web / desktop | No | Yes, Android, iOS and desktop | Yes, app and web | Not stated | Yes, web first |
| Price model | Plan tiers through Razorpay | Per staff per year (sources do not agree) | Free with in-app tiers by headcount | Free (vendor claim) | Free for up to 10 employees in India |

Sources: [PagarBook](https://pagarbook.com/), [PagarBook on Capterra](https://www.capterra.com/p/228217/PagarBook/), [SalaryBox on the App Store](https://apps.apple.com/app/id1561227180), [SalaryBox on Capterra](https://www.capterra.com/p/253334/SalaryBox), [SalaryBox staff log-in help](https://salarybox.in/resources/help-center/getting-started-as-a-staff/), [OkStaff FAQ](https://okcredit.in/blog/what-is-okstaff-how-to-use-okstaff), [OkStaff features](https://okcredit.in/blog/okstaff-best-staff-management-salary-management-app), [Zoho Payroll for small business](https://www.zoho.com/in/payroll/payroll-software-for-small-business/).

### 5.1 What the comparison shows

1. **Sign-in is the clearest difference.** The two consumer-style competitors with documented sign-in (SalaryBox, OkStaff) use a mobile number and OTP. SalarySaathi needs a Google account. For staff with a shared or basic phone, or without a Google account, this may block the join journey (J2). — Hypothesis, high impact
2. **Staff without a smartphone.** OkStaff sends SMS to staff without a smartphone. SalarySaathi has no path for them, except the owner marking attendance. — Vendor claim / Hypothesis
3. **Feature parity on the core loop.** Attendance with selfie and GPS, salary calculation, advances and payslips are present in all the apps. SalarySaathi does not need new core features to compete. Its gaps are access (sign-in, language) and clarity. — Hypothesis
4. **Leave and statutory compliance** are larger product decisions. They are out of scope for a UX change and are recorded as opportunities only.
5. **Language.** No competitor was confirmed to have a full Hindi UI. Language support is still a likely advantage, given the 57% figure in section 3. — Hypothesis

## 6. Android platform conventions

| Rule | Source | SalarySaathi today |
|---|---|---|
| A navigation bar holds 3 to 5 destinations of equal importance. Avoid long labels: they do not truncate or wrap well. | Verified (primary): [Compose navigation bar](https://developer.android.com/develop/ui/compose/components/navigation-bar), [Layout and navigation patterns](https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns?hl=en) | Owner: 5 tabs; "Attendance" is shortened to "Attend". Manager: 2 tabs (under the minimum of 3). Staff: no bar, inner tabs. |
| Ask for the notification permission in context. Explain why first. You can wait until the user knows the app. | Verified (primary): [Notification runtime permission](https://developer.android.com/guide/topics/ui/notifiers/notification-permission) | The app asks as soon as the user signs in (`SalarySaathiApp.kt`, lines 262–273). |
| Make touch targets at least 48 × 48 dp. | Verified (primary): [Google accessibility help, touch target size](https://support.google.com/accessibility/android/answer/7101858) | The attendance calendar cells are 43 dp wide (#13). |
| WCAG 2.2 SC 2.5.8 (AA): targets at least 24 × 24 CSS px. CSS px and dp are not formally the same unit. | Secondary (summary of W3C; check the W3C text): [Deque](https://docs.deque.com/devtools-mobile/2024.9.18/en/android-touch-target-spacing) | Passes (#13) |
| Per-app language: Android 13+ has a system setting for each app's language. AGP 8.1+ can generate `localeConfig`. `AppCompatDelegate.setApplicationLocales` covers older versions. | Verified (primary): [Per-app language preferences](https://developer.android.com/guide/topics/resources/app-languages) | Not used. 4 strings in `strings.xml`; about 300 literals in Kotlin. |
| Edge-to-edge, insets | Not checked against a source in this pass (Android 15 makes edge-to-edge the default for apps that target SDK 35+) | Done (`enableEdgeToEdge()`, `safeDrawing`) |

## 7. Accessibility expectations

- Target: WCAG 2.2 AA where it maps to Android, plus Android's 48 dp target guidance.
- Already fixed in #11 / #13: outline contrast, heading semantics, date fields read as buttons, calendar status as text, 48 dp header actions.
- Still open (Phase 1): 43 dp calendar cells; 70 icons with `contentDescription = null`, each to be checked; no translation, which affects users who read English poorly. Translation is a usability issue, not a WCAG rule.

## 8. Design opportunities (input for Phase 3)

Each item is a hypothesis. Phase 3 rates it, and Phase 4 decides on it.

| # | Opportunity | User problem | Evidence | Effort (first estimate) |
|---|---|---|---|---|
| O1 | Phone number + OTP sign-in (Firebase Phone Auth), in addition to Google | Staff without a Google account, or on a shared phone, cannot join | Competitors (section 5.1, item 1); code (Google only) | Medium: auth flow, join flow, Firestore rules check |
| O2 | Move UI text to `strings.xml` and add Hindi | Users who prefer an Indian language | Section 3; code | Large: about 300 strings; Hindi text needs a native reviewer |
| O3 | Same navigation pattern for all roles (staff and manager get a bottom bar with 3 destinations) | Staff and managers learn a different structure from owners; manager bar has 2 items | Section 6; Phase 1, observation 2 | Medium |
| O4 | A Settings / Profile destination for the owner (plan, branding, appearance, reports, sign out) | Settings are mixed with daily work on the Home screen | Phase 1, observation 3 | Medium |
| O5 | Ask for the notification permission in context (for example, after the first approval request or on the bell) | The prompt comes before the user knows the app | Section 6 | Small |
| O6 | Full "Attendance" label, or fewer owner tabs (fold Finance into Staff / Payroll) | Shortened label; 5 dense tabs | Section 6 | Small (label) to medium |
| O7 | Shape tokens (small / medium / large / full) | 11 corner sizes; visual drift | Phase 1, section 7 | Small to medium, mechanical |
| O8 | 48 dp calendar cells | Small targets | Section 6; #13 | Small |
| O9 | Shorter splash (remove the fixed Compose delays) | About 1 s of wait on every cold start | Phase 1, observation 8 | Small |
| O10 | Join request as a Home card or notification, not a dialog that opens by itself | Owner's current task is interrupted | Phase 1, observation 11 | Small |

Not proposed (no user value shown): web or desktop client, leave management, statutory filing (PF, ESI, TDS). These are product decisions for the maintainer.

## 9. Still open in Phase 2

1. **Install and use two competitors** (for example SalaryBox and OkStaff) on a device. Record the onboarding, check-in and payslip steps. Check items 1, 2 and 5 of section 5.1.
2. **Ask the maintainer** about the real audience: company sizes, languages, share of staff without a Google account, and whether there is a Play Store listing, reviews or analytics.
3. **Read the W3C text** for SC 2.5.8 and the current Material 3 navigation bar page, and confirm the summaries in section 6.
4. Until 1 and 2 are done, O1 and O2 stay hypotheses. Phase 4 must treat them as reversible decisions.
