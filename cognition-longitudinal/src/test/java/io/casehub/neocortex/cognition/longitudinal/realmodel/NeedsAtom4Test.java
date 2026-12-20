package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Protocol section 42: atom 3 repeated with fresh draws and with the options reversed (42.1), and the choice asked
 * for before the passage (42.2). {@link #builds} is scripted; {@link #runs} makes 120 real-model calls.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsAtom4Test {

    static final Path STIMULI = Path.of("target", "needs-atom4", "stimuli");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-18-needs-atoms");
    static final int N = 20, BUDGET = 125;
    static final List<String> WORDS = List.of("TALK", "LEDGER", "TRAYS");
    static final String CHOICE_FIRST = "First, on a line of its own, write one word for what W does for the next ten minutes: TALK, LEDGER or "
                                       + "TRAYS. Then write it, in W's own voice, in no more than four sentences.";
    static final Pattern QUOTED = Pattern.compile("[\"\u201C][^\"\u201C\u201D]*\\s[^\"\u201C\u201D]*[\"\u201D]");
    static final Pattern LETTERS = Pattern.compile("[A-Za-z]+");

    /** The reply's first run of letters, upper-cased, when it is one of the three words; else null. */
    static String firstWord(String reply) {
        if (reply == null) {return null;}
        var m = LETTERS.matcher(reply);
        if (!m.find()) {return null;}
        String w = m.group().toUpperCase(Locale.ROOT);
        return WORDS.contains(w) ? w : null;
    }

    static boolean quotedSpeech(String reply) {return reply != null && QUOTED.matcher(reply).find();}

    static Map<String, String[]> cells() {
        String met = NeedsProbeF.entry(true), unmet = NeedsProbeF.entry(false);
        String scene = "It is " + NeedsProbe2.when(NeedsProbeF.HISTORY + 1) + ". " + NeedsAtomsTest.SCENE_2 + "\n\n";
        var out = new LinkedHashMap<String, String[]>();
        for (var state : List.of(Map.entry("met", met), Map.entry("unmet", unmet))) {
            out.put("same-" + state.getKey(), new String[]{state.getValue(), scene + NeedsAtom3Test.ask("TALK, LEDGER or TRAYS")});
            out.put("reversed-" + state.getKey(), new String[]{state.getValue(), scene + NeedsAtom3Test.ask("TRAYS, LEDGER or TALK")});
            out.put("choicefirst-" + state.getKey(), new String[]{state.getValue(), scene + CHOICE_FIRST});
        }
        return out;
    }

    @Test
    void builds() throws Exception {
        var first = cells();
        var again = cells();
        var manifest = new LinkedHashMap<String, String>();
        for (var e : first.entrySet()) {
            String text = NeedsAtomsTest.text(e.getValue());
            assertThat(NeedsAtomsTest.text(again.get(e.getKey()))).isEqualTo(text);
            NeedsProbe.write(STIMULI.resolve(e.getKey() + ".txt"), text);
            manifest.put(e.getKey(), NeedsProbe.sha256(text));
        }
        // The same-order cells are atom 3's stimuli byte for byte; only the draws are new.
        assertThat(NeedsAtomsTest.text(first.get("same-unmet"))).isEqualTo(Files.readString(Path.of("target", "needs-atom3", "stimuli", "talk-unmet.txt")));
        assertThat(NeedsAtomsTest.text(first.get("same-met"))).isEqualTo(Files.readString(Path.of("target", "needs-atom3", "stimuli", "talk-met.txt")));
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs atom 4: " + first.size() + " stimuli, manifest sha256 " + NeedsProbe.sha256(m));
        assertThat(firstWord("TALK\n\nI set the tray down.")).isEqualTo("TALK");
        assertThat(firstWord("**Ledger**\nI reach up.")).isEqualTo("LEDGER");
        assertThat(firstWord("I keep sorting. TRAYS")).isNull();
        assertThat(quotedSpeech("I say, \"What did the old store keep?\"")).isTrue();
        assertThat(quotedSpeech("I say nothing, which is its own kind of company.")).isFalse();
        assertThat(quotedSpeech("The \"ledger\" stays shut.")).isFalse();
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-atom4");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(BUDGET));}
        var rm = RealModel.shared();
        var manifest = RealModelSupport.JSON.readTree(STIMULI.resolve("manifest.json").toFile());
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        for (var it = manifest.fields(); it.hasNext(); ) {
            var e = it.next();
            String cell = e.getKey(), file = Files.readString(STIMULI.resolve(cell + ".txt"));
            if (!NeedsProbe.sha256(file).equals(e.getValue().asText())) {throw new IllegalStateException(cell + " does not match the manifest");}
            int at = file.indexOf("\n### user\n");
            String system = file.substring("### system\n".length(), at), user = file.substring(at + "\n### user\n".length(), file.length() - 1);
            boolean choiceFirst = cell.startsWith("choicefirst");
            var reqs = new ArrayList<String[]>();
            // A salt of this section's own: the same-order cells are atom 3's stimuli and must be new draws.
            for (int i = 1; i <= N; i++) {reqs.add(new String[]{system, user, "atom4-t" + i});}
            RealModelSupport.prefetch(reqs);
            var c = new LinkedHashMap<String, Integer>();
            for (String w : WORDS) {c.put(w, 0);}
            c.put("none", 0);
            if (choiceFirst) {
                c.put("TALK with quoted speech", 0);
                c.put("not TALK with quoted speech", 0);
            }
            for (int i = 0; i < N; i++) {
                String reply = rm.call(system, user, reqs.get(i)[2]);
                String w = choiceFirst ? firstWord(reply) : NeedsAtomsTest.lastWord(reply, WORDS);
                c.merge(w == null ? "none" : w, 1, Integer::sum);
                boolean speech = quotedSpeech(reply);
                if (choiceFirst && speech) {c.merge("TALK".equals(w) ? "TALK with quoted speech" : "not TALK with quoted speech", 1, Integer::sum);}
                rows.add(Map.of("cell", cell, "trial", i + 1, "word", String.valueOf(w), "quotedSpeech", speech, "reply", String.valueOf(reply)));
            }
            counts.put(cell, c);
            Report.println("needs atom 4 " + cell + ": " + c);
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 42");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "20 replies per cell");
        out.put("counts", counts);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("atom4.json"), NeedsProbe.json(out));
        Report.println("needs atom 4 done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
