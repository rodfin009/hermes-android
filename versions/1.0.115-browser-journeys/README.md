# Internal 1.0.115 — browser + literal journeys (emulator only, NOT published)

- Visible in-app browser (native WebView): tabs, per-account profiles
  (androidx.webkit multi-profile when WebView supports it), persistent
  cookies/storage, takeover/return control, per-site Allow/Ask/Deny,
  downloads, file upload chooser, localhost Preview as a tab.
- One model tool interface: hermes-browser MCP (single `browser` tool)
  forwarding to the app bridge on 127.0.0.1:8766 with a device-local token;
  native heavy browser toolsets disabled in supervisor config; web search
  kept, routing rule in tool description + session directive.
- Chronological chat segments: think -> speak -> new think below speech ->
  tools -> speak, persisted in session archive.
- Cancel: queued prompt visible with cancel; stop closes thinking/tools.
- Workspace visible in drawer (path + Git status), change folder + optional
  git init; model directive names the working directory.
- Boot stage timestamps (app/proot/supervisor/python/gateway/health).
- Capture journeys: Nemotron rate, think-tag, interleave order assertion,
  project creation, cancel during thinking, queued cancel, browser open/
  takeover/restart persistence, workspace card.
