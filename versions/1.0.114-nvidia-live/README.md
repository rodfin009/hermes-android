# Internal 1.0.114 — Google AuthorizationClient + NVIDIA live-chat (emulator only, NOT published)

Combines unpushed internal 1.0.113 Google AuthorizationClient files with the
NVIDIA Nemotron live-chat audit fixes, one writer, branch screenshots-round2.
Published remains v1.0.89. No merge to main, no release.

Real NVIDIA probe 2026-12-29 (nvidia/nemotron-3-nano-omni-30b-a3b-reasoning):
reasoning_content separate from content; 144 reasoning chunks / 577 chars
(English) before 64 content chunks / 210 chars (Arabic), total 3.234s.
Mock gateway reproduces that rate/size (NEMOTRONCHAT) plus a <think>-in-content
gateway variant (THINKTAG).

Defects fixed this round:
- Reasoning step stayed running while the answer streamed ("يفكّر…" during
  writing, panel collapsed only at finish). First content delta now closes it.
- Long English reasoning dominated the screen in RTL. Running preview capped
  to the last 420 chars; direction follows the reasoning language (LTR/RTL).
- <think>...</think> merged into content leaked to the user. Split into the
  thinking panel, including tags cut across chunks; only when the reply
  starts with the tag.
- Streaming flush 50ms -> 34ms (~30/s) for ~90 chunks/s models.

Verification: screenshots workflow parts 2 (Links incl. 19g Google) and 3
(live chat incl. 49-53 Nemotron/think-tag) on the pushed head; screenshots
inspected visually and archived here after the run.
