#!/usr/bin/env bash
set -euo pipefail

# Downloads (or reads local) mobile-agent-testers artifacts, decrypts optional RSA+AES bundles,
# and generates SUMMARY.md + dashboard-data.json for local inspection.

RUN_ID=""
LOCAL_DIR=""
PRIVATE_KEY=""
OUT_BASE="qa/mobile-agent-testers/runs"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --run-id) RUN_ID="$2"; shift 2 ;;
    --local-dir) LOCAL_DIR="$2"; shift 2 ;;
    --private-key) PRIVATE_KEY="$2"; shift 2 ;;
    --out-base) OUT_BASE="$2"; shift 2 ;;
    -h|--help)
      echo "Usage: collect-and-summarize.sh [--run-id <gh-run-id> | --local-dir <dir>] [--private-key <private.pem>]"
      exit 0
      ;;
    *) echo "Unknown arg: $1" >&2; exit 1 ;;
  esac
done

if [[ -z "$LOCAL_DIR" ]]; then
  if [[ -z "$RUN_ID" ]]; then
    echo "ERROR: Provide either --run-id <github-actions-run-id> or --local-dir <directory>." >&2
    exit 1
  fi
  LOCAL_DIR="${OUT_BASE}/${RUN_ID}"
  mkdir -p "$LOCAL_DIR"
  echo "Downloading GitHub Actions artifacts for run ${RUN_ID} into ${LOCAL_DIR}..."
  gh run download "$RUN_ID" --dir "$LOCAL_DIR"
fi

mkdir -p "$LOCAL_DIR"

# Decrypt any encrypted persona archives (*.tar.gz.enc + *.key.enc) if a private key is provided
if [[ -n "$PRIVATE_KEY" && -f "$PRIVATE_KEY" ]]; then
  for enc_archive in "$LOCAL_DIR"/*.tar.gz.enc "$LOCAL_DIR"/*/*.tar.gz.enc; do
    [[ -f "$enc_archive" ]] || continue
    enc_key="${enc_archive%.tar.gz.enc}.key.enc"
    if [[ -f "$enc_key" ]]; then
      tmp_key="$(mktemp)"
      tmp_tar="$(mktemp)"
      openssl pkeyutl -decrypt -inkey "$PRIVATE_KEY" -in "$enc_key" -out "$tmp_key"
      openssl enc -d -aes-256-cbc -pbkdf2 -in "$enc_archive" -out "$tmp_tar" -pass file:"$tmp_key"
      tar -xzf "$tmp_tar" -C "$LOCAL_DIR"
      rm -f "$tmp_key" "$tmp_tar"
    fi
  done
fi

python3 - "$LOCAL_DIR" "${RUN_ID:-local}" <<'PY'
import json, pathlib, sys
from datetime import datetime, timezone

root = pathlib.Path(sys.argv[1])
run_id = sys.argv[2]

personas_summary = []
all_findings = []
all_screens = {}
all_replays = []
total_duration_sec = 0
encrypted_only_count = 0

for enc in root.rglob("*.tar.gz.enc"):
    encrypted_only_count += 1

for meta_file in sorted(root.rglob("meta.json")):
    pdir = meta_file.parent
    try:
        meta = json.loads(meta_file.read_text(encoding="utf-8"))
    except Exception:
        continue

    pid = meta.get("persona_id", pdir.name)
    duration = int(meta.get("duration_seconds", 0) or 0)
    total_duration_sec += duration

    findings_file = pdir / "findings.json"
    findings = []
    if findings_file.exists():
        try:
            loaded = json.loads(findings_file.read_text(encoding="utf-8"))
            if isinstance(loaded, list):
                findings = loaded
        except Exception:
            findings = []

    for idx, f in enumerate(findings, start=1):
        if isinstance(f, dict):
            f.setdefault("issue_id", f"SS-QA-{run_id}-{pid.upper()}-{idx:03d}")
            f.setdefault("reproducibility_status", "UNVERIFIED_AI_FINDING")
            f.setdefault("persona_id", pid)
            f.setdefault("device_name", meta.get("device_name", "Unknown Android"))
            all_findings.append(f)

    trace_file = pdir / "trace.json"
    visited = []
    if trace_file.exists():
        try:
            trace = json.loads(trace_file.read_text(encoding="utf-8"))
            if isinstance(trace, dict):
                visited = trace.get("screens", []) or []
            elif isinstance(trace, list):
                visited = trace
        except Exception:
            visited = []

    for s in visited:
        name = s if isinstance(s, str) else str(s.get("screen", "Unknown"))
        all_screens[name] = all_screens.get(name, 0) + 1

    screenshots = sorted([
        str(img.relative_to(root))
        for img in pdir.rglob("*.png")
    ])
    replays = sorted([
        str(y.relative_to(root))
        for y in pdir.rglob("*.yaml")
    ])
    all_replays.extend(replays)

    personas_summary.append({
        "persona_id": pid,
        "device_name": meta.get("device_name", ""),
        "android_api": meta.get("android_api"),
        "font_scale": meta.get("font_scale"),
        "theme": meta.get("theme"),
        "locale": meta.get("locale"),
        "network": meta.get("network", "normal"),
        "model": meta.get("model", ""),
        "mode": meta.get("mode", "exploratory"),
        "duration_seconds": duration,
        "screens_visited": visited,
        "screenshots": screenshots,
        "replays": replays,
        "findings_count": len(findings),
    })

confirmed_count = sum(1 for f in all_findings if str(f.get("reproducibility_status", "")).upper() == "CONFIRMED")
unverified_count = len(all_findings) - confirmed_count

dashboard_data = {
    "run_id": run_id,
    "generated_at_utc": datetime.now(timezone.utc).isoformat(),
    "app_id": "com.aistudio.salarysaathi.kmpvqr",
    "platform": "android",
    "metrics": {
        "agents_run": len(personas_summary),
        "total_duration_seconds": total_duration_sec,
        "unique_screens_visited": len(all_screens),
        "total_findings": len(all_findings),
        "confirmed_findings": confirmed_count,
        "unverified_findings": unverified_count,
        "compiled_replays": len(all_replays),
        "encrypted_archives_pending_decryption": encrypted_only_count if not personas_summary else 0,
    },
    "screens_map": all_screens,
    "personas": personas_summary,
    "findings": all_findings,
    "replays": all_replays,
}

(root / "dashboard-data.json").write_text(json.dumps(dashboard_data, indent=2), encoding="utf-8")

lines = [
    f"# SalarySaathi Mobile Agent QA Summary (Run `{run_id}`)",
    "",
    f"- **Generated (UTC):** {dashboard_data['generated_at_utc']}",
    f"- **Platform:** Android (`com.aistudio.salarysaathi.kmpvqr`)",
    f"- **Agents Executed:** {dashboard_data['metrics']['agents_run']}",
    f"- **Combined Agent Runtime:** {total_duration_sec}s",
    f"- **Unique Screens Visited:** {len(all_screens)}",
    f"- **Total Findings:** {len(all_findings)} (Confirmed: {confirmed_count} | Unverified AI Findings: {unverified_count})",
    f"- **Compiled Maestro Replays:** {len(all_replays)}",
    "",
    "> **Quality Gate Reminder:** Findings marked `UNVERIFIED_AI_FINDING` must be reviewed or independently reproduced before blocking releases.",
    "",
]

if encrypted_only_count > 0 and not personas_summary:
    lines.append(
        f"> **Encrypted Artifacts Detected ({encrypted_only_count}):** Decrypt locally with "
        "`bash qa/mobile-agent-testers/scripts/collect-and-summarize.sh --local-dir <dir> --private-key <private.pem>`."
    )
    lines.append("")

if personas_summary:
    lines.extend([
        "## Persona Matrix Results",
        "",
        "| Persona | Device | API | Font | Theme | Locale | Network | Duration | Screenshots | Findings |",
        "| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |",
    ])
    for p in personas_summary:
        lines.append(
            f"| `{p['persona_id']}` | {p['device_name']} | {p['android_api']} | {p['font_scale']}x | "
            f"{p['theme']} | {p['locale']} | {p['network']} | {p['duration_seconds']}s | "
            f"{len(p['screenshots'])} | {p['findings_count']} |"
        )
    lines.append("")

if all_findings:
    lines.extend([
        "## Reported Findings",
        "",
        "| Issue ID | Severity | Feature | Persona | Status | Title |",
        "| :--- | :---: | :--- | :---: | :---: | :--- |",
    ])
    for f in all_findings:
        lines.append(
            f"| `{f.get('issue_id', 'N/A')}` | {f.get('severity', 'unknown')} | "
            f"{f.get('affected_feature', 'General')} | `{f.get('persona_id', '-')}` | "
            f"`{f.get('reproducibility_status', 'UNVERIFIED_AI_FINDING')}` | {f.get('title', 'Untitled')} |"
        )
    lines.append("")
else:
    lines.append("_No findings JSON records were present in this run directory._")
    lines.append("")

(root / "SUMMARY.md").write_text("\n".join(lines), encoding="utf-8")
print(f"Wrote {root / 'SUMMARY.md'} and {root / 'dashboard-data.json'}")
PY
