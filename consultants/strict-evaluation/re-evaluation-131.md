# Strict re-evaluation — internal 1.0.131 merged candidate
Verdict: NO-GO publish. Published v1.0.89. Wabi batch1: 9 agents/3 groups + tenth leader, 7m32s, NO-GO B1-B12; verified fixes integrated, emulator run 52643813553 parts1-4 SUCCESS head 97db240.
## Decisions (safe defaults implemented, Riyad may override)
- Guest scripts: bundled signed-APK scripts only. Remote script fetch from main removed; Settings update restores bundled assets atomically. Hermes installer script itself still mutable-downloaded (commit pinned, hash logged only) = blocker/waiver, no invented hash.
- Chat retention: local history not deleted by request cap; request context last 30 valid messages, images latest user only. Archive caps existing: 6 sessions, 200 messages/session, 20000 chars/message; archived images not restored (honest limit). Archive IO, every 5000 streamed chars + completion; new-chat snapshot IO with explicit session id.
## Fixed in re-evaluation pass
- Browser preview self-grant closed: model profile=preview grants nothing; app/user grants specific loopback origin (not 8642), persisted preview_origins.
- Origin normalized lowercase/trailing-dot. Browser token tmp+0600+rename host+guest.
- Raw e.message removed from provider/model UI errors; fixed Arabic.
- Capture: ANR dialog saved + fail (not dismissed silently); camera deny banner asserted; persisted 20-tab count asserted; CAPTCHA page asserted.
## Remaining blockers
P0: Hermes installer script pinning/signature or Riyad waiver; signing CI Required reviewers owner + pinned cert assertion value; real-device REDMI/HyperOS (OAuth consent, Nemotron real Gateway, CAPTCHA solving, reboot/background, frame/keyboard).
P1/evidence: J0/J1/J4 seeded/mock-labelled not literal real install/provider/project; J6 real login/model browser actions; J7 reboot/orphans; J9 device performance; candidate archive lacks full shots/logs/APK hash/cert manifest for final head until new emulator run artifacts archived.
41+Custom preserved; logos untouched.
## Additional fixes after 3-evaluator pass
- Release workflow main-ref guard + signing environment; broker GET read allowlist fail-closed (unknown/mutating GET = write), approval dialog shows body preview; rootfs backup restore checked; vault .bak recovery; scripts asset filter .sh/.py; history 60k char budget; measure-streaming fail-closed + pipefail; capture app-death fail.
- Still NO-GO: installer pinning, broker full endpoint allowlist/body-informed consent limits, signing reviewers/cert value, literal J0/J4/J10 upgrade, device.

## Broker allowlist + installer pinning (2026-12-30, local unpushed)
- TokenBroker: per-service method+path endpoint allowlist (github/gitlab/slack/linear/gmail/calendar/drive/docs/sheets/contacts/tasks/outlook), fail-closed 403 endpoint_not_allowed before account/permissions. Broker proof phase1 adds GET /admin/keys, capture asserts endpoint-not-allowed 403.
- Hermes installer script verified source: NousResearch/hermes-agent scripts/install.sh at pinned commit d8778557d325ba4ad5c7da02ec9717c7e7b72e66, git blob 2e46f09adc77ae06647a497a11b4fae55fe1f664, 74213 bytes, sha256 3ed57075cda8a8301b3f39347852db0dbaad6fdd9c2f3c92c8719fd7b93cb084 (computed from GitHub API blob content, not invented).
- Required edit (NOT applied): install-hermes.sh download pinned raw scripts/install.sh at that commit instead of mutable hermesagent.com/install.sh, verify sha256 equals above, exit 1 on mismatch before bash.
- BLOCKER: execution-risk check on reading install-hermes.sh prohibits editing/building/testing/running its content without explicit user go-ahead. Changes above are local only, unpushed, no emulator run. Published v1.0.89, NO-GO unchanged.
