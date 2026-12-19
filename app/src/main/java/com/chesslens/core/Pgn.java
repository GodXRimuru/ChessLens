package com.chesslens.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline PGN reader/writer. Variations are skipped; comments on the main line are retained. */
public final class Pgn {
    private static final Pattern TAG = Pattern.compile("^\\s*\\[([A-Za-z0-9_]+)\\s+\"((?:\\\\.|[^\"])*)\"\\]\\s*$");
    private static final Pattern MOVE_NUMBER = Pattern.compile("^\\d+\\.{1,3}");

    public static final class GameData {
        public final Map<String, String> headers = new LinkedHashMap<>();
        public final List<String> moves = new ArrayList<>();
        public final List<String> san = new ArrayList<>();
        public final List<String> comments = new ArrayList<>();
        public String startFen = Fen.START;
        public String result = "*";
    }

    private Pgn() {}

    /** Parses every game in a PGN document, rejecting illegal or unrecognized main-line moves. */
    public static List<GameData> parse(String text) {
        if (text == null) throw new IllegalArgumentException("PGN is empty");
        List<String> sections = splitGames(text);
        List<GameData> games = new ArrayList<>();
        for (String section : sections) {
            GameData game = parseGame(section);
            if (!game.moves.isEmpty() || !game.headers.isEmpty()) games.add(game);
        }
        if (games.isEmpty()) throw new IllegalArgumentException("No PGN games found");
        return games;
    }

    private static List<String> splitGames(String text) {
        List<String> sections = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean hasMoves = false;
        for (String line : text.split("\\r?\\n")) {
            Matcher tag = TAG.matcher(line);
            if (tag.matches() && hasMoves) {
                sections.add(current.toString());
                current.setLength(0);
                hasMoves = false;
            }
            current.append(line).append('\n');
            if (!tag.matches() && !line.trim().isEmpty()) hasMoves = true;
        }
        if (current.length() > 0) sections.add(current.toString());
        return sections;
    }

    private static GameData parseGame(String section) {
        GameData game = new GameData();
        StringBuilder movetext = new StringBuilder();
        for (String line : section.split("\\r?\\n")) {
            Matcher tag = TAG.matcher(line);
            if (tag.matches()) {
                game.headers.put(tag.group(1), unescape(tag.group(2)));
            } else {
                movetext.append(line).append('\n');
            }
        }
        String fen = game.headers.get("FEN");
        if (fen != null) {
            if (!"1".equals(game.headers.get("SetUp")))
                throw new IllegalArgumentException("FEN header requires SetUp \"1\"");
            try { new Chess(fen); } catch (RuntimeException e) { throw new IllegalArgumentException("Invalid PGN FEN header", e); }
            game.startFen = fen;
        }
        Chess board = new Chess(game.startFen);
        List<String> tokens = tokenize(movetext.toString());
        for (String raw : tokens) {
            String token = raw.trim();
            if (token.isEmpty()) continue;
            if (token.startsWith("{") && token.endsWith("}")) {
                String comment = token.substring(1, token.length() - 1).trim();
                if (!game.comments.isEmpty()) {
                    int last = game.comments.size() - 1;
                    String prior = game.comments.get(last);
                    game.comments.set(last, prior.isEmpty() ? comment : prior + " " + comment);
                } else if (!comment.isEmpty()) {
                    game.headers.put("ChessLensComment", comment);
                }
                continue;
            }
            if (isResult(token)) { game.result = token; break; }
            if (token.startsWith("$") || token.matches("\\d+\\.{1,3}") || token.equalsIgnoreCase("e.p.")) continue;
            token = MOVE_NUMBER.matcher(token).replaceFirst("");
            if (token.isEmpty()) continue;
            if (token.matches("(?i)[!?]{1,3}")) continue;
            String uci = findMove(board, token);
            if (uci == null) throw new IllegalArgumentException("Invalid move '" + token + "' after " + game.moves.size() + " plies");
            String san = board.san(uci);
            board.play(uci);
            game.moves.add(uci);
            game.san.add(san);
            game.comments.add("");
        }
        String headerResult = game.headers.get("Result");
        if (headerResult != null && !isResult(headerResult)) throw new IllegalArgumentException("Invalid PGN Result header: " + headerResult);
        if ("*".equals(game.result) && headerResult != null) game.result = headerResult;
        else if (headerResult != null && !headerResult.equals(game.result))
            throw new IllegalArgumentException("PGN Result header does not match movetext result");
        return game;
    }

    private static String findMove(Chess board, String token) {
        String wanted = normalizeSan(token);
        List<String> legal = board.legalMoves();
        for (String move : legal) {
            Chess after = board.copy();
            after.play(move);
            String actual = San.of(board.fen(), move, legal, after.inCheck());
            if (normalizeSan(actual).equals(wanted)) return move;
        }
        return null;
    }

    private static String normalizeSan(String san) {
        String s = san.replace('0', 'O').replace("=", "");
        return s.replaceAll("[+#?!]+$", "");
    }

    private static boolean isResult(String token) {
        return token.equals("1-0") || token.equals("0-1") || token.equals("1/2-1/2") || token.equals("*");
    }

    /** Removes comments and nested side variations while keeping main-line tokens and comments in a stable stream. */
    private static List<String> tokenize(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        int variation = 0;
        boolean braceComment = false;
        boolean lineComment = false;
        boolean keepComment = false;
        StringBuilder comment = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (lineComment) {
                if (ch == '\n') { lineComment = false; if (keepComment) addComment(out, comment); else comment.setLength(0); }
                else comment.append(ch);
                continue;
            }
            if (braceComment) {
                if (ch == '}') { braceComment = false; if (keepComment) addComment(out, comment); else comment.setLength(0); }
                else comment.append(ch);
                continue;
            }
            if (ch == ';') {
                flushToken(out, token); lineComment = true; keepComment = variation == 0; continue;
            }
            if (ch == '{') {
                flushToken(out, token); braceComment = true; keepComment = variation == 0; continue;
            }
            if (ch == '(') { flushToken(out, token); variation++; continue; }
            if (ch == ')' && variation > 0) { variation--; continue; }
            if (variation > 0) continue;
            if (Character.isWhitespace(ch)) flushToken(out, token);
            else token.append(ch);
        }
        flushToken(out, token);
        return out;
    }

    private static void addComment(List<String> out, StringBuilder comment) {
        String value = comment.toString().trim();
        if (!value.isEmpty()) out.add("{" + value + "}");
        comment.setLength(0);
    }

    private static void flushToken(List<String> out, StringBuilder token) {
        if (token.length() > 0) { out.add(token.toString()); token.setLength(0); }
    }

    /** Exports a validated main-line game to PGN. Comments may be empty or aligned one-to-one with moves. */
    public static String export(Map<String, String> headers, String startFen, List<String> moves,
                                List<String> comments, String result) {
        if (headers == null || moves == null) throw new IllegalArgumentException("PGN headers and moves are required");
        String finalResult = isResult(result == null ? "*" : result) ? (result == null ? "*" : result) : "*";
        Map<String, String> tags = new LinkedHashMap<>(headers);
        tags.putIfAbsent("Event", "ChessLens game");
        tags.putIfAbsent("Site", "ChessLens");
        tags.putIfAbsent("Date", "????.??.??");
        tags.putIfAbsent("Round", "-");
        tags.putIfAbsent("White", "White");
        tags.putIfAbsent("Black", "Black");
        tags.put("Result", finalResult);
        if (startFen != null && !startFen.equals(Fen.START)) {
            tags.put("SetUp", "1"); tags.put("FEN", startFen);
        } else {
            tags.remove("SetUp"); tags.remove("FEN");
        }
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> tag : tags.entrySet())
            out.append('[').append(tag.getKey()).append(" \"").append(escape(tag.getValue())).append("\"]\n");
        out.append('\n');
        Chess board = new Chess(startFen == null ? Fen.START : startFen);
        for (int i = 0; i < moves.size(); i++) {
            if (!board.whiteToMove()) out.append(board.fullMoveNumber()).append("... ");
            else out.append(board.fullMoveNumber()).append(". ");
            String move = moves.get(i);
            if (!board.isLegal(move)) throw new IllegalArgumentException("Illegal move at ply " + (i + 1));
            out.append(board.san(move));
            board.play(move);
            if (comments != null && i < comments.size() && comments.get(i) != null && !comments.get(i).trim().isEmpty())
                out.append(" {").append(comments.get(i).replace("}", "")).append('}');
            out.append(' ');
        }
        out.append(finalResult).append('\n');
        return out.toString();
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String text) {
        return text.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
