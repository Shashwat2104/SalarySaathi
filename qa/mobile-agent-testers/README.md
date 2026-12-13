# SalarySaathi — AI-Powered Mobile QA (`mobile-agent-testers`)

Isolated exploratory QA, bug reproduction, deterministic Android replay, and reporting harness built around [`pierridotite/mobile-agent-testers`](https://github.com/pierridotite/mobile-agent-testers).

> **Production Isolation Guarantee:** All QA configurations, personas, briefs, Maestro replays, workflows, and scripts live exclusively under `qa/mobile-agent-testers/` and `.github/workflows/`. Zero production Kotlin code, Gradle dependencies, or Firestore schemas were altered.

---

## 1. Configured Platform & App Profile

- **Application:** SalarySaathi (Native Android — Kotlin + Jetpack Compose + Material 3)
- **Android Package ID:** `com.aistudio.salarysaathi.kmpvqr`
- **Main Activity:** `com.example.MainActivity`
- **APK Build Command:** `./gradlew :app:assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk`
- **iOS / Web:** Intentionally disabled (`ios_personas=none`) because this repository is a native Android project only.

---

## 2. One-Time GitHub Repository Setup

Configure these secrets in **GitHub Repository Settings → Secrets and variables → Actions**:

| Secret | Required? | Purpose |
| :--- | :---: | :--- |
| `ANTHROPIC_API_KEY` | **Required** | Powers headless Claude Code AI testers inside `mobile-agent-qa.yml`. |
| `FIREBASE_APPCHECK_DEBUG_TOKEN` | Recommended | Injected via `am start --es FIREBASE_APPCHECK_DEBUG_TOKEN ...` so Jarvis Firebase AI Logic works on GitHub Linux emulators. |
| `RAZORPAY_TEST_KEY_ID` | Optional | Staging `rzp_test_...` publishable key for Razorpay Test sandbox UI checks (**never** set Live keys in QA!). |
| `MAT_REPORT_PUBLIC_KEY` | Optional | PEM RSA public key to encrypt screenshots/logs before uploading artifacts (matches upstream `results_public.pem` model). |
| `SOURCE_REPO_TOKEN` | Optional | Read-only PAT only if triggering from a separate private `mobile-agent-testers` fork via `--runner-repo`. |

### Optional Artifact Encryption Keypair (Local)
```bash
mkdir -p qa/mobile-agent-testers/keys
openssl genpkey -algorithm RSA -out qa/mobile-agent-testers/keys/report_private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in qa/mobile-agent-testers/keys/report_private.pem -out qa/mobile-agent-testers/keys/report_public.pem
# Paste report_public.pem into GitHub Secret MAT_REPORT_PUBLIC_KEY.
# NEVER commit report_private.pem (already excluded in .gitignore).
```

---

## 3. Running AI Exploratory, Feature-Brief, and Bug-Repro Tests

### A. Starter Exploratory Matrix (3 Android Personas — Recommended Default)
Runs `anna` (Nexus 5, Android 11, 1.3x font, Light), `malik` (Pixel 7, Android 14, Dark), and `grace` (Pixel 7, Android 14, 200% font, High Contrast):
```bash
bash qa/mobile-agent-testers/scripts/trigger-run.sh \
  --mode exploratory \
  --personas anna,malik,grace \
  --model claude-haiku-4-5-20251001
```

### B. Extended Matrix (6 Android Personas — Adds RTL, Flaky Network & Tablet)
Adds `layla` (Arabic RTL), `kenji` (Flaky cellular + Japanese + Dark), and `lucia` (Pixel Tablet `>=600dp` NavigationRail):
```bash
bash qa/mobile-agent-testers/scripts/trigger-run.sh \
  --mode exploratory \
  --personas extended \
  --model claude-haiku-4-5-20251001
```

### C. Targeted Feature-Brief Run
Available briefs in `qa/mobile-agent-testers/briefs/`:
- `01-auth-and-onboarding.md`
- `02-staff-management-and-ledger.md`
- `03-attendance-calendar-and-checkin.md`
- `04-advances-expenses-and-approvals.md`
- `05-payroll-payslips-and-razorpay-test.md`
- `06-jarvis-ai-assistant.md`
- `07-accessibility-darkmode-rtl-tablet.md`

```bash
bash qa/mobile-agent-testers/scripts/trigger-run.sh \
  --mode feature_brief \
  --brief 07-accessibility-darkmode-rtl-tablet.md \
  --personas anna,grace,layla,lucia
```

### D. Bug Reproduction Run
```bash
bash qa/mobile-agent-testers/scripts/trigger-run.sh \
  --mode bug_repro \
  --personas grace \
  --repro-id SS-QA-20261203-001 \
  --repro-steps "1. Open Attendance tab at 200% font scale. 2. Inspect calendar legend wrapping."
```

### E. Using a Separate Fork of `pierridotite/mobile-agent-testers`
```bash
bash qa/mobile-agent-testers/scripts/trigger-run.sh \
  --runner-repo <your-org>/mobile-agent-testers \
  --source-repo <your-org>/SalarySaathi \
  --personas anna,malik,grace
```

---

## 4. Collecting Results & Launching the Local Dashboard

```bash
# 1. Download artifacts & generate SUMMARY.md + dashboard-data.json
bash qa/mobile-agent-testers/scripts/collect-and-summarize.sh \
  --run-id <GITHUB_ACTIONS_RUN_ID> \
  --private-key qa/mobile-agent-testers/keys/report_private.pem   # omit if unencrypted

# 2. Launch the interactive local dashboard
python3 qa/mobile-agent-testers/scripts/dashboard.py \
  qa/mobile-agent-testers/runs/<GITHUB_ACTIONS_RUN_ID> \
  --port 8765
# Open http://127.0.0.1:8765/
```

---

## 5. Deterministic Android Replay & Pull-Request Quality Gate

- Pull requests trigger **`.github/workflows/android-replay-regression.yml`**, which runs:
  1. `./gradlew :app:testDebugUnitTest` + `./gradlew :app:assembleDebug`
  2. Verified **Maestro** Android flows under `qa/mobile-agent-testers/replay/flows/` (**$0 LLM cost**).
- Unverified exploratory AI findings (`UNVERIFIED_AI_FINDING`) **never** block PRs or releases. Once a bug is confirmed and fixed, promote its compiled Maestro flow into `qa/mobile-agent-testers/replay/flows/` and update `qa/mobile-agent-testers/repro/BUG_HISTORY.md`.

---

## 6. Cost & Performance Governance

- Default starter matrix = **3 Android personas** (`anna,malik,grace`) on `claude-haiku-4-5-20251001` (hard cap: 6 personas/run).
- GitHub-hosted Linux runners (`ubuntu-latest`) run Android emulators with KVM at standard Linux runner rates (free on public repos; 1x minute multiplier on private repos — avoiding expensive macOS runners since SalarySaathi is Android-only).
- Track per-run runtime, agent count, unique findings, and confirmed findings in `SUMMARY.md` and `dashboard-data.json` before expanding to the 6-persona extended matrix.
