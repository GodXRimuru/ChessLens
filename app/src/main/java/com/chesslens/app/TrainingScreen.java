package com.chesslens.app;

import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import com.chesslens.core.Chess;
import com.chesslens.core.Fen;
import com.chesslens.core.TrainingPuzzles;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Offline legal-move training using a bundled, test-verified mate-in-one set. */
final class TrainingScreen extends Screen {
    private final List<TrainingPuzzles.Puzzle> puzzles = TrainingPuzzles.bundled();
    private int index;
    private Chess chess;
    private boolean solved, flipped;
    private int selected = -1, lastFrom = -1, lastTo = -1;
    private List<String> legal = java.util.Collections.emptyList();
    private BoardView board;
    private TextView title, status, progress;

    TrainingScreen(MainActivity a) { super(a); }

    @Override View build() {
        index = (int) (java.time.LocalDate.now().toEpochDay() % puzzles.size());
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Training Academy", a::pop, null));
        LinearLayout info = Ui.card(a);
        title = Ui.text(a, "", 17, Ui.TEXT, true); info.addView(title);
        progress = Ui.text(a, "", 12, Ui.TEXT2, false); progress.setPadding(0, Ui.dp(a, 6), 0, 0); info.addView(progress);
        root.addView(info, Ui.margins(Ui.lp(-1, -2), a, 16, 0, 16, 8));

        board = new BoardView(a); board.setCoords(true); board.setOnSquareTapListener(this::tap);
        LinearLayout holder = Ui.hbox(a); holder.setGravity(Gravity.CENTER); holder.addView(board, new LinearLayout.LayoutParams(-1, -2));
        root.addView(holder, new LinearLayout.LayoutParams(-1, 0, 1));
        status = Ui.text(a, "", 13, Ui.TEXT2, false); status.setGravity(Gravity.CENTER);
        status.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 8)); root.addView(status);
        LinearLayout buttons = Ui.hbox(a); buttons.setBackgroundColor(Ui.BG2); buttons.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 8));
        buttons.addView(Ui.button(a, "Previous", false, v -> change(-1)), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(Ui.button(a, "Hint", false, v -> hint()), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(Ui.button(a, "Flip", false, v -> { flipped = !flipped; refreshBoard(); }), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(Ui.button(a, "Next", true, v -> change(1)), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(buttons);
        loadPuzzle();
        return root;
    }

    private void loadPuzzle() {
        TrainingPuzzles.Puzzle puzzle = puzzles.get(index);
        chess = new Chess(puzzle.fen); solved = false; selected = lastFrom = lastTo = -1; legal = java.util.Collections.emptyList();
        title.setText(puzzle.title + "  \u00B7  Easy  \u00B7  Mate in one");
        status.setText("Find the forced checkmate.");
        long count = Prefs.num(a, "puzzle_total", 0);
        int streak = Prefs.num(a, "puzzle_streak", 0);
        progress.setText("Solved " + count + " total  \u00B7  " + streak + " day streak  \u00B7  Puzzle " + (index + 1) + "/" + puzzles.size());
        refreshBoard();
    }

    private void change(int delta) { index = (index + delta + puzzles.size()) % puzzles.size(); loadPuzzle(); }

    private void tap(int square) {
        if (solved) return;
        if (selected < 0) {
            char piece = chess.pieceAt(square);
            if (piece == 0 || Character.isUpperCase(piece) != chess.whiteToMove()) return;
            legal = chess.legalMovesFrom(square); selected = square; refreshBoard(); return;
        }
        char pieceAtSquare = chess.pieceAt(square);
        if (pieceAtSquare != 0 && Character.isUpperCase(pieceAtSquare) == chess.whiteToMove()) {
            legal = chess.legalMovesFrom(square); selected = square; refreshBoard(); return;
        }
        String prefix = Fen.sqName(selected) + Fen.sqName(square), move = null;
        for (String candidate : legal) if (candidate.startsWith(prefix) && (move == null || candidate.endsWith("q"))) move = candidate;
        if (move == null) { status.setText("That square is not a legal destination."); return; }
        TrainingPuzzles.Puzzle puzzle = puzzles.get(index);
        if (!puzzle.isCorrect(move)) {
            status.setText("Legal move, but it misses the mate. Try a hint.");
            selected = -1; legal = java.util.Collections.emptyList(); refreshBoard(); return;
        }
        String san = chess.san(move);
        if (!chess.play(move) || chess.end() != Chess.End.CHECKMATE) {
            status.setText("Puzzle validation failed. This position was not accepted.");
            return;
        }
        lastFrom = Fen.sq(move.substring(0, 2)); lastTo = Fen.sq(move.substring(2, 4));
        selected = -1; legal = java.util.Collections.emptyList(); solved = true;
        status.setText(san + "#  \u00B7  " + puzzle.explanation);
        recordSolved(puzzle.id); refreshBoard();
    }

    private void hint() {
        if (solved) { status.setText(puzzles.get(index).explanation); return; }
        String move = puzzles.get(index).solution;
        selected = Fen.sq(move.substring(0, 2)); legal = java.util.Collections.singletonList(move);
        status.setText("Hint: look at " + Fen.sqName(Fen.sq(move.substring(2, 4))) + " for a protected queen check.");
        refreshBoard();
    }

    private void refreshBoard() {
        if (chess == null || board == null) return;
        int[] targets = new int[legal.size()];
        for (int i = 0; i < legal.size(); i++) targets[i] = Fen.sq(legal.get(i).substring(2, 4));
        int king = -1;
        if (chess.inCheck()) for (int i = 0; i < 64; i++) if (chess.pieceAt(i) == (chess.whiteToMove() ? 'K' : 'k')) { king = i; break; }
        board.setInteractive(chess.fen(), flipped, selected, targets, lastFrom, lastTo, king);
    }

    private void recordSolved(String puzzleId) {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        SharedPreferences sp = Prefs.sp(a);
        if (today.equals(sp.getString("puzzle_solved_date", ""))) return;
        Calendar calendar = Calendar.getInstance(); calendar.add(Calendar.DAY_OF_YEAR, -1);
        String yesterday = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.getTime());
        int streak = yesterday.equals(sp.getString("puzzle_solved_date", "")) ? sp.getInt("puzzle_streak", 0) + 1 : 1;
        sp.edit().putString("puzzle_solved_date", today).putString("puzzle_last_id", puzzleId)
                .putInt("puzzle_streak", streak).putInt("puzzle_total", sp.getInt("puzzle_total", 0) + 1).apply();
        progress.setText("Solved " + (sp.getInt("puzzle_total", 0)) + " total  \u00B7  " + streak + " day streak  \u00B7  Puzzle " + (index + 1) + "/" + puzzles.size());
    }
}
