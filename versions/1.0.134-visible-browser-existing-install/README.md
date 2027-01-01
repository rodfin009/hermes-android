# v1.0.134 visible browser on existing installs

Device failure after v1.0.133: model still chose browser_exec, Chromium libnspr4.so missing, said no mcp__visible_browser tool available. Root causes addressed:
- APK update kills Android process but PRoot guest gateway/supervisor/MCP can survive as orphans holding :8642 with old tool list; health check falsely accepted stale gateway.
- Supervisor config migration errors were swallowed (|| true), so stale config could start.
- Poisoned chat history (Chromium/headless claims) was resent to model.

Fix:
- ProcessSupervisor kills orphan guest gateway/supervisor/MCP before first launch, refuses start if old gateway still answers, generation marker must match or gateway rejected.
- Supervisor migration fail-closed with verified platform_toolsets/MCP/tool_search; visible_browser MCP explicitly enabled.
- hermes-tool-list-proof.py runs with Hermes' own Python before gateway: _get_platform_tools + MCP discovery + get_tool_definitions (actual model tool list), fails closed if any browser_* visible or mcp__visible_browser__open_visible_browser absent. Cached by config hash.
- Poisoned assistant history dropped from request context; directive says Chromium claims obsolete.

Verification: emulator run 53082309421 parts 1/2/3/4 ALL SUCCESS head ed6b052; local old-config migration proof OK. Published v1.0.134 versionCode 238, build run 53084766292, main f826815, update.json sha256 2dd04d96a6a9db89c24234fff32b0d6afec43778f47dbbbf6d017bec3cae320c size 2897394 verified by download. Signing unchanged.
Limit: real Gemma/REDMI confirmation still needed after update; proof script will block gateway start rather than expose browser_exec if tool list is wrong.
