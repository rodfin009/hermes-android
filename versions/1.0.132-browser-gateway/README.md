# 1.0.132 browser + gateway layer
Emulator run 52899533929 parts1/2/3/4 SUCCESS (part2 rerun), head ce15afd.
Model browser one interface: state/open/read DOM refs+bbox/iframe/click/type/scroll/tap coordinate+drag/press/wait/screenshot image/switch/close/back/reload/upload workspace/download, tabs/profiles/takeover/per-site Allow-Ask-Deny, sensitive password/OTP/card/payment blocked. Proof MODEL BROWSER COMMANDS OK: CAPTCHA checkbox clicked, coordinate tap, type, sensitive blocked, upload browser-proof.txt, download.txt.
Gateway our layer: config YAML sync skipped when applied, supervisor backoff 5s->1s cap30, Kotlin 2s->0.5s cap30, UI starting poll 1.5s->0.4s, restart delay 1.5s->0.2s, ERROR start cancels backoff immediately. Prior emulator health median 8.5-8.7s; no new ABAB claimed. Device minute likely backoff/UI status/HyperOS kill.
Signing CI left as-is. Publish ordered immediately.
