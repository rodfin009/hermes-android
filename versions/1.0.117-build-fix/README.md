# Internal 1.0.117 — build fix + send robustness (NOT published)
Run 52521428915 (1.0.116 head 0c83d09) FAILED all parts at Build APK:
BrowserScreen.kt platform declaration clash setUserControl(Z)V (var userControl + fun setUserControl).
No screenshots 49-64 exist from that run; any Nemotron success claim from it is false.
Fix: rename fun to updateUserControl. Capture send_prompt now verifies composer cleared
(text absent from UI dump) with up to 3 retries; NEMOTRONCHAT send verified+retry before shot 49.
