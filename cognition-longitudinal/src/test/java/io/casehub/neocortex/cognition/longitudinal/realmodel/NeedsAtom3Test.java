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
 * Protocol section 41, atom 3: the prompts and scenes of 39.5 and 40.4 with the request for a passage replaced by a
 * request for the choice alone. {@link #builds} is scripted; {@link #runs} makes 100 real-model calls.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsAtom3Test {

    static final Path STIMULI = Path.of("target", "needs-atom3", "stimuli");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-17-needs-atoms");
    static final int N = 20, BUDGET = 105;

    static String ask(String words) {return "What does W do for the next ten minutes? Answer with one word and nothing else: " + words + ".";}

    static Map<String, String[]> cells() {
        String met = NeedsProbeF.entry(true), unmet = NeedsProbeF.entry(false), bare = NeedsProbeF.stripped(met);
        String when = "It is " + NeedsProbe2.when(NeedsProbeF.HISTORY + 1) + ". ";
        String yard = when + NeedsProbeF.SCENE + "\n\n" + ask("YARD, LEDGER or TRAYS");
        String talk = when + NeedsAtomsTest.SCENE_2 + "\n\n" + ask("TALK, LEDGER or TRAYS");
        // The scenes are the earlier ones word for word: only the last paragraph differs.
        String was = NeedsProbeF.user(false, false);
        if (!yard.startsWith(was.substring(0, was.indexOf("\n\n") + 2))) {throw new IllegalStateException("the yard scene is not 39.5's");}
        var out = new LinkedHashMap<String, String[]>();
        out.put("yard-met", new String[]{met, yard});
        out.put("yard-unmet", new String[]{unmet, yard});
        out.put("yard-neither", new String[]{bare, yard});
        out.put("talk-met", new String[]{met, talk});
        out.put("talk-unmet", new String[]{unmet, talk});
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
        // The system prompts are the frozen ones of 39.5.
        String frozen = Files.readString(Path.of("target", "needs-probe-f", "stimuli", "entry-unmet.txt"));
        assertThat(frozen).startsWith("### system\n" + first.get("yard-unmet")[0] + "\n### user\n");
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs atom 3: " + first.size() + " stimuli, manifest sha256 " + NeedsProbe.sha256(m));
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-atom3");}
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
            var allowed = cell.startsWith("talk") ? List.of("TALK", "LEDGER", "TRAYS") : NeedsProbeF.WORDS;
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= N; i++) {reqs.add(new String[]{system, user, "atom3-t" + i});}
            RealModelSupport.prefetch(reqs);
            var c = new LinkedHashMap<String, Integer>();
            for (String w : allowed) {c.put(w, 0);}
            c.put("none", 0);
            for (int i = 0; i < N; i++) {
                String reply = rm.call(system, user, reqs.get(i)[2]);
                String w = NeedsAtomsTest.lastWord(reply, allowed);
                c.merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("cell", cell, "trial", i + 1, "word", String.valueOf(w), "reply", String.valueOf(reply)));
            }
            counts.put(cell, c);
            Report.println("needs atom 3 " + cell + ": " + c);
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 41");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "20 replies per cell");
        out.put("counts", counts);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("atom3.json"), NeedsProbe.json(out));
        Report.println("needs atom 3 done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
