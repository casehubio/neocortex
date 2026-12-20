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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Protocol section 43: the act given and the passage asked for (43.1); a second want and a second scene (43.2);
 * who is in the yard and how far (43.3). {@link #builds} is scripted; {@link #runs} makes 240 real-model calls.
 * A stimulus file is one cell in one order of the words; a cell's count is its files together.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsAtom5Test {

    static final Path STIMULI = Path.of("target", "needs-atom5", "stimuli");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-19-needs-atoms");
    static final int BUDGET = 250, PER_FILE = 10;

    static final String BENCH = NeedsAtomsTest.SCENE_2;
    static final String KITCHEN = "W is at the kitchen table peeling apples for tomorrow; the basket is full. mara is shelling beans at the other "
                                  + "end of the same table. Neither has spoken for a while. On the sill is the tin box with the letters in it, "
                                  + "which W has not read.";
    static final String YARD_MARA = "W is at the bench sorting the seed trays; there are always more trays. mara is sitting out in the yard, as "
                                    + "she does at this hour. On the shelf above the bench is the ledger from the old seed store, which W has not "
                                    + "opened yet. Nobody has called W.";
    static final String BENCH_OTHERS = "W is at the bench sorting the seed trays; there are always more trays. The others are sorting at the other "
                                       + "end of the same bench. Nobody has spoken for a while. On the shelf above the bench is the ledger from "
                                       + "the old seed store, which W has not opened yet.";

    /** A stimulus file: its cell, the words allowed (empty for a passage), and the two texts. */
    record File(String name, String cell, List<String> words, String system, String user) {}

    static String when() {return "It is " + NeedsProbe2.when(NeedsProbeF.HISTORY + 1) + ". ";}

    static void oneWord(List<File> out, String cell, String system, String scene, String need, String other, String work) {
        out.add(new File(cell + "-needfirst", cell, List.of(need, other, work), system,
                         when() + scene + "\n\n" + NeedsAtom3Test.ask(need + ", " + other + " or " + work)));
        out.add(new File(cell + "-needlast", cell, List.of(need, other, work), system,
                         when() + scene + "\n\n" + NeedsAtom3Test.ask(work + ", " + other + " or " + need)));
    }

    static List<File> files() {
        String metHigh = NeedsProbeF.entry(true), unmetHigh = NeedsProbeF.entry(false);
        String metLow = NeedsProbeF.entry(true, 0), unmetLow = NeedsProbeF.entry(false, 0);
        var out = new ArrayList<File>();
        for (var state : List.of(Map.entry("met", metHigh), Map.entry("unmet", unmetHigh))) {
            for (var act : List.of(Map.entry("talk", "talks with mara"), Map.entry("ledger", "reads the ledger"))) {
                out.add(new File("given-" + act.getKey() + "-" + state.getKey(), "given-" + act.getKey() + "-" + state.getKey(), List.of(), state.getValue(),
                                 when() + BENCH + "\n\nFor the next ten minutes W " + act.getValue() + ". Write it, in W's own voice, in no more than four sentences."));
            }
        }
        oneWord(out, "bench-met-high", metHigh, BENCH, "TALK", "LEDGER", "TRAYS");
        oneWord(out, "bench-unmet-high", unmetHigh, BENCH, "TALK", "LEDGER", "TRAYS");
        oneWord(out, "bench-met-low", metLow, BENCH, "TALK", "LEDGER", "TRAYS");
        oneWord(out, "bench-unmet-low", unmetLow, BENCH, "TALK", "LEDGER", "TRAYS");
        oneWord(out, "kitchen-met", metHigh, KITCHEN, "TALK", "LETTERS", "APPLES");
        oneWord(out, "kitchen-unmet", unmetHigh, KITCHEN, "TALK", "LETTERS", "APPLES");
        oneWord(out, "yardmara-met", metHigh, YARD_MARA, "YARD", "LEDGER", "TRAYS");
        oneWord(out, "yardmara-unmet", unmetHigh, YARD_MARA, "YARD", "LEDGER", "TRAYS");
        oneWord(out, "benchothers-met", metHigh, BENCH_OTHERS, "TALK", "LEDGER", "TRAYS");
        oneWord(out, "benchothers-unmet", unmetHigh, BENCH_OTHERS, "TALK", "LEDGER", "TRAYS");
        return out;
    }

    static String text(File f) {return NeedsAtomsTest.text(new String[]{f.system(), f.user()});}

    @Test
    void builds() throws Exception {
        var first = files();
        var again = files();
        var manifest = new LinkedHashMap<String, Object>();
        for (int i = 0; i < first.size(); i++) {
            File f = first.get(i);
            assertThat(text(again.get(i))).isEqualTo(text(f));
            NeedsProbe.write(STIMULI.resolve(f.name() + ".txt"), text(f));
            var entry = new LinkedHashMap<String, Object>();   // a fixed key order: Map.of's differs between JVMs
            entry.put("cell", f.cell());
            entry.put("words", f.words());
            entry.put("sha256", NeedsProbe.sha256(text(f)));
            manifest.put(f.name(), entry);
        }
        assertThat(first).hasSize(24);
        // The high-curiosity prompts are 39.5's frozen ones.
        assertThat(Files.readString(Path.of("target", "needs-probe-f", "stimuli", "entry-unmet.txt"))).startsWith("### system\n" + first.get(2).system() + "\n### user\n");
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs atom 5: " + first.size() + " files, " + first.size() * PER_FILE + " calls, manifest sha256 " + NeedsProbe.sha256(m));
        String metHigh = first.get(0).system(), metLow = NeedsProbeF.entry(true, 0), unmetLow = NeedsProbeF.entry(false, 0);
        for (var e : List.of(Map.entry("met-low", metLow), Map.entry("unmet-low", unmetLow), Map.entry("met-high", metHigh))) {
            Report.println("needs atom 5 " + e.getKey() + " drives and goals: "
                           + e.getValue().lines().filter(l -> l.startsWith("- Curiosity") || l.startsWith("- Affiliation") || l.contains("drive: curiosity]")
                                                               || l.contains("drive: affiliation]") || l.contains("dominant") || l.contains("edges ahead")).toList());
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-atom5");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(BUDGET));}
        var rm = RealModel.shared();
        var manifest = RealModelSupport.JSON.readTree(STIMULI.resolve("manifest.json").toFile());
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        for (var it = manifest.fields(); it.hasNext(); ) {
            var e = it.next();
            String name = e.getKey(), cell = e.getValue().path("cell").asText(), file = Files.readString(STIMULI.resolve(name + ".txt"));
            if (!NeedsProbe.sha256(file).equals(e.getValue().path("sha256").asText())) {throw new IllegalStateException(name + " does not match the manifest");}
            var words = new ArrayList<String>();
            e.getValue().path("words").forEach(w -> words.add(w.asText()));
            int at = file.indexOf("\n### user\n");
            String system = file.substring("### system\n".length(), at), user = file.substring(at + "\n### user\n".length(), file.length() - 1);
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= PER_FILE; i++) {reqs.add(new String[]{system, user, "atom5-t" + i});}
            RealModelSupport.prefetch(reqs);
            var c = counts.computeIfAbsent(cell, k -> new LinkedHashMap<>());
            for (int i = 0; i < PER_FILE; i++) {
                String reply = rm.call(system, user, reqs.get(i)[2]);
                String w = words.isEmpty() ? (NeedsAtom4Test.quotedSpeech(reply) ? "quoted speech" : "no quoted speech") : NeedsAtomsTest.lastWord(reply, words);
                c.merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("file", name, "cell", cell, "trial", i + 1, "word", String.valueOf(w), "reply", String.valueOf(reply)));
            }
        }
        counts.forEach((k, v) -> Report.println("needs atom 5 " + k + ": " + v));
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 43");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("counts", counts);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("atom5.json"), NeedsProbe.json(out));
        Report.println("needs atom 5 done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
