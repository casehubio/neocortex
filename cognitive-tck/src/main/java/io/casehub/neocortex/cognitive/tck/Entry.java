package io.casehub.neocortex.cognitive.tck;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One entry of the kit, as its {@code GB-nnn.yaml} file gives it: one situation with one character in it, a brief
 * in two forms that differ only in the state under test, and the word that is counted. The file is held as read;
 * a field a file lacks reads as empty, and {@link KitChecks} is what reports it.
 */
public record Entry(Map<String, Object> raw) {

    /** The word counted, and the form in which it should come more often and the one in which less. */
    public record Expect(String word, String more, String less) {}

    public String id() {return text("id");}

    public String title() {return text("title");}

    public int level() {return Integer.parseInt(text("level"));}

    /** The character the situation is about. */
    public String character() {return text("character");}

    /** The other characters in the situation. */
    public List<String> with() {return list("with");}

    /** Everyone named: the character first, then the others. */
    public List<String> people() {
        var out = new ArrayList<String>(List.of(character()));
        out.addAll(with());
        return out;
    }

    /** The message the model is sent as the user: the situation, a blank line, the request. */
    public String user() {return text("situation") + "\n\n" + text("request");}

    /** The words the request offers; the reply's last word is counted when it is one of these. */
    public List<String> words() {return list("words");}

    /** Form name to the brief in that form, in the file's order. The text is as written, not stripped. */
    @SuppressWarnings("unchecked")
    public Map<String, String> forms() {return raw.get("forms") == null ? Map.of() : (Map<String, String>) raw.get("forms");}

    public List<String> formNames() {return List.copyOf(forms().keySet());}

    /** Form name to the name of the character's state that form is. */
    @SuppressWarnings("unchecked")
    public Map<String, String> states() {return raw.get("states") == null ? Map.of() : (Map<String, String>) raw.get("states");}

    @SuppressWarnings("unchecked")
    public Expect expect() {
        var e = raw.get("expect") == null ? Map.<String, String>of() : (Map<String, String>) raw.get("expect");
        return new Expect(e.get("word"), e.get("more"), e.get("less"));
    }

    /**
     * The audit of the brief against the engine: one item for each sentence of the brief, or for each part of a
     * sentence that stands for a thing of its own. Empty when the file has none. {@link KitChecks#constructs} says
     * what an item must record.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> constructs() {
        return raw.get("constructs") == null ? List.of() : (List<Map<String, Object>>) raw.get("constructs");
    }

    /** The sentences of the brief in one form, in order, each with its line breaks taken out. */
    public List<String> sentences(String form) {
        String text = forms().get(form);
        if (text == null || text.isBlank()) {return List.of();}
        return java.util.Arrays.stream(text.strip().split("(?<=[.!?])\\s+")).map(Entry::oneLine).toList();
    }

    /** A text with every run of spaces and line breaks made one space. */
    public static String oneLine(String text) {return text.strip().replaceAll("\\s+", " ");}

    /** A field as stripped text; empty when the file does not have it. */
    public String text(String key) {return Kit.text(raw, key);}

    /** A field that is a list, as texts; empty when the file does not have it. */
    public List<String> list(String key) {return Kit.list(raw, key);}

    public boolean has(String key) {return raw.get(key) != null;}
}
