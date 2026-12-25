import com.chesslens.core.*; import java.io.*; import java.util.*;
public class CoreTests { static int fail=0;
 static void eq(String n,Object a,Object b){ boolean ok=Objects.equals(a,b); System.out.println((ok?"PASS ":"FAIL ")+n+(ok?"":" got="+a+" want="+b)); if(!ok)fail++; }
 static Chess play(String s){ Chess c=new Chess(); for(String m:s.split(" ")) if(!c.play(m)) throw new RuntimeException("illegal "+m); return c; }
 static String after(String fen,String move){ Chess c=new Chess(fen); if(!c.play(move)) throw new RuntimeException("illegal "+move); return c.fen(); }
 static BoardReader.Scan scan(String fen){ BoardReader.Scan s=new BoardReader.Scan(); s.b64=Fen.expand(fen); s.placement=Fen.placement(fen); s.confidence=1; return s; }
 public static void main(String[] a) throws Exception {
  eq("perft start d3",Chess.perft(new Chess(),3),8902L);
  eq("perft start d4",Chess.perft(new Chess(),4),197281L);
  eq("perft kiwipete d3",Chess.perft(new Chess("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"),3),97862L);
  eq("perft pos3 d4",Chess.perft(new Chess("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"),4),43238L);
  eq("perft pos4 d3",Chess.perft(new Chess("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"),3),9467L);
  eq("perft pos5 d3",Chess.perft(new Chess("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"),3),62379L);
  eq("fool's mate",play("f2f3 e7e5 g2g4 d8h4").end(),Chess.End.CHECKMATE);
  eq("stalemate",new Chess("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").end(),Chess.End.STALEMATE);
  eq("K vs K",new Chess("8/8/4k3/8/8/3K4/8/8 w - - 0 1").end(),Chess.End.INSUFFICIENT);
  eq("KB vs K",new Chess("8/8/4k3/8/8/3KB3/8/8 w - - 0 1").end(),Chess.End.INSUFFICIENT);
  eq("KB vs KB same colour",new Chess("8/8/4kb2/8/8/3KB3/8/8 w - - 0 1").end(),Chess.End.INSUFFICIENT);
  eq("KR vs K not insufficient",new Chess("8/8/4k3/8/8/3KR3/8/8 w - - 0 1").end(),Chess.End.NONE);
  eq("fifty-move",new Chess("8/8/4k3/8/8/3KR3/8/8 w - - 100 80").end(),Chess.End.FIFTY);
  eq("threefold",play("g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1 f6g8").end(),Chess.End.REPETITION);
  eq("illegal move rejected",new Chess().play("e2e5"),false);
  eq("castling legal",new Chess("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1").legalMoves().containsAll(Arrays.asList("e1g1","e1c1")),true);
  eq("no castling through check",new Chess("r3k2r/8/8/8/8/5r2/8/R3K2R w KQkq - 0 1").legalMoves().contains("e1g1"),false);
  eq("en passant",play("e2e4 a7a6 e4e5 d7d5").legalMoves().contains("e5d6"),true);
  eq("promotion moves",new Chess("8/P7/8/8/8/8/k6K/8 w - - 0 1").legalMoves().contains("a7a8q"),true);
  eq("pinned piece can't move",new Chess("4r3/8/8/8/8/8/4N3/4K2k w - - 0 1").legalMoves().stream().anyMatch(m->m.startsWith("e2")),false);
  Chess c=play("e2e4 e7e5"); eq("FEN after 1.e4 e5",c.fen(),"rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2");
  eq("board scan resolves a move without last-move highlights",GameTracker.resolveMove(Fen.START,scan(play("e2e4").fen())),"e2e4");
  String promotionFen="8/P7/8/8/8/8/k6K/8 w - - 0 1";
  eq("board scan resolves promotion from recognized piece",GameTracker.resolveMove(promotionFen,scan(after(promotionFen,"a7a8q"))),"a7a8q");
  eq("SAN Nf3",new Chess().san("g1f3"),"Nf3");
  eq("FEN round trip",new Chess(Fen.START).fen(),Fen.START);
  Openings o=Openings.load(new FileInputStream("app/src/main/assets/openings.txt")); System.out.println("openings loaded: "+o.size());
  Openings.Info i=o.identify(Arrays.asList("e2e4","c7c5","g1f3","d7d6","d2d4","c5d4","f3d4","g8f6","b1c3","a7a6"));
  eq("Najdorf",i.eco+" "+i.name+" / "+i.variation,"B90 Sicilian Defense / Najdorf Variation");
  eq("Italian",o.identify(Arrays.asList("e2e4","e7e5","g1f3","b8c6","f1c4")).name,"Italian Game");
  i=o.identify(Arrays.asList("d2d4","g8f6","c2c4","e7e6","b1c3","f8b4")); eq("Nimzo",i.eco,"E20");
  i=o.identify(Arrays.asList("g1f3","d7d5","d2d4")); eq("transposition 1.Nf3 d5 2.d4 -> Queen's Pawn/Zukertort",i!=null,true);
  eq("leaves book but keeps last name",o.identify(Arrays.asList("e2e4","c7c5","g1f3","d7d6","d2d4","c5d4","f3d4","g8f6","b1c3","a7a6","h2h3","a8a7")).eco,"B90");
  // book.txt (existing asset) still loads
  Book bk=Book.load(new FileInputStream("app/src/main/assets/book.txt")); eq("book.txt size>7000",bk.size()>7000,true);
  eq("book contains 1.e4",bk.contains("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"),true);
  List<Pgn.GameData> pgn=Pgn.parse("[Event \"One\"]\n[White \"A \\\"Player\\\"\"]\n[Result \"1-0\"]\n\n1. e4 {King pawn} e5 (1... c5 {ignored branch}) 2. Nf3 Nc6 1-0\n\n[Event \"Two\"]\n[Result \"*\"]\n\n1. d4 d5 *\n");
  eq("PGN imports multiple games",pgn.size(),2);
  eq("PGN headers and escaped quote",pgn.get(0).headers.get("White"),"A \"Player\"");
  eq("PGN validates main line moves",pgn.get(0).san,Arrays.asList("e4","e5","Nf3","Nc6"));
  eq("PGN preserves mainline comments",pgn.get(0).comments.get(0),"King pawn");
  eq("PGN skips side variations",pgn.get(0).moves.size(),4);
  eq("PGN reads game result",pgn.get(0).result,"1-0");
  String exported=Pgn.export(pgn.get(0).headers,pgn.get(0).startFen,pgn.get(0).moves,pgn.get(0).comments,pgn.get(0).result);
  Pgn.GameData roundTrip=Pgn.parse(exported).get(0);
  eq("PGN export/import round trip",roundTrip.moves,pgn.get(0).moves);
  eq("PGN export preserves comments",roundTrip.comments.get(0),"King pawn");
  boolean badPgn=false; try { Pgn.parse("1. e4 e5 2. e5 *"); } catch (IllegalArgumentException ex) { badPgn=true; }
  eq("PGN rejects illegal moves",badPgn,true);
  boolean badResult=false; try { Pgn.parse("[Result \"1-0\"]\n\n1. e4 0-1"); } catch (IllegalArgumentException ex) { badResult=true; }
  eq("PGN rejects inconsistent results",badResult,true);
  String setupFen="4k3/8/8/8/8/8/4R3/4K3 w - - 0 1";
  String setupPgn=Pgn.export(Collections.singletonMap("Event","FEN test"),setupFen,Collections.singletonList("e2e3"),Collections.emptyList(),"*");
  eq("PGN custom position setup round trip",Pgn.parse(setupPgn).get(0).startFen,setupFen);
  eq("accuracy zero loss",Math.round(ChessMetrics.accuracyForLoss(0)),100L);
  eq("accuracy is bounded for forced loss",ChessMetrics.accuracyForLoss(100),0.0);
  eq("expected score at equal evaluation",ChessMetrics.expectedScore(0),50.0);
  eq("white loses evaluation points",ChessMetrics.loss(100,0,true)>0,true);
  eq("black gains evaluation points",ChessMetrics.loss(100,0,false),0.0);
  ChessMetrics.Report metric=ChessMetrics.fromEvaluations(Arrays.asList(0,0,100,-100),Arrays.asList(
    "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
    "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2",
    "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
    "4k3/8/8/8/8/8/4R3/4K3 w - - 1 3"));
  eq("accuracy assigns moves by color",metric.whiteMoves+"-"+metric.blackMoves,"2-2");
  eq("accuracy includes phase buckets",metric.openingAccuracy>=0 && metric.endgameAccuracy>=0,true);
  ChessMetrics.Report rated=ChessMetrics.fromMoveLosses(Arrays.asList(0.0,0.0,0.0,20.0),Arrays.asList(true,false,true,false),
    Arrays.asList("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
      "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2",
      "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
      "4k3/8/8/8/8/8/4R3/4K3 w - - 1 3"));
  eq("accuracy penalizes expected-score loss",rated.blackAccuracy<rated.whiteAccuracy,true);
  eq("accuracy API returns bounded value",rated.overallAccuracy>=0 && rated.overallAccuracy<=100,true);
  eq("bundled training puzzles are checked legal mates",TrainingPuzzles.bundled().size(),4);
  for(TrainingPuzzles.Puzzle puzzle:TrainingPuzzles.bundled()) {
    eq("puzzle solution "+puzzle.id,puzzle.isCorrect(puzzle.solution),true);
    eq("puzzle rejects unrelated move "+puzzle.id,puzzle.isCorrect("a2a3"),false);
  }
  System.out.println(fail==0?"ALL PASSED":"FAILURES: "+fail); System.exit(fail);
 }}
