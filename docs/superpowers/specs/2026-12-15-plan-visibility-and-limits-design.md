# Plan visibility, staff limits and paid member status

Status: waiting for approval

## Why

Owners cannot find the plan or payment option, so the app does not sell plans. Staff limits are shown but not applied. After payment, nothing tells the owner that they are a paid member.

## Goals

- An owner sees the plan and the staff places left on Home and on the Staff tab.
- An owner at the limit gets a clear reason and one button to the plans.
- A paid owner sees a member badge and the plan end date.

## Non-goals

- Real payments. This work runs in Razorpay test mode.
- Automatic monthly charges. The owner pays again by hand.
- A server-side lock on the limit, and push notifications for renewal.
- Yearly plans, trials and coupons.

## Must not happen

- An owner loses staff, data, attendance or payroll because a plan ended.
- A manager or staff member sees plan prices or upgrade prompts.
- An upgrade prompt blocks daily work such as attendance or payroll.

## Plans

| Plan | Active staff | Price |
|---|---|---|
| Free | 5 | ₹0 |
| Starter | 10 (was 20) | ₹199 a month |
| Business | 75 | ₹499 a month |

Enterprise stays in the data model. The app does not sell it.

## Plan period

- A payment saves the plan and a new field, `planValidUntil`, on the company.
- A plan lasts one calendar month from payment.
- A renewal of the same plan before the end date adds one month to the end date. The owner loses no days.
- An upgrade from Starter to Business starts a new month today. Unused Starter days are not carried over. The plan sheet says this before payment.
- An owner with an active Business plan cannot buy Starter until Business ends.
- After the end date, the app applies Free limits. The saved plan name stays, so the app can say "Your Starter plan ended".
- A saved paid plan with no end date counts as Free. Owners could pick these plans without payment, and public builds have taken no real payments.

## Staff limit

Only active staff count. Managers with a staff record count too. The limit applies to these actions:

1. Add staff from Home or the Staff tab. The plan prompt opens instead of the form.
2. Approve a join request that creates a staff record or makes an inactive one active. The request stays pending.
3. Change an inactive staff member to active.

Edits to active staff always work. Linking a join request to an active staff record always works. A business over its limit keeps all staff and cannot add more.

The view model checks the limit again on save, so no screen can skip it.

## Screens (owner only)

**Home header:** a small pill beside the company name. It shows `FREE`, or a star with `STARTER` or `BUSINESS`. A tap opens the plan sheet.

**Home card:** below the first-run checklist and "Needs your action".

| State | Text | Button |
|---|---|---|
| Free, 2 or more places left | Free plan: 3 of 5 staff. You can add 2 more. | Upgrade |
| 1 place left | Highlighted. You can add 1 more. | Upgrade |
| Full | Highlighted. All 5 staff places are used. | See plans |
| Paid | Star, Starter member, 7 of 10 staff, valid until 15 Jan 2027 | Manage |
| 5 days or less left | Highlighted. Your plan ends in 3 days. | Renew |
| Ended | Highlighted. Your Starter plan ended. Your staff and records are safe. | Renew |

Each card with a limit has a progress bar.

**Staff tab:** one line above the list with the places used and the same button.

**Limit prompt:** "Your 5 staff places are full", the next plan with its price, then "See plans" and "Not now".

**Plan sheet:** current plan and usage first, then the plan cards. Starter is selected for a Free owner. The current plan is marked. The pay button states the price and the period.

**After payment:** a success sheet with a star, "You are a Starter member", the staff limit, the end date, and an "Add staff" button.

**Settings:** the plan row moves to the top and shows usage and the end date.

**Edit company:** the free plan picker is removed.

All colours come from the app theme. States use text and an icon, not colour alone. Buttons are at least 48 dp high. New text goes in `strings.xml`, in English.

## Approaches

1. **Home card, header pill, Staff tab line and limit prompt (recommended in the conversation; the owner accepted it).** The offer appears when the owner needs more staff.
2. **A Plans tab in the bottom bar.** Easy to find, but it uses daily navigation space for a monthly task.
3. **A full-screen offer at launch.** Very visible, but it interrupts daily work.

## Technical notes

- `PlanTier`, the billing sheet and the payment flow stay. One small domain file calculates the effective plan, places left and the next end date. It gets unit tests.
- A company edit must stop writing `planTier`. An old copy of the form could otherwise undo a payment.
- Firestore rules accept the new field without a deploy.

## Known limits

- A modified app can bypass the limit, because an owner can write their own company document.
- Before real sales: live Razorpay keys, the payment server, live mode in public builds, and a check of Google Play billing rules.

## Checks

- Unit tests: limits, places left, end dates including 31 January, early renewal, ended plans, and paid plans with no end date.
- Existing tests pass, and the debug build compiles.
- Screens checked in light and dark themes, at 360 dp width and 130% text.
