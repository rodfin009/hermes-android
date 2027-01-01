# v1.0.135 boot migration fix (existing-install PyYAML boot loop)

Device failure on v1.0.134 (versionCode 238): existing installs boot-loop
"جاري الإقلاع" → "حدث خطأ" forever. Root cause: the supervisor config
migration gate ran with system `python3`, which has no PyYAML in the guest
root (`setup-ubuntu.sh` installs python3 without python3-yaml; Hermes keeps
PyYAML only in its own environment). v1.0.134 made that failure fatal before
Gateway, and ProcessSupervisor's backoff restart turns it into an endless
loop.

## Fix (app-scaffold/app/src/main/assets/scripts/hermes-supervisor.sh)

1. Python selection by real probe, not assumption: each candidate must pass
   an actual `import yaml` run, in order: `~/.hermes/bin/python`,
   `~/.hermes/venv/bin/python`, uv tools hermes-agent python,
   `/usr/local/bin/python3`, `/usr/bin/python3`, PATH `python3`. Each probe
   is capped at 15s (`timeout`) so a broken interpreter cannot hang boot.
2. Real failure reason in BOOT_STAGE and supervisor.log: per-candidate
   stderr is recorded; if no candidate has yaml →
   `BOOT_STAGE config_migration_failed=no_yaml_python candidates:[py: err...]`
   then fatal `gateway_not_started`; any migration exception prints full
   traceback plus `BOOT_STAGE config_migration_failed=<Type> err=<message>`.
3. Corrupt config is never deleted: on parse error, non-mapping document, or
   wrong-type section (mcp_servers/agent/platform_toolsets/tools), the
   original bytes are copied to `config.yaml.corrupt-<timestamp>` and a clean
   config satisfying the visible-browser-only constants is rebuilt, so boot
   proceeds. Backup-then-write order guarantees no data loss on write
   failure.
4. Tool-list proof (`hermes-tool-list-proof.py`, unchanged) is wrapped in
   `timeout 120` with Hermes' own python: a hung import/discovery can no
   longer wedge the boot loop; timeout (rc=124) and any other failure stay
   fatal — fail closed whenever `browser_*` is model-visible or
   `mcp__visible_browser__open_visible_browser` is absent from the resolved
   tool list.

## Not touched

- User data: `~/.hermes/.env`, sessions, skills, `~/workspace`, in-app
  browser (WebView) data. The corrupt-config path only ADDS a backup file.
- Chromium / hermes-browser-mcp.py / hermes-link-mcp.py /
  hermes-tool-list-proof.py (all unchanged).
- Signing (CI/workflows), provider logos (BrandIcons/service-icons),
  update.json (still published v1.0.134).

## Verification (host only — NO simulator/emulator, per Riyad's order)

- `bash -n` clean on the two modified scripts (hermes-supervisor.sh,
  capture-journeys.sh).
- Migration block (extracted exactly as capture-journeys.sh does) run on
  host python: old v1.0.132-shaped config migrates; corrupt YAML → backup
  with byte-identical copy + clean rebuild + rc=0; wrong-type section → same;
  idempotent rerun produces identical config; all PASS.
- Python selection proven with stub interpreters: hermes-first, venv-second,
  uv-third, system fallback, and all-lack-yaml → rc=1 with real per-candidate
  reasons. PASS.
- Full supervisor sandbox smoke (isolated HOME): fail-closed path prints
  traceback + `config_migration_failed=AssertionError` + `gateway_not_started`
  when the MCP script is absent; with HERMES_MCP_SCRIPT set the happy path
  reaches `visible_browser_only=1`, `model_tool_list_skipped=no_hermes_python`
  (no Hermes python on host), `gateway_launch`, then the retry loop.
- capture-journeys.sh block extraction updated to the new
  `<<'MIGRATION_PYEOF'` heredoc marker so CI journey capture keeps working.

## Limits

- No emulator/device run (explicitly excluded by user order): the actual
  existing-install boot recovery on REDMI is UNVERIFIED; no `MODEL_TOOL_LIST_OK`
  on real Hermes python was reproduced here.
- Logcat still cannot see supervisor.log internals (ProcessSupervisor tail
  log, plan item ب-5) — out of scope for this change.
- Hermes version skew handling for the proof (skip on older Hermes) not
  changed: ImportError on older Hermes remains fatal by design (fail closed).
