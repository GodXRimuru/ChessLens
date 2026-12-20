# ChessLens - bots build: what is done, what is left

## Done in this drop
- **Engine list** (`core/EngineSpec`): Stockfish, Patricia, mcu-max are real; "Maia (Lc0)" is listed as coming soon.
  Settings > Engine Configuration now shows which engines are installed in the APK.
- **Bot Builder** (Home > Play vs bots): 8 starter bots, create/edit/delete your own, share by copying text, import from the clipboard.
  A bot = engine + target Elo + deliberate mistakes % + variety + thinking time + opening book on/off + name + avatar.
- **Bot brain** (`core/BotPlayer`): opening book first, then the engine's own strength limit (Stockfish UCI_Elo, Patricia Skill_Level,
  mcu-max search size), then human-like slips chosen from the engine's top 4 lines (random legal move for mcu-max, which has no candidate lines).
- **Play screen** accepts a bot; games are saved with the bot's name.
- **CI**: `scripts/build-engines.sh` compiles Patricia and mcu-max with the Android NDK on GitHub's runner; sources are in `engines/`.
- **Tests**: `tools/BotTests.java` (runs in CI), `tools/BotLeague.java` (desktop bot matches + calibration).

## Tested here (desktop, real engines)
- Every starter bot returns legal moves through the real Stockfish, Patricia and mcu-max programs.
- Strength ladders go the right way: Patricia 1400 beats 1000 (6-0), 1800 beats 1400 and 2200 beats 1800 (about 83%), Stockfish 2000 beats 1500 (83%).
- mcu-max was fitted against Patricia's documented Elo levels: ~570 (20 nodes), ~1010 (60), ~1140 (200), ~1560 (800), ~1830 (3000), ~2070 (10000).
  Only 4 games per pairing, so treat these as +-150 Elo. Your own CoreTests still pass (perft etc.).
- The whole app compiles against the Android API. Patricia also builds without x86 SIMD (needed for phones).

## NOT tested
- Nothing here has run on a phone: the new screens, the NDK build of Patricia/mcu-max (script untested with a real NDK).
- If the GitHub build fails, copy the red error text from the Actions run.

## Left to do (in this order)
1. Run the build, fix whatever the first real NDK build complains about (most likely Patricia's `-march` / incbin path).
2. **Maia through Lc0**: lc0 and maia-chess sources are uploaded but not integrated. Needs: Lc0 CPU build for Android (meson, Eigen or BLAS backend),
   Maia weights (maia-1100..1900 from maia-chess `maia_weights`), `EngineSpec` entry `ready=true`, `BotPlayer` using `go nodes 1` with `WeightsFile`
   chosen by Elo, and a "human-like" tag in the bot builder. Risky: Lc0 on a phone CPU.
3. **Obsidian** cannot run on phones as shipped (x86 SIMD only, no ARM or plain fallback). Options: skip, port, or use PlentyChess/Reckless instead.
4. **Fairy-Stockfish**: only worth it with variants; the app's rules code is standard chess only.
5. Bot-vs-bot league screen and a per-bot played record / Elo; more games for the mcu-max calibration.
6. Second-opinion mode (two engines must agree before Brilliant/Great).
7. Puzzles (Lichess database subset in SQLite, puzzle rating, mistakes-to-puzzles), Coach (weakness profile, daily plan), Learning (opening and endgame trainers).
8. Stockfish bots cannot go below 1320 Elo (engine limit); use Patricia or mcu-max for weaker bots.

## Prompt to continue (paste into a new chat with this zip attached)
> I'm continuing ChessLens (zip attached, see NEXT.md). The bots build is done: engine list, Bot Builder, Patricia and mcu-max in CI.
> First, here is the error output from my GitHub Actions run: <paste, or say "it built fine">. Fix any build problems.
> Then integrate Maia through Lc0 (I attached lc0-master.zip and maia-chess-master.zip again): build Lc0 for Android with a CPU backend,
> add the Maia weights, make EngineSpec "maia" ready, and teach BotPlayer to use it for human-like bots (1100-1900).
> After that start the puzzles module (Lichess puzzle database subset, puzzle rating, mistakes-to-puzzles) and the Coach (weakness profile and daily plan).
> Deliver whatever is finished even if incomplete and tell me what is left, because my usage can run out.
