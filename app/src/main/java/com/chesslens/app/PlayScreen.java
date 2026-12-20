package com.chesslens.app;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import com.chesslens.core.Chess;
import com.chesslens.core.BotPlayer;
import com.chesslens.core.BotSpec;
import com.chesslens.core.Book;
import com.chesslens.core.Engine;
import com.chesslens.core.Fen;
import com.chesslens.core.Openings;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Play against Stockfish. All UCI process access is serialized on one worker. */
final class PlayScreen extends Screen {
    private static final String[] LEVELS = {"Beginner", "Club", "Strong"};
    private final ExecutorService engineWorker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final int[] skills = {2, 8, 15}, elos = {1320, 1800, 2300}, moveTimes = {180, 400, 750};
    private LinearLayout setup, gameArea, options;
    private BoardView board;
    private TextView status, opening, turn, sideLabel;
    private Chess chess;
    private Game game;
    private Engine engine;
    private int level = 1, selected = -1, lastFrom = -1, lastTo = -1, openingPlies = -1;
    private boolean whiteSide = true, flipped, busy, ended, destroyed; private int positionVersion;
    private List<String> legal = new ArrayList<>();

    private final BotSpec bot; private BotPlayer botPlayer; private Book bookCache;
    PlayScreen(MainActivity a) { this(a, null); }
    PlayScreen(MainActivity a, BotSpec bot) { super(a); this.bot = bot; }
    private String oppName() { return bot == null ? "Stockfish" : bot.name; }
    private Book book() { if (bookCache == null) { try { bookCache = Book.load(a.getAssets().open("book.txt")); } catch (IOException ignored) {} } return bookCache; }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        root.addView(Ui.topBar(a, "Play vs " + oppName(), a::pop, null));

        setup = Ui.vbox(a);
        options = Ui.vbox(a);
        options.addView(Ui.label(a, "Choose your side"));
        options.addView(Ui.segRow(a, "Play as", new String[]{"White", "Black"}, 0, i -> whiteSide = i == 0));
        if (bot == null) {
            options.addView(Ui.label(a, "Engine strength"));
            options.addView(Ui.segRow(a, "Difficulty", LEVELS, level, i -> level = i));
        } else {
            options.addView(Ui.label(a, bot.emoji + "  " + bot.name));
            options.addView(Ui.text(a, bot.engine().name + " \u00B7 about " + bot.elo + " Elo \u00B7 " + bot.blunder + "% deliberate slips", 13, Ui.TEXT2, false));
        }
        TextView hint = Ui.text(a, "You can undo a turn, flip the board, or resign at any time.", 12, Ui.TEXT2, false);
        hint.setPadding(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 18)); options.addView(hint);
        setup.addView(options);
        setup.addView(Ui.button(a, "Start game", true, v -> startGame()), Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));
        root.addView(setup, new LinearLayout.LayoutParams(-1, 0, 1));

        gameArea = Ui.vbox(a);
        LinearLayout info = Ui.hbox(a); turn = Ui.text(a, "", 15, Ui.TEXT, true); info.addView(turn, Ui.weight(1));
        sideLabel = Ui.text(a, "", 11.5f, Ui.TEXT2, true); info.addView(sideLabel); info.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 8));
        gameArea.addView(info);
        board = new BoardView(a); board.setCoords(true); board.setOnSquareTapListener(this::tap);
        LinearLayout boardHolder = Ui.hbox(a); boardHolder.setGravity(Gravity.CENTER); boardHolder.addView(board, new LinearLayout.LayoutParams(-1, -2));
        gameArea.addView(boardHolder, new LinearLayout.LayoutParams(-1, 0, 1));
        opening = Ui.text(a, "Opening \u00B7 identifying...", 12.5f, Ui.TEXT2, false);
        opening.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 4)); gameArea.addView(opening);
        status = Ui.text(a, "", 13, Ui.TEXT2, false); status.setGravity(Gravity.CENTER);
        status.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10)); gameArea.addView(status);
        LinearLayout buttons = Ui.hbox(a); buttons.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 8)); buttons.setBackgroundColor(Ui.BG2);
        buttons.addView(Ui.button(a, "Undo", false, v -> undo()), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(Ui.button(a, "Flip", false, v -> { flipped = !flipped; refreshBoard(); }), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(Ui.button(a, "Restart", false, v -> restart()), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(Ui.button(a, "Resign", false, v -> resign()), new LinearLayout.LayoutParams(0, -2, 1));
        gameArea.addView(buttons);
        root.addView(gameArea, new LinearLayout.LayoutParams(-1, 0, 1));
        gameArea.setVisibility(View.GONE);
        return root;
    }

    @Override void onShow() {
        destroyed = false;
        if (game != null && !ended && !busy && chess != null && chess.whiteToMove() != whiteSide) searchEngineMove();
    }

    @Override void onHide() {
        if (engine != null) engine.stopSearch();
    }

    private void startGame() {
        chess = new Chess();
        game = new Game(); game.id = System.currentTimeMillis(); game.started = game.id; game.updated = game.id;
        game.userWhite = whiteSide; game.mode = "Play vs " + oppName(); game.result = "In progress";
        game.headers.put("Event", "ChessLens vs " + oppName()); game.headers.put("Site", "ChessLens");
        game.headers.put("Date", new java.text.SimpleDateFormat("yyyy.MM.dd", java.util.Locale.US).format(new java.util.Date(game.started)));
        game.headers.put("Round", "-"); game.headers.put("White", whiteSide ? "Player" : oppName());
        game.headers.put("Black", whiteSide ? oppName() : "Player");
        flipped = !Prefs.whiteBottom(a); selected = -1; lastFrom = lastTo = -1; ended = false; busy = false; openingPlies = -1;
        positionVersion++;
        setup.setVisibility(View.GONE); gameArea.setVisibility(View.VISIBLE);
        status.setText("Starting " + oppName() + "..."); updateBoard();
        engineWorker.execute(() -> {
            try {
                Engine e = engine();
                e.newGame();
                if (bot == null) e.setStrength(skills[level], elos[level]);
                else { botPlayer = new BotPlayer(e, bot, book(), System.nanoTime()); botPlayer.configure(); }
                main.post(() -> {
                    if (destroyed || game == null) return;
                    status.setText("Your move");
                    if (chess.whiteToMove() != whiteSide) searchEngineMove();
                });
            } catch (IOException e) { showEngineError(e); }
        });
    }

    private Engine engine() throws IOException {
        if (engine == null) {
            File exe = new File(a.getApplicationInfo().nativeLibraryDir, bot == null ? "libstockfish.so" : bot.engine().lib);
            if (!exe.isFile()) throw new IOException(oppName() + " is not included in this build.");
            engine = new Engine(exe.getPath(), 1, Math.max(16, Math.min(64, Prefs.hash(a))));
        }
        return engine;
    }

    private void tap(int square) {
        if (game == null || ended || busy || chess.whiteToMove() != whiteSide) return;
        if (selected < 0) {
            char piece = chess.pieceAt(square);
            if (piece == 0 || Character.isUpperCase(piece) != whiteSide) return;
            legal = chess.legalMovesFrom(square); selected = square; Ui.feedback(a); refreshBoard(); return;
        }
        if (square == selected) { selected = -1; legal.clear(); refreshBoard(); return; }
        String prefix = Fen.sqName(selected) + Fen.sqName(square);
        String move = null;
        for (String candidate : legal) if (candidate.startsWith(prefix) && (move == null || candidate.endsWith("q"))) move = candidate;
        if (move == null) {
            char piece = chess.pieceAt(square);
            if (piece != 0 && Character.isUpperCase(piece) == whiteSide) {
                legal = chess.legalMovesFrom(square); selected = square; Ui.feedback(a); refreshBoard();
            } else { selected = -1; legal.clear(); refreshBoard(); }
            return;
        }
        applyMove(move);
    }

    private void applyMove(String uci) {
        if (!chess.isLegal(uci)) { status.setText("The move was rejected as illegal."); return; }
        String san = chess.san(uci);
        if (!chess.play(uci)) { status.setText("The move was rejected as illegal."); return; }
        lastFrom = Fen.sq(uci.substring(0, 2)); lastTo = Fen.sq(uci.substring(2, 4));
        Game.Move move = new Game.Move(); move.white = !chess.whiteToMove(); move.san = san; move.uci = uci;
        move.bestSan = ""; move.best = ""; move.label = "Played"; move.fen = chess.fen(); move.playedTo = lastTo;
        move.bestFrom = move.bestTo = -1; move.evalCp = 0; move.loss = 0;
        synchronized (game) { game.moves.add(move); game.updated = System.currentTimeMillis(); }
        positionVersion++;
        selected = -1; legal.clear(); Ui.feedback(a); updateBoard(); updateOpening();
        if (finishIfEnded()) { GameStore.save(a, game); return; }
        GameStore.save(a, game);
        if (chess.whiteToMove() != whiteSide) searchEngineMove();
        else status.setText("Your move");
    }

    private void searchEngineMove() {
        if (game == null || ended || busy || chess == null) return;
        busy = true; status.setText(oppName() + " is thinking...");
        final List<String> moves; final int searchedVersion = positionVersion; synchronized (game) {
            moves = new ArrayList<>(); for (Game.Move move : game.moves) moves.add(move.uci);
        }
        engineWorker.execute(() -> {
            try {
                Engine eng = engine();
                String best = bot == null ? eng.bestMove(Fen.START, moves, moveTimes[level]) : botPlayer.chooseMove(Fen.START, moves);
                main.post(() -> {
                    if (destroyed || game == null || ended || searchedVersion != positionVersion) return;
                    busy = false;
                    if (best == null || !chess.isLegal(best)) { handleEngineFailure(new IOException(oppName() + " returned no legal move.")); return; }
                    applyMove(best);
                });
            } catch (IOException e) { main.post(() -> { if (searchedVersion == positionVersion) { busy = false; handleEngineFailure(e); } }); }
        });
    }

    private boolean finishIfEnded() {
        Chess.End end = chess.end();
        if (end == Chess.End.NONE) return false;
        ended = true; busy = false;
        switch (end) {
            case CHECKMATE: game.result = (chess.whiteToMove() ? "Black" : "White") + " wins \u00B7 Checkmate"; game.pgnResult = chess.whiteToMove() ? "0-1" : "1-0"; break;
            case STALEMATE: game.result = "Draw \u00B7 Stalemate"; game.pgnResult = "1/2-1/2"; break;
            case INSUFFICIENT: game.result = "Draw \u00B7 Insufficient material"; game.pgnResult = "1/2-1/2"; break;
            case FIFTY: game.result = "Draw \u00B7 50-move rule"; game.pgnResult = "1/2-1/2"; break;
            default: game.result = "Draw \u00B7 Threefold repetition"; game.pgnResult = "1/2-1/2"; break;
        }
        status.setText(game.result); updateBoard(); GameStore.save(a, game); return true;
    }

    private void undo() {
        if (game == null || game.moves.isEmpty()) return;
        busy = false; ended = false;
        positionVersion++;
        int remove = game.moves.size() >= 2 ? 2 : 1;
        synchronized (game) { while (remove-- > 0) game.moves.remove(game.moves.size() - 1); }
        game.result = "In progress"; game.pgnResult = "*"; rebuildPosition(); updateOpening(); updateBoard(); GameStore.save(a, game);
        status.setText(chess.whiteToMove() == whiteSide ? "Your move" : "Stockfish to move");
        if (chess.whiteToMove() != whiteSide) searchEngineMove();
    }

    private void rebuildPosition() {
        chess = new Chess(); lastFrom = lastTo = -1;
        synchronized (game) {
            for (Game.Move move : game.moves) {
                chess.play(move.uci);
                lastFrom = Fen.sq(move.uci.substring(0, 2)); lastTo = Fen.sq(move.uci.substring(2, 4));
            }
        }
        selected = -1; legal.clear();
    }

    private void restart() {
        if (game == null || game.moves.isEmpty()) return;
        new AlertDialog.Builder(a).setTitle("Restart this game?")
                .setMessage("The current game position will be cleared.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restart", (dialog, which) -> {
                    positionVersion++;
                    chess = new Chess();
                    game.moves.clear(); game.result = "In progress"; game.pgnResult = "*"; game.updated = System.currentTimeMillis();
                    selected = -1; legal.clear(); lastFrom = lastTo = -1; ended = false; busy = false;
                    updateOpening(); updateBoard(); GameStore.save(a, game);
                    status.setText("Your move");
                    if (chess.whiteToMove() != whiteSide) searchEngineMove();
                    else updateBoard();
                }).show();
    }

    private void resign() {
        if (game == null || ended) return;
        new AlertDialog.Builder(a).setTitle("Resign this game?")
                .setMessage("This game will be saved as a loss.")
                .setNegativeButton("Keep playing", null)
                .setPositiveButton("Resign", (dialog, which) -> {
                    ended = true; busy = false;
                    game.result = (whiteSide ? "Black" : "White") + " wins \u00B7 Resignation";
                    game.pgnResult = whiteSide ? "0-1" : "1-0";
                    status.setText(game.result); GameStore.save(a, game);
                }).show();
    }

    private void updateOpening() {
        if (game == null) return;
        Game target = game; int count = target.moves.size();
        if (openingPlies == count) return;
        openingPlies = count; opening.setText("Opening \u00B7 identifying...");
        OpeningLookup.identify(a, target, main, (info, error) -> {
            if (game != target || destroyed) return;
            target.opening = error != null ? "Unavailable" : info == null ? "Unclassified" : info.toString();
            opening.setText("Opening \u00B7 " + target.opening);
            if (!target.moves.isEmpty()) GameStore.save(a, target);
        });
    }

    private void updateBoard() {
        if (chess == null || game == null) return;
        turn.setText(ended ? game.result : chess.whiteToMove() == whiteSide ? "Your move" : "Stockfish to move");
        sideLabel.setText("You: " + (whiteSide ? "White" : "Black") + " \u00B7 " + LEVELS[level]);
        int[] targets = new int[legal.size()];
        for (int i = 0; i < legal.size(); i++) targets[i] = Fen.sq(legal.get(i).substring(2, 4));
        int checkSquare = chess.inCheck() ? kingSquare(chess.whiteToMove()) : -1;
        board.setInteractive(chess.fen(), flipped, selected, targets, lastFrom, lastTo, checkSquare);
        board.invalidate();
    }

    private int kingSquare(boolean white) {
        char king = white ? 'K' : 'k';
        for (int i = 0; i < 64; i++) if (chess.pieceAt(i) == king) return i;
        return -1;
    }

    private void refreshBoard() { updateBoard(); }

    private void showEngineError(IOException error) {
        main.post(() -> {
            busy = false;
            if (status != null) status.setText("Engine error: " + error.getMessage());
            Toast.makeText(a, "Could not start Stockfish: " + error.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    private void handleEngineFailure(IOException error) {
        if (status != null) status.setText("Engine error: " + error.getMessage());
        Toast.makeText(a, "Stockfish failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
    }

    private void shutdown() {
        if (destroyed) return;
        destroyed = true;
        engineWorker.execute(() -> { if (engine != null) { engine.close(); engine = null; } });
        engineWorker.shutdown();
    }
}
