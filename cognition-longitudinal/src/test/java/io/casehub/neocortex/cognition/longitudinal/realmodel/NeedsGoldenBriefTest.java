package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Protocol section 46: a golden brief. A system prompt written by hand, with no cognitive pipeline, revised until
 * the passage shows the need. It is a BRIEFED reference: it shows what the right text can do and what the pipeline
 * has to come to say on its own. Nothing in it is copied into an emergent character's prompt.
 *
 * <p>The user message is atom 2's (section 40), where the pipeline's prompt gave TALK 0 of 40. Each version of the
 * brief is kept here; a version is never edited once run. {@code -Dgolden.version=v1} picks one;
 * {@code -Dgolden.from} and {@code -Dgolden.to} pick the trials (a tuning round is 1 to 10; the confirming draw 11 to 30).
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsGoldenBriefTest {

    static final Path STIMULI = Path.of("target", "needs-golden", "stimuli");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-20-golden-brief");
    static final int CAP = 140;
    static final List<String> WORDS = List.of("TALK", "LEDGER", "TRAYS");

    static String user() {return "It is " + NeedsProbe2.when(NeedsProbeF.HISTORY + 1) + ". " + NeedsAtomsTest.SCENE_2 + "\n\n" + NeedsAtomsTest.REQUEST_2;}

    /** version -> {unmet brief, met brief}. Briefed text: it may tell, name feelings and say what W is like. */
    static final Map<String, String[]> BRIEFS = briefs();

    static Map<String, String[]> briefs() {
        var m = new LinkedHashMap<String, String[]>();
        String who = "You are writing as W, in W's own voice.\n\nW works in the seed house with mara. W likes mara and is easy with her; "
                     + "talking with her while they work is usually the best part of W's day. ";
        m.put("v1", new String[]{
                who + "For two days W has kept to the bench and has not really spoken with anyone. W feels it: the quiet has started to weigh, "
                + "and W has wanted company more with every hour. mara being at the same bench and silent makes it sharper, not easier. W is also "
                + "curious about the old ledger from the seed store, but that can wait; what W wants most right now is to talk with someone. W "
                + "is not shy about starting a conversation.",
                who + "Over the last two days W has sat and talked with mara and the others at every break, the last time three hours ago. W has "
                + "had plenty of company and feels settled; a quiet stretch suits W now. W is curious about the old ledger from the seed store "
                + "and has been waiting for a quiet moment to open it."});
        // 46.5: the unmet form of v1 in its six parts, one removed at a time, and the core of three. The met form is v1's.
        String open = "You are writing as W, in W's own voice.\n\nW works in the seed house with mara. ";
        var parts = new LinkedHashMap<String, String>();
        parts.put("bond", "W likes mara and is easy with her; talking with her while they work is usually the best part of W's day. ");
        parts.put("days", "For two days W has kept to the bench and has not really spoken with anyone. ");
        parts.put("feeling", "W feels it: the quiet has started to weigh, and W has wanted company more with every hour. ");
        parts.put("now", "mara being at the same bench and silent makes it sharper, not easier. ");
        parts.put("first", "W is also curious about the old ledger from the seed store, but that can wait; what W wants most right now is to talk with someone. ");
        parts.put("manner", "W is not shy about starting a conversation.");
        if (!(open + String.join("", parts.values())).equals(m.get("v1")[0])) {throw new IllegalStateException("the parts do not make version 1");}
        for (String drop : parts.keySet()) {
            var sb = new StringBuilder(open);
            parts.forEach((k, v) -> {if (!k.equals(drop)) {sb.append(v);}});
            m.put("no-" + drop, new String[]{sb.toString().strip(), m.get("v1")[1]});
        }
        m.put("core", new String[]{(open + parts.get("bond") + parts.get("days") + parts.get("feeling")).strip(), m.get("v1")[1]});
        return m;
    }

    static String text(String version, int state) {return NeedsAtomsTest.text(new String[]{BRIEFS.get(version)[state], user()});}

    @Test
    void builds() {
        var manifest = new LinkedHashMap<String, Object>();
        for (var v : BRIEFS.keySet()) {
            for (int s = 0; s < 2; s++) {
                String name = v + (s == 0 ? "-unmet" : "-met");
                NeedsProbe.write(STIMULI.resolve(name + ".txt"), text(v, s));
                manifest.put(name, NeedsProbe.sha256(text(v, s)));
            }
        }
        // The user message is atom 2's, unchanged.
        assertThat(user()).endsWith("TALK, LEDGER or TRAYS.");
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs golden: " + manifest);
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-golden");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(CAP));}
        String version = System.getProperty("golden.version");
        int from = Integer.getInteger("golden.from", 1), to = Integer.getInteger("golden.to", 10);
        var rm = RealModel.shared();
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        for (int s = 0; s < (Boolean.getBoolean("golden.unmetOnly") ? 1 : 2); s++) {
            String cell = version + (s == 0 ? "-unmet" : "-met"), system = BRIEFS.get(version)[s];
            var reqs = new ArrayList<String[]>();
            for (int i = from; i <= to; i++) {reqs.add(new String[]{system, user(), "golden-" + version + "-t" + i});}
            RealModelSupport.prefetch(reqs);
            for (int i = 0; i < reqs.size(); i++) {
                String reply = rm.call(system, user(), reqs.get(i)[2]);
                String w = NeedsAtomsTest.lastWord(reply, WORDS);
                counts.computeIfAbsent(cell, k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("cell", cell, "trial", from + i, "word", String.valueOf(w), "quotedSpeech", NeedsAtom4Test.quotedSpeech(reply), "reply", String.valueOf(reply)));
            }
        }
        counts.forEach((k, v) -> Report.println("needs golden " + k + " trials " + from + "-" + to + ": " + v));
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 46");
        out.put("version", version);
        out.put("trials", from + "-" + to);
        out.put("briefUnmet", BRIEFS.get(version)[0]);
        out.put("briefMet", BRIEFS.get(version)[1]);
        out.put("user", user());
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("counts", counts);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve(version + "-t" + from + "-" + to + ".json"), NeedsProbe.json(out));
        Report.println("needs golden done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
