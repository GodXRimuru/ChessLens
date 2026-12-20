# ChessLens

Reads the chess board on your Android screen (Chess.com app, green board, default pieces), rates every move with Stockfish
and draws a badge (Brilliant, Great, Best, Excellent, Good, Book, Tricky, Inaccuracy, Mistake, Miss, Blunder) plus an arrow
for the engine's best move right on the board.

Use it to review games and for analysis videos. Do not use it during live rated games - the best-move arrow is cheating there.

## Get the APK (phone only, using GitHub)
1. On github.com create a new repository (e.g. `chesslens`). Public repos get free build minutes.
2. In Termux:
   ```
   pkg install git unzip
   termux-setup-storage
   cd ~/storage/downloads
   unzip ChessLens.zip && cd chesslens
   git init && git add . && git commit -m "ChessLens"
   git branch -M main
   git remote add origin https://github.com/YOUR_NAME/chesslens.git
   git push -u origin main
   ```
   (GitHub asks for your username and a personal access token as the password: Settings > Developer settings > Tokens, tick `repo` and `workflow`.)
3. On the repo page open **Actions** > **Build APK** and wait (about 5-10 minutes).
4. Open **Releases** on the repo, download `ChessLens.apk`, install it (allow "install unknown apps").
   If the build fails, open the failed run, copy the red error text and send it to Claude.

## Using it
1. Open ChessLens, tap **Start Analysis**, allow *Display over other apps*, notifications and screen capture.
2. Open Chess.com: a game review (step through with Forward/Back) or a bot game.
3. After each move a badge appears on the square it was played to. The arrow shows Stockfish's best move
   (green when you played it, orange otherwise).
4. The first position you open is only remembered; ratings start from the next move you step to.
   Jumping around the move list resets it (a move can only be rated when the previous position was seen).


## App screens (UI redesign)
Dark design system (palette in `Ui.java`, `res/values/colors.xml`), built in code with no extra dependencies.
- **Splash** - logo, glow, loading bar, checks the Stockfish binary, then opens the app.
- **Home** - start/stop analysis, screen-capture and Stockfish status, quick stats and recent games from stored data.
- **Play** - choose White/Black and one of three Stockfish strengths; play with legal-move highlights, check/last-move marks, flip, undo, resign and automatic game-end results.
- **Capture** - recording state, start/stop, permission status (overlay, notifications; tap to fix), capture rate (1/3/5 FPS), supported boards, privacy.
- **Analysis** - board with best-move arrow, evaluation bar, opening identification, best move + rating, move list, first/previous/next/last and flip. Follows the live game, or replays a saved game from Library.
- **Library** - stored games (newest first, max 50) with result, opening, mode, mini board, accuracy, search (date, move or rating) and filters; tap Replay, long-press to delete one, or clear all with confirmation.
- **PGN** - import multiple validated games from a selected file and export an individual game from history.
- **Training** - offline legal-move practice from a small bundled set of checked mate-in-one puzzles, with hints, next/previous, replayable positions, daily completion count and streak.
- **Analysis** - evaluation graph and side/phase accuracy are available for engine-rated games; imported PGN replays do not claim engine evaluations.
- **Settings** - evaluation bar, arrow, badges, haptics, sound, board orientation, engine, overlay, capture, notification settings, version, reset. Changes save immediately (no Save button).
- **Engine / Overlay / Capture settings** - threads, hash, depth; panel size, opacity, arrow/badges; capture rate.
- **Floating evaluator** (`FloatPanel.java`) - collapsed bubble, expanded card, minimal pill; drag to move; pause/resume, hide/show arrows, open app, minimal view, close. Position and size are remembered.

Games are stored in `files/games.json`. A new game starts when the service starts, after a 10 minute pause, or after 250 moves.
"Accuracy" is an evaluation-based expected-score loss estimate; it is not Chess.com's proprietary formula.

## What is tested and what is not
- Compiles with `javac` against `android.jar` (API 33) with a stub `R`: all Java sources. San notation and the accuracy formula were run on the desktop.
- NOT run: Gradle/aapt2 build, resource packaging, any screen on a device or emulator, the floating panel, dragging, game saving. Layouts are untested on real screen sizes.
- Chess glyphs on the board (Analysis/Library) use the system font. If a device shows boxes, a piece-image set is needed.

## Known limits (not in the reference designs' scope of what the engine can do)
- The screen scanner does not infer a game's final result or opponent details; play-mode games do record checkmate, resignation and draw results.
- Not implemented because there is no backing feature: account profile, language, themes other than dark, cloud evaluation, Syzygy, contempt, multi-PV setting, capture resolution, screenshot saving, update check, step back/forward of the real game from the overlay.
- Threads, hash, depth, FPS, opacity, arrows and badges apply while running. "Floating evaluator" on/off applies at the next start. Scans with weak piece-template confidence are ignored, and known-board scans avoid repeating the full-screen board search.
- Starting size of the panel is remembered from the last use or the Overlay settings.

## Core logic tests (original)
- Tested on the desktop (Java): board finding, piece reading, orientation (10 real screenshots, 640/640 squares), engine link, rating of a full game.
- Not tested on a phone: screen capture, overlay, the Gradle build. These compile against the Android API but have never run on a device.
- Tricky and Miss are approximations; Chess.com's exact rules are not public.
- Only the Chess.com green theme with the default piece set is supported. Other themes need new templates (see `tools/JvmTest.java`, which trains them from starting-position screenshots).
- Stockfish is GPL-3.0. If you share the APK with others you must also share the source.

## Layout
- `app/src/main/java/com/chesslens/core` - board reader, engine link, rating rules (plain Java, no Android code)
- `app/src/main/java/com/chesslens/app` - screen capture service, overlay, floating panel, badges, all screens, settings and game storage
- `app/src/main/assets` - learned piece shapes (`templates.txt`) and opening-theory positions (`book.txt`)
- `tools/JvmTest.java` - desktop test and template trainer


## v0.2 changes (see CHANGELOG-v0.2.md)

## v0.3 work in progress
- Added PGN parsing/export, evaluation-based accuracy metrics, an evaluation graph, persistent board display preferences, and the initial offline mate-in-one training set.
- The training set is deliberately small and labelled only as easy mate-in-one practice. It does not yet provide the requested full tactical curriculum, puzzle difficulty range, or generated puzzles.
- This is a partial v0.3 implementation, not the complete feature set. Training progress UI, repertoire management, full game review, advanced engine/MultiPV controls, statistics/profile, and broader navigation remain unimplemented.
- Automated core tests cover PGN round trips and validation, metrics bounds/side/phase behavior, and the included puzzle solutions. Android build and device validation are pending for this work.

## Bots (new)
Home > **Play vs bots**. Eight starter bots, plus **Create a bot** to build your own: pick the engine (Stockfish, Patricia, mcu-max),
target strength, how often it plays a deliberate weaker move, how much it varies, thinking time and whether it uses the opening book.
Share a bot with **Edit > Share** (copies text) and **Import a bot from clipboard**. See `NEXT.md` for what is tested and what is still to do.
