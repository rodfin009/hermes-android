# Boot ABAB + Rust verdict 2026-12-29
Run 52559587435 SUCCESS. BEFORE (1.0.125 c54ea88) n=5 median gateway_health 8.5s values [10.0,8.5,8.7,8.1,8.4]; AFTER (1.0.127) n=5 median 8.7s [8.5,8.7,8.8,8.1,8.7]. No broker regression beyond noise.
Stage breakdown per run: app_supervise_start -> proot_launched ~5-6ms; proot -> health_ready ~7.8-7.9s (HERMES_BOOT_MS ~7860-7930 typical). Guest supervisor_start->gateway_launch ~35ms, hermes_exec immediate, health ~7.1-7.8s after exec.
Conclusion: >99% of boot is Python/Hermes import+init inside PRoot guest; Kotlin/Android layer ~0.1s. Converting app to Rust cannot materially speed Gateway startup. Rust verdict: NO full conversion; selective Rust only if a measured Kotlin hot path appears. Faster routes: keep Gateway alive (foreground service), lazy/deferred Hermes imports (upstream), bytecode precompile (done), avoid cold restart.
Emulator x86_64 numbers; real-device ARM64 unverified.
