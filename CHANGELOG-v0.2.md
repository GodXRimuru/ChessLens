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
- Existing rating code (Rater/Rating/Book/GameTracker) untouched.

## NOT done / NOT verified
- **ChessLens.apk was NOT built**: this environment has no Android SDK, no Gradle, no network. Run the GitHub Action; first build may reveal compile errors in the Android-side edits (they were only syntax/bracket checked, never compiled against android.jar).
- Not implemented: Play-vs-Stockfish screen (UI), opening card in Analysis/overlay, Game History upgrades (result/opening/replay/delete-all confirm), new Settings (sound/haptics/orientation), Home/Splash restyle to the reference images, low-confidence move filtering in GameTracker.
- Device-only tests needed: overlay drag/rotation, capture recovery, board detection in-service, Stockfish on phone.
