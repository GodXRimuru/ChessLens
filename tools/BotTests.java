import com.chesslens.core.*;
import java.util.*;

/** Offline checks for the bot layer (no engine needed). */
public class BotTests {
    static int fails = 0;
    static void check(boolean ok, String what) { System.out.println((ok ? "ok    " : "FAIL  ") + what); if (!ok) fails++; }

    public static void main(String[] a) {
        // saving and sharing a bot must not lose anything
        BotSpec b = new BotSpec(); b.name = "Test: Bot=1 \u2694"; b.engineId = "patricia"; b.elo = 1850; b.blunder = 7; b.variety = 35; b.thinkMs = 700; b.useBook = false;
        BotSpec r = BotSpec.decode(b.encode());
        check(r != null && r.name.equals(b.name) && r.engineId.equals("patricia") && r.elo == 1850 && r.blunder == 7 && r.variety == 35 && r.thinkMs == 700 && !r.useBook, "bot encode/decode round trip (odd characters in the name)");
        check(BotSpec.decode("garbage") == null, "garbage is not a bot");
        BotSpec wild = BotSpec.decode("name=x\nelo=99999\nblunder=-5\nthinkMs=1\n");
        check(wild != null && wild.elo == 3200 && wild.blunder == 0 && wild.thinkMs == 20, "out-of-range values are clamped");
        check(BotSpec.defaults().size() == 8, "8 starter bots");
        Set<Long> ids = new HashSet<>(); for (BotSpec d : BotSpec.defaults()) ids.add(d.id);
        check(ids.size() == 8, "starter bot ids are unique");
        // strength mapping
        check(Strength.patriciaLevel(500) == 1 && Strength.patriciaLevel(1300) == 5 && Strength.patriciaLevel(3000) == 20 && Strength.patriciaLevel(3100) == 21, "Patricia level follows its Elo table");
        int prev = 0; boolean mono = true; for (int e = 400; e <= 2200; e += 50) { int n = Strength.mcumaxNodes(e); if (n < prev) mono = false; prev = n; }
        check(mono, "mcu-max search size never shrinks as Elo grows");
        check(Strength.clamp(EngineSpec.byId("stockfish"), 900) == 1320 && Strength.clamp(EngineSpec.byId("stockfish"), 3200) == 3190, "Stockfish Elo is clamped to 1320..3190");
        check(EngineSpec.byId("nope").id.equals("stockfish"), "unknown engine falls back to Stockfish");
        int ready = 0; for (EngineSpec e : EngineSpec.ALL) if (e.ready) ready++;
        check(ready == 3, "3 engines are ready, 1 planned");
        if (fails > 0) { System.out.println(fails + " FAILED"); System.exit(1); }
        System.out.println("all bot tests passed");
    }
}
