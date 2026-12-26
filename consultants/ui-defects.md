# Hermes Android — Strict UI Defects & Fixes (from Riyad screenshots, v1.0.81)

Date: 2026-12-27. Source: 5 device screenshots + code inspection. Severity: P0 = broken/confusing, P1 = major polish, P2 = copy.

## Reference pattern: how DeepSeek / Qwen render thinking & tools

Research summary (web, 2026-12-27):
- DeepSeek: reasoning is a **collapsible recessed panel above the answer, inside the same assistant turn**: header "Thought for N seconds", dimmed italic/smaller chain-of-thought, thin accent left-bar (in RTL: start-bar), final answer below in full contrast, no separate bubble for reasoning. User bubble tinted; assistant writes on canvas. One accent color only. Sources: aiwebstyle.com/styles/deepseek.html, designbycurio.com/learn/deepseek-whale-2025.
- Qwen-style clients: `<think>` segments parsed out of the message and rendered as expandable gray italic blocks **attached to that message**; tool calls as collapsible panels in the transcript with inline permission prompts. Sources: deepwiki qwen-chat-ios features; qwenpaw.agentscope.io/docs/tui.
- General agent-UI consensus (assistant-ui / Cursor / Claude pattern): progressive disclosure 3 layers — L1 answer + one status line ("Thought for 12s · ran 3 tools"), L2 expandable steps (each tool: human name, icon per family, status running/done/error, elapsed, one-line target), L3 raw args/output. Tool cards inline in the turn, never a detached global panel. Stop button always visible while streaming. Sources: patterns.konigi.com/ai-assistants/tool-call-trace, aydesign.ai tool-call patterns 2026, guibai.dev progressive disclosure.

**Target Hermes turn anatomy (one column, no detached boxes):**
```
[user bubble, tinted, end-aligned]
[assistant turn, full width, no heavy bubble]
  ▸ فكّر لمدة 12 ثانية · استخدم 3 أدوات        <- single status line, tap expands
    │ reasoning text, dimmed, smaller, start-bar
    │ ⚙ بحث في الويب — "…"  ✓ 1.2s            <- tool rows, expandable
    │ ⚙ شغّل أمراً — npm run dev  ✓
  final answer markdown, full contrast
  [copy] [retry]  model · 12s   <- tiny footer actions
```
Rules: reasoning+tools belong to the message object (persist per turn, survive later messages, rotation, reopen); collapsed by default after completion, expanded while streaming with stabilized one-line preview (no per-token flicker, min display ~1s per preview line); elapsed timer tabular-nums; failed tool stays visible in L1 summary.

## Defects

### D1 P0 — Model name stuck at drawer bottom
Screenshot: drawer footer shows `thinkingmachines/inkling-2-mini` + purple square + "RTL", clipped/overlapping settings row. Cause: footer row in AppDrawer.kt (~line 197) rendering modelName as raw text. Fix: remove model name and RTL label from drawer footer entirely. Drawer footer = only settings gear + search pill + new chat (Muse pattern). Model identity lives in chat header chip (tap → model sheet). Acceptance: drawer scrolls fully, settings row fully visible, no raw model id anywhere in drawer.

### D2 P0 — Black gap between composer and keyboard
Screenshot: large black void under composer when keyboard open. Cause: `imePadding()` on outer Box (ChatScreen.kt:261) plus likely double inset (navigationBarsPadding / scaffold padding / windowSoftInputMode). Fix: single inset owner — `Modifier.imePadding()` only on composer container, remove nav-bar padding when IME visible (`WindowInsets.ime` vs `navigationBars` union: `Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))`), manifest `windowSoftInputMode=adjustResize`, edge-to-edge consistent. Acceptance: composer sits directly above keyboard (≤8dp gap) on REDMI/HyperOS, suggestions row collapses when keyboard opens.

### D3 P0 — Purple squares instead of icons
Screenshots: solid purple squares in suggestion chips, reasoning chip ("إيقاف"), model header, drawer footer. Cause: `HermesIcon` brush path (`drawWithCache` + `drawRect(BlendMode.SrcIn)`, HermesIcons.kt) fills the whole icon bounds on this device/render path instead of masking glyph alpha. Fix: delete brush/SrcIn treatment; solid `tint` only (primary for active, onSurfaceVariant inactive). Glow optional behind tile, never over glyph. Add screenshot test / preview for every icon usage. Acceptance: zero filled squares; every icon is a recognizable glyph at 20-24dp.

### D4 P0 — Ambiguous power / on-off buttons
Screenshots: big power button top-left, reasoning chip labelled only "إيقاف" with purple square. User cannot tell what they control (Gateway? thinking?). Fix: remove standalone power button from chat header; Gateway state = small status dot in identity pill, tap opens status sheet with labelled start/stop. Reasoning control labelled with icon + level text ("التفكير: عالٍ") inside + sheet and as small chip in composer only when model supports it; never bare "إيقاف". Every icon-only control gets visible label or is a universally known glyph (menu, +, send, stop-while-streaming). Acceptance: first-time user can name each header/composer control without tapping.

### D5 P0 — Model list unrelated to selected provider
Screenshot: provider = NVIDIA Build, list shows gpt-4o / claude-sonnet-4-5 / gemini-2.5-pro / deepseek-chat / llama — a hardcoded generic catalog (Reasoning.kt modelsFor fallback ~lines 83-113) merged in ModelPicker.kt:86-88. Fix: list = discovered models for selected provider (`GET /models` with saved key) ∪ provider's own known catalog only; if no key/discovery fails, show honest empty state ("أدخل المفتاح لاكتشاف نماذج NVIDIA" + manual entry), never other companies' models. Switching provider reloads list; current model pinned at top with check. Acceptance: NVIDIA sheet contains only NVIDIA-served ids (incl. thinkingmachines/inkling-2-mini).

### D6 P1 — Provider brand icons, not robot
Screenshot: every model/provider row has same robot icon; sheet header purple square. Fix: bundle original brand marks (simple-icons style paths, check licenses/trademark use for identification) per provider family: NVIDIA, OpenAI, Anthropic, Google, DeepSeek, Qwen/Alibaba, Meta, xAI, Mistral, etc.; fallback = provider initial in tinted tile, never robot. Model rows inherit provider mark small. Acceptance: providers distinguishable by icon alone.

### D7 P0 — Thinking and message visually separate / ugly
Current: activity panel detached from answer bubble; three-dot bubble + separate boxes. Fix: implement target turn anatomy above — one assistant turn container: status line → collapsible reasoning (dimmed, start-bar) → tool rows → answer → footer actions. No avatar column repeating per message (or tiny once per turn), no heavy bubble around assistant text. Streaming: status line shows current action in human Arabic ("يبحث في الويب…", "يشغّل أمراً…") with elapsed. Acceptance: screenshot comparison vs DeepSeek pattern; reasoning clearly subordinate, answer primary.

### D8 P0 — Previous thinking disappears after next message
Cause: single global `chatActivity` list in UiState.kt:91, cleared on send (line 438); activity only rendered for last assistant message (ChatScreen.kt:222). Fix: move reasoning/tool steps into message model (`ChatMessage.activity: List<Step>`, persisted with session), render per-turn collapsed summary forever. Global list only as live buffer for in-flight turn, committed into message on completion/stop/error. Acceptance: send 3 messages; each assistant turn keeps its own "فكّر لمدة…" line expandable.

### D9 P1 — Useless copy
Examples: "وكيلك داخل Ubuntu على هاتفك…", "أجهّز Ubuntu وHermes تلقائياً…", drawer description paragraph, "يُحفظ في ~/.hermes/.env بصلاحيات 600" as placeholder. Fix: delete marketing/status filler; welcome = one short line + suggestion chips; technical paths only in Settings>About/diagnostics; placeholders are examples, not explanations. Arabic copy review pass, short Iraqi-friendly neutral. Acceptance: no paragraph >2 lines outside Settings/help.

### D10 P1 — Header identity clutter
Screenshot: power button + identity pill + robot tile + model line under header = 4 competing elements, model name truncated. Fix: header = menu (start), centered identity pill (dot + Hermes + status word), new-chat (end). Model chip moves into composer + sheet / tap identity pill opens model+reasoning sheet. No second model line. Acceptance: header height one row, nothing truncated.

### D11 P1 — Model sheet is light-themed inside dark app
Screenshot: bottom sheet white/light while app dark Night Ink. Fix: sheet uses app color scheme (surfaceContainer), drag handle, search field themed; test both themes. Also "تم" button oversized circle bottom-left, layout unbalanced — make full-width primary button or auto-apply on select (preferred: tap model = apply + close, no Done). Acceptance: sheet matches theme; one tap switches model.

### D12 P1 — Suggestion chips overflow/clipped
Screenshot: chips row clipped at edge, purple squares. Fix: horizontal scroll with edge fade + content padding, icon+label, hide when keyboard open or conversation started (or move into empty state only). Acceptance: chips fully reachable, not clipped mid-chip without fade affordance.

### D13 P2 — Drawer rows: badge/count and spacing
Skills badge "43" floating far from label; rows very tall/empty. Fix: badge adjacent to label, row height 52dp, section spacing tightened, active pill full width. Acceptance: drawer fits all sections without footer overlap.

## Fix order
1. D3 icons (root visual breakage) → 2. D8+D7 turn model & anatomy → 3. D5+D6+D11 model sheet truth+brands+theme → 4. D1+D10+D4 header/drawer cleanup → 5. D2 keyboard insets → 6. D9/D12/D13 copy & polish. Each step: build + emulator/device screenshot before next; no release until D1-D8 verified on screenshots.
