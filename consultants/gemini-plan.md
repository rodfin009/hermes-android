# Gemini plan (from ZIP review)
Root cause: icon/markdown/lottie libs installed in Gradle but unused; UI still Unicode glyphs repeated for conflicting functions; HermesScreen duplicates chat + 42 providers.
Plan: one icon lib (Lucide recommended), R8 on, activate markdown renderer + lottie + coil; full glyph->icon map per file/line; design system fixes (semantic colors, accent gradient, Arabic font IBM Plex Sans Arabic/Readex Pro, HermesIconButton 48dp); screen order per Muse logic with exact file edits; motion specs; 4-phase execution order. Full text in chat handoff 2026-12-26 08:54.
