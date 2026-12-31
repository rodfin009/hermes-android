# Internal 1.0.118 — workspace/wizard/revoke/pin (NOT published)
Run 52522026983 (1.0.117): part1 FAILED only 07-preview (back-sequence lost the + sheet);
screenshots inspected: 01 chat clean, 10 plus sheet exact 5 items. Capture was ~76s/shot
(dumpsys window windows in ensure_app) -> pidof. Preview sequence fixed.
Changes: canonical workspace ~/workspace bind-alias of filesDir/projects + legacy migration,
Arabic project names, project list/switch, git identity + dirty status, uploads to bind dir;
first-run wizard (install/provider/workspace/permissions, skippable, existing users skipped);
provider revocation on disconnect (GitLab/Slack/Linear/Google-url; Google per-service guarded
because revoke kills whole grant; GitHub impossible without client secret, honest banner);
payloads via stdin not cmdline; Hermes pinned v1.1.2 commit d8778557 + skip-browser/computer-use;
supervisor: no python probe, config rewrite only on change, watchdog 250ms until healthy;
screenshots CI environment screenshots-signing (owner must enable required reviewers;
separate CI debug Google client still recommended, parent/browser task).
Consultant briefs+bundles prepared in consultants/strict-evaluation/briefs|bundles (not sent).
Still open: token broker/Keystore + real Allow/Ask/Deny, per-account tokens, refresh use,
scope step-up, boot ABAB measured + Rust verdict, J0-J10 literal, re-evaluation, P1 register.
Gate NOT met. Published remains v1.0.89.
