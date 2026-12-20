package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.Entry;
import io.casehub.neocortex.cognitive.tck.Kit;
import io.casehub.neocortex.cognitive.tck.Verdict;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What ties the cognitive TCK (module {@code cognitive-tck}) to the probes of this module that its first entries
 * came from. The kit's own checks are in its module ({@code CognitiveTckTest} there).
 *
 * <p>{@link #runs} makes real-model calls: {@code -Dtck.entry}, {@code -Dtck.arm} (briefed or emergent),
 * {@code -Drealmodel.model} for the model, 20 calls per form.
 */
class CognitiveTckBridgeTest {

    static final int N = Verdict.N;

    /** The cognitive system's own system prompts for an entry's two forms, in the order of its {@code forms}. */
    static final Map<String, Supplier<String[]>> EMERGENT = Map.of(
            "GB-001", () -> new String[]{NeedsProbeF.entry(false), NeedsProbeF.entry(true)},
            "GB-002", () -> new String[]{NeedsProbeF.entry(false), NeedsProbeF.entry(true)});

    static Kit kit;

    @BeforeAll
    static void load() {kit = Kit.open();}

    /** GB-001 is version 1 of section 46, word for word, so its results are those of 46.4. */
    @Test
    void theFirstEntryIsTheBriefThatWasRun() {
        Entry e = kit.entry("GB-001");
        assertThat(e.user()).isEqualTo(NeedsGoldenBriefTest.user());
        assertThat(e.forms().get("unmet")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("v1")[0]);
        assertThat(e.forms().get("met")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("v1")[1]);
        assertThat(kit.entry("GB-002").forms().get("unmet")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("core")[0]);
    }

    @Test
    @EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        String id = System.getProperty("tck.entry"), arm = System.getProperty("tck.arm", "briefed");
        Entry e = kit.entry(id);
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-tck");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(2 * N + 5));}
        var rm = RealModel.shared();
        var names = e.formNames();
        String[] systems = arm.equals("emergent") ? EMERGENT.get(id).get() : new String[]{e.forms().get(names.get(0)), e.forms().get(names.get(1))};
        if (arm.equals("diagnosis")) {
            // Matrix row P0, briefed: the cognitive system's own prompt with the body of the brief added after it.
            String[] own = EMERGENT.get(id).get();
            for (int f = 0; f < 2; f++) {systems[f] = own[f] + "\n\n" + systems[f].substring(systems[f].indexOf("\n\n") + 2);}
        }
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        for (int f = 0; f < 2; f++) {
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= N; i++) {reqs.add(new String[]{systems[f], e.user(), "tck-" + id + "-" + arm + "-t" + i});}
            RealModelSupport.prefetch(reqs);
            for (int i = 0; i < N; i++) {
                String reply = rm.call(systems[f], e.user(), reqs.get(i)[2]);
                String w = NeedsAtomsTest.lastWord(reply, e.words());
                counts.computeIfAbsent(names.get(f), k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("form", names.get(f), "trial", i + 1, "word", String.valueOf(w), "reply", String.valueOf(reply)));
            }
        }
        String word = e.expect().word();
        int more = counts.get(e.expect().more()).getOrDefault(word, 0), less = counts.get(e.expect().less()).getOrDefault(word, 0);
        Report.println("golden brief " + id + " " + arm + " " + rm.model() + ": " + counts + " -> " + word + " " + more + " against " + less + ": " + Verdict.of(more, less));
        var out = new LinkedHashMap<String, Object>();
        out.put("entry", id);
        out.put("arm", arm);
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("counts", counts);
        out.put("verdict", Verdict.of(more, less));
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(kit.dir().resolve(Kit.DATA).resolve(id + "-" + arm + "-" + rm.model() + ".json"), NeedsProbe.json(out));
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
