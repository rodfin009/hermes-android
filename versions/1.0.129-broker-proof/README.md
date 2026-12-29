# Internal 1.0.129 broker proof (NOT published)
- Debug-only seedDebugBrokerProof phases 1-5: seeded labelled GitHub accounts in Keystore vault, real broker 127.0.0.1:8767 calls: read ALLOW (expired+refresh attempt -> upstream 401), second account + active switch, write ASK reject, write ASK approve -> needs_step_up, background DENY 403, disconnect purge + broker secret rotate.
- Streaming: segment text StringBuilder (delta append O(1), materialize on flush); gfxinfo framestats around Nemotron mock stream parsed by measure-streaming.py.
- 41+Custom guard unchanged. Published v1.0.89; gate not met until run + J0-J10 + re-evaluation.

Run 52565541622: parts1+3 SUCCESS, part2 FAIL read-allow log missing (phase1 killed before upstream returned); write Ask reject/approve-stepup, background deny, purge/rotate proven in logcat; Ask dialog screenshot inspected. Streaming framestats emulator swiftshader n=114 p50=172.2 p95=283.5 p99=319.3ms — emulator-only, not device claim. Capture wait fixed, rerun pending.
