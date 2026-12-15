# Issue #15 — Phase 5: design system

This document defines the design system of SalarySaathi: the tokens, the shared components and the rules for using them. Most of it already exists in the code. This phase writes it down, fixes the places where the code and the tokens do not agree, and adds the missing tokens.

Code: `app/src/main/java/com/example/ui/theme/` (tokens) and `app/src/main/java/com/example/ui/components/` (components).

## 1. Current state (measured in the code)

| Area | State | Problem |
|---|---|---|
| Colour | Material 3 `ColorScheme` in `Theme.kt`. 7 built-in themes: Quiet Paper (light), Midnight Graphite (dark), System, Warm Sand, Forest Ledger, Ocean Slate, High Contrast. Users can also make custom themes. | The attendance calendar uses its own fixed light colours (`AttendanceCalendarColors`, 9 values) and a fixed day-number colour (`0xFF0F172A`). It does not follow dark mode, the colour themes or High Contrast. |
| Typography | `buildSalarySaathiTypography()`: 12 styles, 6 bundled fonts plus custom fonts, an in-app text-size setting. No hard-coded `fontSize` in the screens. | None found. |
| Shape | `SalarySaathiShapes`: small 10, medium 14, large 18, extra large 24 dp. | The screens hard-code `RoundedCornerShape` 211 times, in 11 sizes. The most common size (12 dp, 122 uses) is not a token. |
| Spacing | No tokens. | Common values: `spacedBy` 10 dp (54), 8 dp (53), 2 dp (28), 12 dp (27); padding 16, 20, 12, 14 dp. 10, 14 and 20 dp are off the 4 dp grid. |
| Elevation | Flat: 1 dp hairline borders, no shadows, `tonalElevation = 0` on the bar. | Consistent. Keep it. |

## 2. Tokens

### 2.1 Colour roles

Screens use colour **roles** from `MaterialTheme.colorScheme`, never a hex value. The roles have these meanings in SalarySaathi:

| Meaning | Strong (icon, text, border) | Soft (background) | Text on soft |
|---|---|---|---|
| Action, brand | `primary` | `primaryContainer` | `onPrimaryContainer` |
| Success, money in, present | `secondary` | `secondaryContainer` | `onSecondaryContainer` |
| Warning, pending, half attention | `tertiary` | `tertiaryContainer` | `onTertiaryContainer` |
| Danger, absent, money out, error | `error` | `errorContainer` | `onErrorContainer` |
| Information, half day | `primary` | `primaryContainer` | `onPrimaryContainer` |
| Neutral, not marked | `outline` | `surfaceVariant` | `onSurfaceVariant` |
| Body text | `onSurface` / `onBackground` | — | — |
| Secondary text | `onSurfaceVariant` | — | — |
| Input borders (3:1 minimum) | `outline` | — | — |
| Dividers, card borders | `outlineVariant` | — | — |

Rules:

- Do not use colour as the only signal. Each status also has a text label or icon (from #11).
- Money in (reimbursement) and money out (deduction) use the success and danger roles and a sign (+ / −). A rejected or pending amount uses the neutral role (finding C17).

**Change in this phase:** `AttendanceCalendarColors` reads the roles above and no longer uses fixed colours. The day number uses `onSurface`. The calendar then follows every theme.

### 2.2 Typography

No change. Use only `MaterialTheme.typography`:

| Use | Style |
|---|---|
| Screen title | `headlineSmall` |
| Section heading (with `heading()` semantics) | `titleMedium` |
| Card title, list title | `titleSmall` / `bodyLarge` |
| Body | `bodyMedium` |
| Help text, metadata | `bodySmall` in `onSurfaceVariant` |
| Money amount | `titleMedium` or larger. Always with the ₹ sign. |
| Button, chip, tab label | `labelLarge` / `labelMedium` |

Rule: a text that can grow (a name, a company or an amount) gets `maxLines` and `TextOverflow.Ellipsis`, or wraps. Labels in a navigation bar are never shortened by hand (Phase 2, section 6).

### 2.3 Shape

| Token | Value | Use |
|---|---|---|
| `shapes.extraSmall` | 4 dp | Small tags, progress tracks |
| `shapes.small` | 8 dp | Chips, small buttons, calendar cells, the section-header action |
| `shapes.medium` | 12 dp | Buttons, text fields, list rows, small cards |
| `shapes.large` | 16 dp | Cards, sheet content blocks |
| `shapes.extraLarge` | 24 dp | Dialogs, the top of bottom sheets |
| `CircleShape` | full | Pills, avatars, dots (today written as `RoundedCornerShape(999.dp)`) |

**Change in this phase:** `SalarySaathiShapes` gets these values. 12 dp becomes `medium`, because it is the most common size in the code. Phase 6 replaces the hard-coded shapes with the tokens:

| Hard-coded today | Token |
|---|---|
| 6, 8, 10 dp | `small` |
| 12, 14 dp | `medium` |
| 16, 18, 20 dp | `large` |
| 24, 26 dp | `extraLarge` |
| 999 dp | `CircleShape` |

The visual change is at most 2 dp for each corner.

### 2.4 Spacing

A 4 dp grid. **Change in this phase:** add `Spacing` in `ui/theme/Spacing.kt`:

| Token | Value | Use |
|---|---|---|
| `Spacing.xxs` | 2 dp | Between a label and its value in one block |
| `Spacing.xs` | 4 dp | Icon to text |
| `Spacing.s` | 8 dp | Between chips; between items in a row |
| `Spacing.m` | 12 dp | Between items in a card; between list rows |
| `Spacing.l` | 16 dp | Screen side margin; card padding |
| `Spacing.xl` | 24 dp | Between sections; sheet padding |
| `Spacing.xxl` | 32 dp | Above an empty state |

Phase 6 uses the tokens in the code it changes. Rounding: 10 → 8 or 12, 14 → 12 or 16, 20 → 16 or 24, depending on the context. Screens that Phase 6 does not change keep their values. A change to every screen only for spacing gives risk with no user value.

### 2.5 Elevation

Flat. Cards: `surface` colour and a 1 dp `outlineVariant` border, no shadow. Bars: `tonalElevation = 0` with a 1 dp divider. Dialogs and sheets: the Material 3 default.

### 2.6 Touch targets and sizes

| Item | Minimum |
|---|---|
| Any tappable item | 48 × 48 dp touch area (use `minimumInteractiveComponentSize()` or `heightIn(min = 48.dp)`) |
| Icon in a button | 24 dp |
| Calendar day cell | 48 dp high (exists); width comes from the screen width (43 dp on a 360 dp screen). Phase 6 checks this on a device. |
| Clickable row | `clickable(role = …, onClickLabel = …)` so TalkBack reads the action |

## 3. Components

Use these. Do not make a one-off copy.

| Component | File | Use | Rules |
|---|---|---|---|
| `ScreenTopHeader` | `MinimalComponents.kt` | Title of a tab screen | One per screen. Phase 6 adds a slot for the bell and profile buttons (Phase 4, section 2.1). |
| `MinimalCard` | `MinimalComponents.kt` | All cards (66 uses) | Pass `onClick` only if the whole card does something. A disabled card is drawn at 50% (from #11). |
| `MinimalSectionHeader` | `MinimalComponents.kt` | Section title with an optional action | Has `heading()` semantics. The action is 48 dp. |
| `StatusPill` | `MinimalComponents.kt` | Status (Draft, Approved, Paid, …) | Text is the `.label` of the enum, never `.name`. Tone comes from the role table (2.1). |
| `MinimalListRow` | `MinimalComponents.kt` | A row in a list | At least 48 dp high when it can be tapped. |
| `MinimalEmptyState` | `MinimalComponents.kt` | Empty list (28 uses) | Says why it is empty and gives the next action as a button when there is one. |
| `CollapsibleOptionalSection` | `MinimalComponents.kt` | Optional form fields | Never hides a required field or a field with a risky default (finding B19). |
| `InitialsAvatar` | `MinimalComponents.kt` | Person | Decorative. `contentDescription = null` when the name is next to it. |
| `ConfirmActionDialog` | `FeedbackAndDialogs.kt` | Risky actions (19 uses) | Says what changes, for whom and how much. Destructive actions use the danger tone. |
| `ActionableErrorBanner` | `FeedbackAndDialogs.kt` | An error with a retry | Plain language, never an exception text. |
| `FieldValidationText` | `FeedbackAndDialogs.kt` | Error under a form field | Shown under the field, with the reason and the fix. |
| `CalendarDatePickerField`, `ClockTimePickerField`, `MonthPickerDialog` | `DateTimePickers.kt` | Date, time and month entry | Read-only field with a button role (from #11). Display through `formatIsoDateForDisplay()`. |
| `AttendanceMonthlyCalendarCard` | `DateTimePickers.kt` | Month of attendance | Colours from `AttendanceCalendarColors` (2.1). |
| `OfflineBanner` | `OfflineBanner.kt` | No connection | One, in the app shell. |
| `ExpenseSettlementPicker` | `FinanceWidgets.kt` | Expense settlement | Phase 6: a parameter to hide "Deduct" for staff (C2); the switch row becomes `toggleable` (C19). |

### 3.1 Patterns

| Pattern | Rule |
|---|---|
| Save in a form, sheet or dialog | The form stays open and shows "Saving…" until the server answers. It closes only on success. An error is shown inline. Each action passes `onResult` (from #11). Phase 6 applies this to the dialogs that do not follow it yet (B4, C7). |
| Risky or many-record action | `ConfirmActionDialog` first. |
| Default values | No default for who (staff member), how paid (pay type, payment method) or how much. The user chooses. The validators already reject an empty choice. (B2, B3, B13) |
| Status text | From `.label`. Dates through `formatIsoDateForDisplay()`. No enum names, ISO dates or raw coordinates in the UI. |
| Feedback | Snackbar for a result that does not need an action. Inline text for an error the user must fix. |
| Empty, loading, offline | `MinimalEmptyState`; the top progress bar for a running action; `OfflineBanner`. |
| Draft amounts | A draft salary is labelled "Draft" everywhere (B15) and, for staff, "Not final" (C9). |

## 4. What this phase changes in the code

| Change | File |
|---|---|
| Light theme: `EmeraldAccent` #059669 → #047857 (3.77:1 → 5.48:1 on white) and `AmberAccent` #D97706 → #B45309 (3.19:1 → 5.02:1). Finding A13. | `ui/theme/Color.kt` |
| Light theme: `TextSecondaryLight` #6B7280 → #4B5563 (4.39:1 → 6.87:1 on `surfaceVariant`). Finding A14. | `ui/theme/Color.kt` |
| Shape tokens: 4 / 8 / 12 / 16 / 24 dp | `ui/theme/Theme.kt` |
| Spacing tokens | `ui/theme/Spacing.kt` (new) |
| Removed `SalarySaathiTokens`: it had no uses, and its values duplicate `Spacing` (finding A22) | `ui/components/MinimalComponents.kt` |
| Calendar colours from colour roles; day number in `onSurface` | `ui/components/DateTimePickers.kt` |

Everything else in sections 2 and 3 is applied in Phase 6, in the code that Phase 6 changes.
