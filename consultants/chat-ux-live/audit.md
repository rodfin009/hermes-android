# Live chat UX audit — 2026-12-29 (emulator only, no publish)

Riyad: real-model conversation UX is full of defects; seeded screenshots missed it.
Method: mock Hermes Gateway on runner host + `adb reverse tcp:8642`, realistic SSE
(reasoning deltas, tool call/result, fast Arabic/English Markdown, long stream,
slow first token, empty, mid-stream error, length cut, tool failure, stop).
Baseline run 52450144728 proved the capture itself was broken: composer tap used
wrong coordinates, no prompt reached the mock (`mock-gateway.log` had only health),
and every screenshot showed the empty welcome screen. Capture fixed with real
composer coordinates + assertions that prompts reached the mock and replies rendered.

## Defects found in code (real conversation paths)
1. Mid-stream error with partial text: `isError = sb.isEmpty()` — partial reply looked
   complete, no retry/regenerate.
2. `finish_reason=length` ignored — truncated reply looked complete.
3. No regenerate for a normal/stopped reply; retry only for empty-error turns.
4. Stop set `chatBusy=false` before cancellation settled; sending immediately could
   leave the old reply streaming forever (generation guard skips its finally).
5. First message with Gateway down failed instantly asking manual retry instead of
   starting Gateway and waiting with visible status.
6. Sending while busy was silently swallowed (composer submit no-op).
7. Slow first token: typing dots only, no elapsed/waiting state.
8. Attachment copy failure lost the attachments (cleared before copy) and the prompt.
9. User bubble showed internal attachment paths (`~/workspace/uploads/...`).
10. Banner never auto-dismissed; "بدأت محادثة جديدة" stayed over the chat.
11. Session archive only on size/done change — partial reply lost if app killed mid-stream;
    incomplete/display/attachment state not archived.
12. HTTP error showed raw JSON body; read timeout 120s could kill long tool runs.
13. Sending a new message while scrolled up did not scroll to bottom — every later
    reply stayed off-screen (run 52454580030 screenshots 37-45 stuck at LONGSCROLL top).
14. Markdown table clipped horizontally, last column cut off with no scroll.
15. Drawer recent sessions remembered once at first composition — stayed empty all process.
16. English composer text right-aligned; inline code parentheses reversed in Arabic lines.
17. Model switch during a reply gave no indication it applies to the next message.

## Fixes applied (branch screenshots-round2, internal 1.0.112)
- `incompleteReason` on ChatMessage; partial error/length/empty marked incomplete with
  partial text preserved + regenerate action; incomplete turns excluded from history.
- Regenerate last assistant turn (normal/stopped/error/incomplete), images preserved.
- Stop finalizes the visible turn immediately, then cancels; queued prompt drains.
- One queued prompt while busy (queue button + hint), auto-sent on finish/stop.
- Gateway auto-start + wait up to 60s with elapsed status, then proceed.
- Waiting-for-first-token elapsed label after 3s.
- Attachment failures restore pending attachments; user bubble shows display text +
  attachment count, never internal paths.
- Banner auto-dismisses after 5s.
- Archive periodically during streaming; incomplete/display/attachmentCount persisted.
- HTTP error detail parsed; read timeout 600s.
- Model switch while busy banners that it applies next message.
- Providers preserved: 41 native + Custom (counted in ProviderModels.kt).

## Still unverified without real NVIDIA key / device
- Real Nemotron Nano token rate, reasoning format, tool event shapes from Hermes Gateway.
- Thinking on/off effect on the real model (config write path not exercised against real Hermes).
- HyperOS keyboard/IME behaviour, background kill, real-device frame timing.
- Google AuthorizationClient linking (pre-existing next step).

## Verification
- Run 52454580030 (failure, assertions): prompts reached mock; exposed defect 13
  (stuck viewport), table clipping, stale drawer sessions.
- Run 52459152459 (failure, timing): empty/error-mid/length/tool-fail/drawer fixed
  visually; slow/stop streams finished before capture on slow emulator.
- Run 52463388269 (failure, timing): table fits; slow/stop still finished early.
- Run 52468099509 SUCCESS (head c3fb6fad): all assertions passed, 11 prompts in
  mock log. Visually verified: fast Markdown+table+code+regenerate, scroll-up
  during stream with scroll-to-bottom button, slow first-token elapsed label,
  empty/error-mid/length-cut incomplete banners with regenerate, tool failure
  summary, stopped partial reply, after-stop send works, new chat during stream,
  drawer recent sessions populated, model sheet.
- Archived: versions/1.0.112-chat-ux-live/screenshots/ (run 52468099509).
- NOT published. Published remains v1.0.89. No merge to main.

## NVIDIA Nemotron round — 2026-12-29 (internal 1.0.114, emulator only)
Real probe (nvidia/nemotron-3-nano-omni-30b-a3b-reasoning via custom.nvidia-build):
reasoning_content is separate from content; 144 reasoning chunks / 577 English
chars in ~1.7s, then 64 Arabic content chunks; total 3.234s, first token 0.9s.
So the app parser separation is correct for NVIDIA direct; the UX defects were:
18. Reasoning step never closed when content started: status stayed "يفكّر…"
    while the answer streamed and the panel collapsed suddenly at finish.
19. Long English reasoning auto-expanded in RTL layout, dominating the screen.
20. Gateways merging reasoning as <think> inside content would leak raw tags
    and internal reasoning into the answer.
21. 50ms flush (20/s) steps visibly at ~90 chunks/s.
Fixes: close reasoning on first content delta; running reasoning preview
capped to last 420 chars with language-based direction; <think> splitter in
ChunkParser (chunk-cut tags, reply-start only); flush 34ms. Mock scenarios
NEMOTRONCHAT (real rate/size) and THINKTAG; capture 49-53 with assertions.
Combined with internal 1.0.113 Google AuthorizationClient push (Riyad approved
push to screenshots-round2, build + emulator verify, NO publish).
