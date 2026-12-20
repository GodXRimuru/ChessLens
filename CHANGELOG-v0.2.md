# ChessLens v0.2 – status report

## Done (and how it was verified)
- Board "not detected" root cause fixed (ScanService): a VirtualDisplay only delivers a frame when screen content changes, so a static board never produced a second frame and `grab()==null` meant "retry forever". The last delivered frame is now cached and reused while searching; every 3rd failed attempt also hides the panel (it may sit on the board).  *Core reader verified on your Chess.com screenshot: board found, position read correctly (Nh6/e4), orientation correct. In-service behaviour = device test needed.*
- Overlay freeze/drag root causes fixed (FloatPanel/ScanService):
  1. the panel was set INVISIBLE for clean capture frames - an invisible view loses the touch stream mid-drag -> now alpha 0 and never scanned while dragging;
  2. drag detection lived only in onInterceptTouchEvent (not called for MOVE when no child took the DOWN) -> single tracker used by both callbacks;
  3. refresh() rebuilt views every 100 ms under the finger -> skipped while dragging, chip rebuilt only on change, prefs applied every ~8 ticks, status() de-duplicated;
  4. panel clamped to the screen, re-clamped on rotation.
- Capture lifecycle: rotation handled (VirtualDisplay.resize + new ImageReader), cheap drain() while paused, duplicate-start guard, single cleanup() path (removes views, callbacks, display, reader, projection), start errors stop the service cleanly, worker auto-restarts up to 4x with a fresh engine instead of dying silently.
- New pure-Java `Chess` (legal moves, castling, en passant, promotion, check/mate/stalemate, insufficient material, 50-move, threefold). **Passed: perft (start d3/d4, Kiwipete, positions 3-5) and ending tests.**
- New `Openings` + `assets/openings.txt` (123 lines, ECO/name/variation, matched by position so transpositions work; keeps last known opening after leaving theory). **Tests pass** (Najdorf B90, Italian, Nimzo E20, transposition). `book.txt` only holds positions (no names) so it is kept for the "Book" rating.
- `Engine.setStrength / bestMove / stopSearch / newGame` for play mode. **Tested against a fake UCI engine** (real Stockfish not available here).
- Build: versionName 0.2, Gradle `exportApk` task -> `app/build/export/ChessLens.apk` + `ChessLens_v0.2.apk`; workflow runs core tests, builds, verifies file/zip/package id, uploads both files, release uses the same names.
- Rating calculations remain unchanged; `GameTracker` now ignores low-confidence board scans before changing its position state.

## v0.2 continuation
- Added Play vs Stockfish with side and strength choices, legal-move highlights, last-move/check display, flip, undo, resign and automatic checkmate/draw results. UCI work is serialized on one background executor and games are saved to `GameStore`.
- Opening names from `Openings.identify()` are shown in Analysis and the expanded overlay; history now displays mode, result and opening, with replay, per-game delete and confirmed clear-all.
- Added haptics, sound and board-orientation preferences; refreshed Home and Splash styling.
- Board scanning reuses the known board rectangle instead of searching the full screen for every update, debounces changing positions, filters low-confidence scans, and restores the panel after each clean capture so unsuccessful scans do not leave it hidden. The default analysis depth is 12 (still configurable) for quicker move feedback.

## Validation and remaining device checks
- `tools/CoreTests.java` passes after these changes.
- GitHub Actions run 10 succeeded on `c98b858`; it compiled the Android sources, passed core tests, verified the APK package/zip and uploaded the `ChessLens-apk` artifact.
- The verified artifact is available at `app/build/export/ChessLens.apk` (and `ChessLens_v0.2.apk`).
- Device-only checks remain necessary for overlay drag/rotation, capture recovery, board detection and Stockfish gameplay on a phone.
