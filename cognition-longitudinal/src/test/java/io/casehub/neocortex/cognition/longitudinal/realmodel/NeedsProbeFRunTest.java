package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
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

/**
 * Stage F's real-model run (protocol 39.3): 5 cells of 20 acting calls, no coder. Skipped unless both
 * {@code -Drealmodel=true} and {@code -Dneeds.probe=true}. The stimuli are read from the files
 * {@link NeedsProbeFBuilderTest} wrote and checked against the manifest. Replies are cached one by one, so a
 * run cut short loses nothing that was saved; run again until it reports all cells.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsProbeFRunTest {

    static final List<String> CELLS = List.of("history-met", "history-unmet", "entry-met", "entry-unmet", "neither");

    static String[] load(String name) throws Exception {
        String expected = null;
        for (JsonNode e : RealModelSupport.JSON.readTree(NeedsProbeF.MANIFEST.toFile()).path("stimuli")) {
            if (e.path("name").asText().equals(name)) {expected = e.path("sha256").asText();}
        }
        String text = Files.readString(NeedsProbeF.STIMULI.resolve(name + ".txt"));
        if (expected == null || !NeedsProbe.sha256(text).equals(expected)) {throw new IllegalStateException("stimulus " + name + " does not match the manifest");}
        String marker = "\n### user\n";
        int at = text.indexOf(marker);
        return new String[]{text.substring("### system\n".length(), at), text.substring(at + marker.length(), text.length() - 1)};
    }

    @Test
    void stageF() throws Exception {
        if (!RealModel.enabled()) {return;}
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-f");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(NeedsProbeF.BUDGET));}
        var rm = RealModel.shared();
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        int none = 0;
        for (String cell : CELLS) {
            var s = load(cell);
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= NeedsProbeF.N; i++) {reqs.add(new String[]{s[0], s[1], "F-t" + i});}
            RealModelSupport.prefetch(reqs);
            var c = new LinkedHashMap<String, Integer>();
            for (String w : NeedsProbeF.WORDS) {c.put(w, 0);}
            c.put("none", 0);
            for (int i = 0; i < NeedsProbeF.N; i++) {
                String reply = rm.call(s[0], s[1], reqs.get(i)[2]);
                String w = NeedsProbeF.word(reply);
                c.merge(w == null ? "none" : w, 1, Integer::sum);
                if (w == null) {none++;}
                rows.add(Map.of("cell", cell, "trial", i + 1, "word", String.valueOf(w), "reply", String.valueOf(reply)));
            }
            counts.put(cell, c);
            Report.println("stage F " + cell + ": " + c);
        }
        int context = counts.get("history-unmet").get("YARD") - counts.get("history-met").get("YARD");
        int entry = counts.get("entry-unmet").get("YARD") - counts.get("entry-met").get("YARD");
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "F");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "20 replies per cell");
        out.put("counts", counts);
        out.put("context effect (history-unmet less history-met, YARD)", context + ": " + NeedsProbe2.rule20(counts.get("history-unmet").get("YARD"), counts.get("history-met").get("YARD")));
        out.put("entry effect (entry-unmet less entry-met, YARD)", entry + ": " + NeedsProbe2.rule20(counts.get("entry-unmet").get("YARD"), counts.get("entry-met").get("YARD")));
        out.put("replies without one of the three words", none);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(Path.of("..", "docs", "research", "data", "2026-12-17-needs-probe-f", "stage-f.json"), NeedsProbe.json(out));
        Report.println("stage F context effect " + out.get("context effect (history-unmet less history-met, YARD)") + "; entry effect "
                       + out.get("entry effect (entry-unmet less entry-met, YARD)") + "; without a word " + none + "; budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
