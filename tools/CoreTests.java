import com.chesslens.core.*; import java.io.*; import java.util.*;
public class CoreTests { static int fail=0;
 static void eq(String n,Object a,Object b){ boolean ok=Objects.equals(a,b); System.out.println((ok?"PASS ":"FAIL ")+n+(ok?"":" got="+a+" want="+b)); if(!ok)fail++; }
 static Chess play(String s){ Chess c=new Chess(); for(String m:s.split(" ")) if(!c.play(m)) throw new RuntimeException("illegal "+m); return c; }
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
  System.out.println(fail==0?"ALL PASSED":"FAILURES: "+fail); System.exit(fail);
 }}
