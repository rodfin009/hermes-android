# v1.0.133 visible-browser-only fix

Root cause: API-server sessions expanded hermes-api-server composite, re-exposing native browser_* tools despite disabled_toolsets; existing installs could keep stale MCP scripts/config (renameTo over existing file, grep fast-skip).

Fix: explicit platform_toolsets without browser/computer_use/composite; MCP server visible_browser, tool open_visible_browser (model sees mcp__visible_browser__open_visible_browser); Tool Search disabled so tool is eager; system directive teaches visible browser only, forbids browser_exec/headless/Chromium/sudo; script migration atomic replace + byte verify + fail-closed before Gateway; browser screen auto-opens on model open. Native tools hidden, not deleted.

Emulator: run 52969672609 parts1/2/3/4 ALL SUCCESS head c2dee19. Log: MODEL BROWSER COMMANDS OK, VISIBLE BROWSER ONLY CONFIG OK, UPGRADE MCP MIGRATION OK. Model-shaped OPENBROWSER selection screenshot inspected, no browser_exec in UI XML; visible browser auto-open example.com screenshot inspected.
Limit: mock model-shaped selection + real bridge/UI; real Gemma on REDMI still needs device confirmation.
