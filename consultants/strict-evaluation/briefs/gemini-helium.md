You are the architecture reviewer for Hermes Android (Kotlin/Compose app, Ubuntu via PRoot,
Hermes Agent Python gateway on 127.0.0.1:8642). Attached ZIP has the real source.
Task (yours alone): token broker + permission enforcement architecture.
Current state: link OAuth tokens sit in ~/.hermes/.env inside the guest where the agent has shell;
Allow/Ask/Deny per service is mostly UI + a policy JSON, only deny-both disables the MCP server.
PRoot binds /dev /proc /sys, same Android UID. Browser is native WebView with an MCP bridge.
Return ready-to-apply code (complete files or exact patches with file paths), not general advice:
1. Broker design: tokens outside guest (Android Keystore), guest MCP tools gated per read/write/
   background/ask with user approval UI, per-account separation, revocation on disconnect.
   State honestly what the guest can still reach via /proc and how your design bounds it.
2. Canonical workspace: one root for gateway cwd, terminal, uploads, preview, projects, git.
3. First-run wizard state machine reusing existing installer state.
Keep 41 providers + Custom. Arabic RTL UI. No publish; emulator verification follows.
