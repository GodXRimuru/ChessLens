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
4. Open **Releases** on the repo, download `app-debug.apk`, install it (allow "install unknown apps").
   If the build fails, open the failed run, copy the red error text and send it to Claude.

## Using it
1. Open ChessLens, tap **Start**, allow *Display over other apps*, notifications and screen capture.
2. Open Chess.com: a game review (step through with Forward/Back) or a bot game.
3. After each move a badge appears on the square it was played to. The arrow shows Stockfish's best move
   (green when you played it, orange otherwise).
4. The first position you open is only remembered; ratings start from the next move you step to.
   Jumping around the move list resets it (a move can only be rated when the previous position was seen).

## What is tested and what is not
- Tested on the desktop (Java): board finding, piece reading, orientation (10 real screenshots, 640/640 squares), engine link, rating of a full game.
- Not tested on a phone: screen capture, overlay, the Gradle build. These compile against the Android API but have never run on a device.
- Tricky and Miss are approximations; Chess.com's exact rules are not public.
- Only the Chess.com green theme with the default piece set is supported. Other themes need new templates (see `tools/JvmTest.java`, which trains them from starting-position screenshots).
- Stockfish is GPL-3.0. If you share the APK with others you must also share the source.

## Layout
- `app/src/main/java/com/chesslens/core` - board reader, engine link, rating rules (plain Java, no Android code)
- `app/src/main/java/com/chesslens/app` - screen capture service, overlay, badges, main screen
- `app/src/main/assets` - learned piece shapes (`templates.txt`) and opening-theory positions (`book.txt`)
- `tools/JvmTest.java` - desktop test and template trainer
