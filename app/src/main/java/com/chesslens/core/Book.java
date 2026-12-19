package com.chesslens.core;

import java.io.*;
import java.util.HashSet;
import java.util.Set;

/** Opening-theory positions (from the Lichess opening list). Key = piece placement + side to move. */
public final class Book {
    private final Set<String> keys = new HashSet<>();
    public static Book load(InputStream in) throws IOException {
        Book b = new Book(); BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8")); String l;
        while ((l = br.readLine()) != null) if (!l.isEmpty()) b.keys.add(l);
        return b;
    }
    public boolean contains(String fen) { return keys.contains(Fen.placement(fen) + " " + Fen.side(fen)); }
    public int size() { return keys.size(); }
}
