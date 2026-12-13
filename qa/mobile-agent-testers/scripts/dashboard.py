#!/usr/bin/env python3
"""
SalarySaathi Mobile Agent QA Dashboard (aligned with pierridotite/mobile-agent-testers docs/dashboard.md).

Usage:
  python3 qa/mobile-agent-testers/scripts/dashboard.py qa/mobile-agent-testers/runs/<run_id> [--port 8765]
  python3 qa/mobile-agent-testers/scripts/dashboard.py qa/mobile-agent-testers/runs/<run_id> --export-html report.html
"""

import argparse
import html
import http.server
import json
import pathlib
import socketserver
import sys


def render_dashboard_html(data: dict) -> str:
    run_id = html.escape(str(data.get("run_id", "local")))
    generated = html.escape(str(data.get("generated_at_utc", "")))
    metrics = data.get("metrics", {})
    personas = data.get("personas", [])
    findings = data.get("findings", [])
    screens_map = data.get("screens_map", {})
    replays = data.get("replays", [])

    payload_json = json.dumps(data).replace("</", "<\\/")

    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>SalarySaathi QA Dashboard — Run {run_id}</title>
  <style>
    :root {{
      --bg: #f8fafc; --surface: #ffffff; --border: #e2e8f0;
      --ink: #0f172a; --muted: #64748b; --accent: #1e3a8a;
      --crit: #b91c1c; --high: #c2410c; --med: #b45309; --low: #0f766e;
    }}
    * {{ box-sizing: border-box; }}
    body {{ margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: var(--bg); color: var(--ink); line-height: 1.5; }}
    header {{ background: var(--surface); border-bottom: 1px solid var(--border); padding: 20px 28px; display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; }}
    h1 {{ margin: 0; font-size: 20px; }}
    .sub {{ color: var(--muted); font-size: 13px; }}
    main {{ max-width: 1180px; margin: 24px auto; padding: 0 20px 48px; display: grid; gap: 20px; }}
    .kpis {{ display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; }}
    .card {{ background: var(--surface); border: 1px solid var(--border); border-radius: 14px; padding: 16px 18px; }}
    .kpi-val {{ font-size: 24px; font-weight: 700; margin-top: 4px; }}
    .kpi-label {{ font-size: 12px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.04em; }}
    h2 {{ margin: 0 0 12px; font-size: 16px; }}
    .controls {{ display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }}
    select, input {{ padding: 8px 10px; border-radius: 8px; border: 1px solid var(--border); font-size: 13px; background: var(--surface); }}
    table {{ width: 100%; border-collapse: collapse; font-size: 13px; }}
    th, td {{ text-align: left; padding: 10px 8px; border-bottom: 1px solid var(--border); vertical-align: top; }}
    th {{ color: var(--muted); font-weight: 600; font-size: 12px; text-transform: uppercase; }}
    .pill {{ display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 11px; font-weight: 600; background: #e2e8f0; }}
    .sev-critical {{ background: #fee2e2; color: var(--crit); }}
    .sev-high {{ background: #ffedd5; color: var(--high); }}
    .sev-medium {{ background: #fef3c7; color: var(--med); }}
    .sev-low {{ background: #ccfbf1; color: var(--low); }}
    .status-confirmed {{ background: #dcfce7; color: #166534; }}
    .status-unverified {{ background: #f1f5f9; color: #334155; }}
    .screens {{ display: flex; flex-wrap: wrap; gap: 8px; }}
    .screen-chip {{ border: 1px solid var(--border); border-radius: 10px; padding: 6px 10px; font-size: 13px; background: #f8fafc; }}
    .finding-card {{ border: 1px solid var(--border); border-radius: 12px; padding: 14px; margin-bottom: 12px; }}
    .finding-meta {{ display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-bottom: 8px; }}
    .thumbs {{ display: flex; flex-wrap: wrap; gap: 10px; margin-top: 10px; }}
    .thumbs img {{ max-height: 220px; border-radius: 8px; border: 1px solid var(--border); }}
    pre {{ background: #0f172a; color: #f8fafc; padding: 10px 12px; border-radius: 8px; overflow-x: auto; font-size: 12px; }}
    .empty {{ color: var(--muted); font-style: italic; }}
  </style>
</head>
<body>
  <header>
    <div>
      <h1>SalarySaathi — Mobile Agent QA Dashboard</h1>
      <div class="sub">Run ID: <strong>{run_id}</strong> &bull; App: <code>com.aistudio.salarysaathi.kmpvqr</code> &bull; Generated: {generated}</div>
    </div>
    <div class="sub">Powered by <code>pierridotite/mobile-agent-testers</code> harness</div>
  </header>

  <main>
    <section class="kpis">
      <div class="card"><div class="kpi-label">Android Personas</div><div class="kpi-val">{metrics.get("agents_run", len(personas))}</div></div>
      <div class="card"><div class="kpi-label">Screens Visited</div><div class="kpi-val">{metrics.get("unique_screens_visited", len(screens_map))}</div></div>
      <div class="card"><div class="kpi-label">Total Findings</div><div class="kpi-val">{metrics.get("total_findings", len(findings))}</div></div>
      <div class="card"><div class="kpi-label">Confirmed Bugs</div><div class="kpi-val">{metrics.get("confirmed_findings", 0)}</div></div>
      <div class="card"><div class="kpi-label">Unverified AI</div><div class="kpi-val">{metrics.get("unverified_findings", 0)}</div></div>
      <div class="card"><div class="kpi-label">Maestro Replays</div><div class="kpi-val">{metrics.get("compiled_replays", len(replays))}</div></div>
      <div class="card"><div class="kpi-label">Combined Runtime</div><div class="kpi-val">{metrics.get("total_duration_seconds", 0)}s</div></div>
    </section>

    <section class="card">
      <h2>Screens Visited Map</h2>
      <div id="screensMap" class="screens"></div>
    </section>

    <section class="card">
      <h2>Device &amp; Persona Matrix</h2>
      <table>
        <thead>
          <tr><th>Persona</th><th>Device</th><th>API</th><th>Font</th><th>Theme</th><th>Locale</th><th>Network</th><th>Duration</th><th>Findings</th></tr>
        </thead>
        <tbody id="personaRows"></tbody>
      </table>
    </section>

    <section class="card">
      <h2>Evidence-Backed Findings</h2>
      <div class="controls">
        <select id="sevFilter"><option value="">All Severities</option><option value="critical">Critical</option><option value="high">High</option><option value="medium">Medium</option><option value="low">Low</option></select>
        <select id="statusFilter"><option value="">All Statuses</option><option value="CONFIRMED">Confirmed</option><option value="UNVERIFIED_AI_FINDING">Unverified AI Finding</option></select>
        <select id="personaFilter"><option value="">All Personas</option></select>
        <input id="searchFilter" type="search" placeholder="Filter by title or feature..." />
      </div>
      <div id="findingsList"></div>
    </section>

    <section class="card">
      <h2>Compiled Android Maestro Replays</h2>
      <div id="replaysList"></div>
    </section>
  </main>

  <script>
    const DATA = {payload_json};
    const esc = (v) => String(v ?? "").replace(/[&<>"]/g, c => ({{"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}}[c]));

    // Screens map
    const sEl = document.getElementById("screensMap");
    const sEntries = Object.entries(DATA.screens_map || {{}});
    sEl.innerHTML = sEntries.length
      ? sEntries.map(([name, count]) => `<span class="screen-chip">${{esc(name)}} <strong>(&times;${{count}})</strong></span>`).join("")
      : `<span class="empty">No visited screen traces recorded yet.</span>`;

    // Persona rows
    const pBody = document.getElementById("personaRows");
    const pFilter = document.getElementById("personaFilter");
    (DATA.personas || []).forEach(p => {{
      const opt = document.createElement("option");
      opt.value = p.persona_id;
      opt.textContent = p.persona_id;
      pFilter.appendChild(opt);
    }});
    pBody.innerHTML = (DATA.personas || []).length
      ? DATA.personas.map(p => `<tr>
          <td><code>${{esc(p.persona_id)}}</code></td>
          <td>${{esc(p.device_name)}}</td>
          <td>${{esc(p.android_api)}}</td>
          <td>${{esc(p.font_scale)}}x</td>
          <td>${{esc(p.theme)}}</td>
          <td>${{esc(p.locale)}}</td>
          <td>${{esc(p.network)}}</td>
          <td>${{esc(p.duration_seconds)}}s</td>
          <td>${{esc(p.findings_count)}}</td>
        </tr>`).join("")
      : `<tr><td colspan="9" class="empty">No persona run metadata found in this folder.</td></tr>`;

    // Replays
    const rEl = document.getElementById("replaysList");
    rEl.innerHTML = (DATA.replays || []).length
      ? `<ul>` + DATA.replays.map(r => `<li><code>${{esc(r)}}</code></li>`).join("") + `</ul>`
      : `<span class="empty">No compiled Maestro replay YAML files in this run.</span>`;

    // Findings renderer
    function renderFindings() {{
      const sev = document.getElementById("sevFilter").value.toLowerCase();
      const status = document.getElementById("statusFilter").value.toUpperCase();
      const persona = document.getElementById("personaFilter").value;
      const q = document.getElementById("searchFilter").value.toLowerCase();

      const filtered = (DATA.findings || []).filter(f => {{
        if (sev && String(f.severity || "").toLowerCase() !== sev) return false;
        if (status && String(f.reproducibility_status || "").toUpperCase() !== status) return false;
        if (persona && f.persona_id !== persona) return false;
        if (q && !(String(f.title || "") + " " + String(f.affected_feature || "")).toLowerCase().includes(q)) return false;
        return true;
      }});

      const container = document.getElementById("findingsList");
      if (!filtered.length) {{
        container.innerHTML = `<div class="empty">No matching findings.</div>`;
        return;
      }}
      container.innerHTML = filtered.map(f => {{
        const sevCls = "sev-" + String(f.severity || "low").toLowerCase();
        const stCls = String(f.reproducibility_status || "").toUpperCase() === "CONFIRMED" ? "status-confirmed" : "status-unverified";
        const steps = Array.isArray(f.steps_to_reproduce) ? f.steps_to_reproduce.map(s => `<li>${{esc(s)}}</li>`).join("") : `<li>${{esc(f.steps_to_reproduce)}}</li>`;
        const imgs = (f.screenshot_evidence || []).map(src => `<a href="${{esc(src)}}" target="_blank"><img src="${{esc(src)}}" alt="${{esc(src)}}" /></a>`).join("");
        return `<div class="finding-card">
          <div class="finding-meta">
            <code>${{esc(f.issue_id)}}</code>
            <span class="pill ${{sevCls}}">${{esc(f.severity || "unknown")}}</span>
            <span class="pill ${{stCls}}">${{esc(f.reproducibility_status || "UNVERIFIED_AI_FINDING")}}</span>
            <span class="pill">${{esc(f.affected_feature || "General")}}</span>
            <span class="sub">Persona: <strong>${{esc(f.persona_id)}}</strong> (${{esc(f.device_name || "")}})</span>
          </div>
          <strong>${{esc(f.title)}}</strong>
          <p><strong>Expected:</strong> ${{esc(f.expected_behavior)}}<br/><strong>Actual:</strong> ${{esc(f.actual_behavior)}}</p>
          <ol>${{steps}}</ol>
          <div class="sub">Suggested Investigation: <code>${{esc(f.suggested_investigation_area || "Pending triage")}}</code></div>
          ${{imgs ? `<div class="thumbs">${{imgs}}</div>` : ""}}
        </div>`;
      }}).join("");
    }}

    ["sevFilter", "statusFilter", "personaFilter", "searchFilter"].forEach(id => {{
      document.getElementById(id).addEventListener("input", renderFindings);
      document.getElementById(id).addEventListener("change", renderFindings);
    }});
    renderFindings();
  </script>
</body>
</html>
"""


def main() -> int:
    parser = argparse.ArgumentParser(description="SalarySaathi Mobile Agent QA Local Dashboard")
    parser.add_argument("run_dir", help="Path to a collected run folder containing dashboard-data.json")
    parser.add_argument("--port", type=int, default=8765, help="Local HTTP port (default: 8765)")
    parser.add_argument("--export-html", default="", help="Write standalone dashboard HTML to this path and exit")
    args = parser.parse_args()

    run_path = pathlib.Path(args.run_dir).resolve()
    data_file = run_path / "dashboard-data.json"
    if not data_file.exists():
        print(f"ERROR: {data_file} not found. Run collect-and-summarize.sh first.", file=sys.stderr)
        return 1

    data = json.loads(data_file.read_text(encoding="utf-8"))
    html_output = render_dashboard_html(data)

    if args.export_html:
        out = pathlib.Path(args.export_html)
        out.write_text(html_output, encoding="utf-8")
        print(f"Exported dashboard HTML to {out}")
        return 0

    (run_path / "index.html").write_text(html_output, encoding="utf-8")

    class QuietHandler(http.server.SimpleHTTPRequestHandler):
        def __init__(self, *h_args, **h_kwargs):
            super().__init__(*h_args, directory=str(run_path), **h_kwargs)

    with socketserver.TCPServer(("127.0.0.1", args.port), QuietHandler) as httpd:
        print(f"SalarySaathi QA Dashboard serving {run_path} at http://127.0.0.1:{args.port}/")
        print("Press Ctrl+C to stop.")
        try:
            httpd.serve_forever()
        except KeyboardInterrupt:
            print("\nStopped dashboard server.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
