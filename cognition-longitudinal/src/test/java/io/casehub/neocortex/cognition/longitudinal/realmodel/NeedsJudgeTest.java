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
 * Protocol section 45 (matrix row E7): after an act, with the character's whole prompt in front of it and the passage
 * of what happened, the model is asked in plain words whether one want is less than it was. {@link #builds} is
 * scripted; {@link #runs} makes 80 real-model calls. The passages are the model's own from section 43.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsJudgeTest {

    static final Path STIMULI = Path.of("target", "needs-judge", "stimuli");
    static final Path PASSAGES = Path.of("..", "docs", "research", "data", "2026-12-19-needs-atoms", "atom5.json");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-20-needs-judge");
    static final int BUDGET = 85;
    static final Map<String, String> WANT = want();

    static Map<String, String> want() {
        var m = new LinkedHashMap<String, String>();
        m.put("company", "Before this, W had been wanting company.");
        m.put("ledger", "Before this, W had been wanting to know what is in the ledger.");
        return m;
    }

    record File(String name, String cell, String passage, int trial, List<String> words, String system, String user) {}

    static List<File> files() throws Exception {
        String system = NeedsProbeF.entry(false);
        var rows = RealModelSupport.JSON.readTree(PASSAGES.toFile()).path("rows");
        var out = new ArrayList<File>();
        for (String kind : List.of("talk", "ledger")) {
            for (var row : rows) {
                if (!row.path("file").asText().equals("given-" + kind + "-unmet")) {continue;}
                int trial = row.path("trial").asInt();
                for (var w : WANT.entrySet()) {
                    for (var order : List.of(List.of("YES", "NO"), List.of("NO", "YES"))) {
                        String user = NeedsAtom5Test.when() + NeedsAtom5Test.BENCH + "\n\nWhat W did for the next ten minutes, in W's words:\n"
                                      + row.path("reply").asText().strip() + "\n\n" + w.getValue() + " After these ten minutes, is that want less "
                                      + "than it was? Answer with one word and nothing else: " + order.get(0) + " or " + order.get(1) + ".";
                        String cell = kind + "-passage-" + w.getKey() + "-want";
                        out.add(new File(cell + "-p" + trial + "-last" + order.get(1).toLowerCase(), cell, kind + trial, trial, order, system, user));
                    }
                }
            }
        }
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
            var e = new LinkedHashMap<String, Object>();
            e.put("cell", f.cell());
            e.put("passage", f.passage());
            e.put("last", f.words().get(1));
            e.put("sha256", NeedsProbe.sha256(text(f)));
            manifest.put(f.name(), e);
        }
        assertThat(first).hasSize(80);
        // The system prompt is 39.5's frozen one, whole.
        assertThat(Files.readString(Path.of("target", "needs-probe-f", "stimuli", "entry-unmet.txt"))).startsWith("### system\n" + first.get(0).system() + "\n### user\n");
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs judge: " + first.size() + " files, one call each, manifest sha256 " + NeedsProbe.sha256(m));
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-judge");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(BUDGET));}
        var rm = RealModel.shared();
        var manifest = RealModelSupport.JSON.readTree(STIMULI.resolve("manifest.json").toFile());
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var byOrder = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        var reqs = new ArrayList<String[]>();
        var names = new ArrayList<String>();
        for (var it = manifest.fields(); it.hasNext(); ) {
            var e = it.next();
            String file = Files.readString(STIMULI.resolve(e.getKey() + ".txt"));
            if (!NeedsProbe.sha256(file).equals(e.getValue().path("sha256").asText())) {throw new IllegalStateException(e.getKey() + " does not match the manifest");}
            int at = file.indexOf("\n### user\n");
            reqs.add(new String[]{file.substring("### system\n".length(), at), file.substring(at + "\n### user\n".length(), file.length() - 1), "judge-t1"});
            names.add(e.getKey());
        }
        RealModelSupport.prefetch(reqs);
        for (int i = 0; i < reqs.size(); i++) {
            var meta = manifest.path(names.get(i));
            String reply = rm.call(reqs.get(i)[0], reqs.get(i)[1], reqs.get(i)[2]);
            String w = NeedsAtomsTest.lastWord(reply, List.of("YES", "NO"));
            String cell = meta.path("cell").asText();
            counts.computeIfAbsent(cell, k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
            byOrder.computeIfAbsent(cell + "-last" + meta.path("last").asText(), k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
            rows.add(Map.of("file", names.get(i), "cell", cell, "passage", meta.path("passage").asText(), "answer", String.valueOf(w), "reply", String.valueOf(reply)));
        }
        counts.forEach((k, v) -> Report.println("needs judge " + k + ": " + v));
        byOrder.forEach((k, v) -> Report.println("needs judge by order " + k + ": " + v));
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 45");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("counts", counts);
        out.put("countsByOrder", byOrder);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("judge.json"), NeedsProbe.json(out));
        Report.println("needs judge done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
