# ChessLens

Reads the chess board on your Android screen (Chess.com app, green board, default pieces), tracks legal moves and analyzes
recognized positions locally with Stockfish. While a game is in progress, ChessLens displays a blue best-move arrow,
highlights its source and destination squares, and updates a floating evaluation panel. It also rates played moves and
supports full post-game review. Use live suggestions only where the platform and event rules permit them.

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
2. Open a supported Chess.com board. ChessLens tracks and analyzes the current position while the game is still in progress.
3. The floating panel shows the evaluation and recommended move; the transparent overlay draws its blue arrow and
   highlights the move's origin and destination. The panel can be paused, dragged, collapsed or expanded, and its opacity
   and arrows can be configured in Settings.
4. Played-move ratings are added as the position advances. Full-game review can be run separately from Analysis after
   stopping the live scanner.


## App screens (UI redesign)
Dark design system (palette in `Ui.java`, `res/values/colors.xml`), built in code with no extra dependencies.
- **Splash** - logo, glow, loading bar, checks the Stockfish binary, then opens the app.
- **Home** - analysis launch card, Stockfish/bot play, daily puzzle, PGN import, quick stats and recent games.
- **Play** - choose White/Black and one of three Stockfish strengths; play with legal-move highlights, check/last-move marks, flip, undo, resign and automatic game-end results.
- **Capture** - recording state, start/stop, permission status (overlay, notifications; tap to fix), capture rate (1/3/5 FPS), supported boards, privacy.
- **Analysis** - board with live best-move suggestions or saved-game review, evaluation bar/graph, opening identification, move ratings, playback and flip.
- **Library** - stored games (newest first, max 50) with result, opening, mode, mini board, accuracy, search (date, move or rating) and filters; tap Replay, long-press to delete one, or clear all with confirmation.
- **Stats** - local win-rate, result, move-quality and opening summaries; rating stays unreported until the app tracks a rating.
- **PGN** - import multiple validated games from a selected file and export an individual game from history.
- **Training** - offline legal-move practice from a small bundled set of checked mate-in-one puzzles, with hints, next/previous, replayable positions, daily completion count and streak.
- **Analysis** - evaluation graph and side/phase accuracy are available for engine-rated games; imported PGN replays do not claim engine evaluations.
- **Settings** - evaluation bar, arrow, badges, haptics, sound, board orientation, engine, overlay, capture, notification settings, version, reset. Changes save immediately (no Save button). Seven primary destinations stay in the bottom bar; Library and Openings remain accessible from Home.
- **Engine / Overlay / Capture settings** - threads, hash, depth, live analysis time; panel size, opacity, arrow/badges; capture rate.
- **Floating evaluator** (`FloatPanel.java`) - collapsed bubble, expanded card, minimal pill; drag to move; pause/resume, hide/show arrows, open app, minimal view, close. Position and size are remembered.

Games are stored in `files/games.json`. A new game starts when the service starts, after a 10 minute pause, or after 250 moves.
"Accuracy" is an evaluation-based expected-score loss estimate; it is not Chess.com's proprietary formula.

## What is tested and what is not
- Desktop `CoreTests`, `BotTests` and engine-backed `ReviewTests` have been run, including a legal best-move search, review cancellation, mate scoring and saved-game analysis.
- The Android Gradle/aapt2 build and APK packaging have not been run in this environment. No Android device or emulator testing has been performed; Android 13 permissions, foreground capture, rotation, panel touch and on-device resource use remain unverified.
- Chess glyphs on the board (Analysis/Library) use the system font. If a device shows boxes, a piece-image set is needed.

## Known limits (not in the reference designs' scope of what the engine can do)
- The screen scanner does not infer a game's final result or opponent details; play-mode games do record checkmate, resignation and draw results.
- Not implemented because there is no backing feature: account profile, language, themes other than dark, cloud evaluation, Syzygy, contempt, multi-PV setting, capture resolution, screenshot saving, update check, step back/forward of the real game from the overlay.
- Threads, hash, depth, live search time, FPS, opacity, arrows and badges apply while running. "Floating evaluator" on/off applies at the next start. Stockfish searches only after a recognized position change; weak-confidence scans are ignored and known-board scans avoid repeating the full-screen board search.
- Starting size of the panel is remembered from the last use or the Overlay settings.

## Core logic tests (original)
- Earlier desktop tests covered board finding, piece reading, orientation (10 real screenshots, 640/640 squares), engine link and full-game rating.
- Screen capture, the overlay, and Android build packaging have not been run on a phone or emulator in this delivery.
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
- Includes PGN parsing/export, accuracy metrics, a touch-selectable evaluation graph, full-game Stockfish review with cancellation, persistent review results, and live engine suggestions.
- Engine depth, live search time, threads, hash, candidate lines, capture rate and overlay appearance are configurable. Position analysis is triggered by recognized board changes and cached; captured frames are not individually sent to Stockfish.
- The offline training set remains deliberately small: four checked easy mate-in-one puzzles, not a full tactical curriculum.
- Android build and device validation status is reported with each delivery; desktop tests do not imply phone testing.

## Bots (new)
Home > **Play vs bots**. Eight starter bots, plus **Create a bot** to build your own: pick the engine (Stockfish, Patricia, mcu-max),
target strength, how often it plays a deliberate weaker move, how much it varies, thinking time and whether it uses the opening book.
Share a bot with **Edit > Share** (copies text) and **Import a bot from clipboard**. See `NEXT.md` for what is tested and what is still to do.
