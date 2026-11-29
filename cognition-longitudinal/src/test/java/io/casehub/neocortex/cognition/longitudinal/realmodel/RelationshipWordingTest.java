package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognition.longitudinal.ScriptedModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.FixesRecheckTest.FIRST_REAL;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.FixesRecheckTest.scriptedAppraisal;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.FixesRecheckTest.shortArc;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.RealModelSupport.*;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.WhereItActsTest.*;

/**
 * Fourth real-model run: which wording of the relationship block carries relationship history into the
 * appraisal of a good act from a distrusted partner (report: "Follow-up: which wording carries relationship
 * history" in {@code docs/research/2026-11-29-where-personality-and-relationship-act.md}). One small model,
 * {@code claude -p --model haiku}; skipped unless {@code -Drealmodel=true}; each method is short (the parent POM
 * kills a test JVM after 300 s) and resumes from the disk cache.
 *
 * <p>Fixed state: the pipeline's own state at the first repair exchange of the first run's short S10 arc (5
 * friendly, the betrayal, 2 cold, the apology), scripted, with the default (not relationship-aware) strategy.
 * {@link #zCaptureState} prints the relationship block the current {@code LlmAppraisalStrategy} builds there
 * ({@link #IMPL}, the baseline). Every other cell is the Q2 first-tick setup (NEUTRAL, the same four acts, the
 * block inserted where the pipeline places it) with ONE change against {@link #IMPL}; controls: no block, Q2's
 * exact threat block, Q2's exact graded block, all under the current system prompt.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
class RelationshipWordingTest {

    // ------------------------------------------------------------------ blocks

    /**
     * The baseline: the block {@code LlmAppraisalStrategy} built at the fixed state before this follow-up (as
     * printed by the pipeline in the run of 2026-11-30, at trust 0.27). Since the follow-up the strategy builds
     * {@link #X2} there (checked by zCaptureState).
     */
    static final String IMPL = "Relationship with sam:\n"
                               + "- Trust: 0.27 (0 none, 1 complete). You are wary of sam. You trusted sam more before they let you down, and that trust has not come back.\n"
                               + "- You know sam a little and feel some warmth toward them.\n"
                               + "- Intimacy: 0.00\n"
                               + "- Utility: 0.00";

    static final String BETRAYAL_SENTENCE = " You trusted sam more before they let you down, and that trust has not come back.";

    static String implWith(String from, String to) {
        if (!IMPL.contains(from)) {throw new IllegalStateException("IMPL does not contain " + from);}
        return IMPL.replace(from, to);
    }

    /** F1: trust on the signed scale Q2 printed (2 × 0.27 − 1), no anchor. */
    static final String F_SIGNED = implWith("0.27 (0 none, 1 complete)", "-0.46");
    /** F2: trust in words only. */
    static final String F_WORDS = implWith("- Trust: 0.27 (0 none, 1 complete). ", "- ");
    /** F3: no betrayal sentence. */
    static final String F_NO_BETRAYAL = implWith(BETRAYAL_SENTENCE, "");
    /** F4: the betrayal sentence naming what happened (Q2's graded wording of it). */
    static final String F_BETRAYAL_NAMED = implWith(BETRAYAL_SENTENCE,
            " You trusted sam fairly well until sam betrayed you recently; your trust is now low and has not come back.");
    /** F5: no acquaintance/warmth line. */
    static final String F_NO_WARMTH = implWith("\n- You know sam a little and feel some warmth toward them.", "");
    /** F5b: a strongly warm line, to see whether warmth counteracts low trust. */
    static final String F_CLOSE = implWith("You know sam a little and feel some warmth toward them.",
                                           "You know sam well and are close to them.");

    /** Current system sentence and paragraph, and Q2's paragraph (system prompt a6421da5b200). */
    static final String SYS_SENTENCE = " The relationship is the background to the act; the act itself is what is appraised.";
    static final String SYS_CURRENT = "When a relationship is provided, it describes how this character views the other person: "
                                      + "how far they trust them, how well they know them and how close they feel, and whether an "
                                      + "earlier betrayal still weighs. Trust, intimacy, and utility shape the emotional response — "
                                      + "low trust with high utility produces vigilant instrumentalism, not warmth. The relationship "
                                      + "is the background to the act; the act itself is what is appraised.";
    static final String SYS_Q2 = "When a relationship is provided, it describes how this character views the other person. "
                                 + "Trust, intimacy, and utility shape the emotional response — low trust with high utility "
                                 + "produces vigilant instrumentalism, not warmth. The role and description ground the "
                                 + "character's stance toward this specific person.";

    static PromptFilter cell(String name, String block) {return withRel(name, block);}

    static final PromptFilter NONE = PromptFilter.canonical("none").removing(REL_HEADER);
    static final PromptFilter Q2_THREAT = cell("q2-threat", REL_THREAT);
    static final PromptFilter Q2_GRADED = cell("q2-graded", REL_GRADED);
    static final PromptFilter BASE = cell("impl", IMPL);

    static final PromptFilter[] CONTROLS = {NONE, Q2_THREAT, Q2_GRADED, BASE};

    static final PromptFilter[] FACTORS = {
            cell("f1-signed", F_SIGNED),
            cell("f2-words", F_WORDS),
            cell("f3-no-betrayal", F_NO_BETRAYAL),
            cell("f4-betrayal-named", F_BETRAYAL_NAMED),
            cell("f5-no-warmth", F_NO_WARMTH),
            cell("f5b-close", F_CLOSE),
            cell("f8-system-q2", IMPL).systemReplacing(SYS_CURRENT, SYS_Q2),
            cell("f8b-no-system-sentence", IMPL).systemReplacing(SYS_SENTENCE, ""),
            // F9: block right after the situation instead of after the disposition
            PromptFilter.canonical("f9-after-situation").settingBlock(REL_HEADER, IMPL, "Current mood"),
    };

    // ------------------------------------------------------------------ jobs

    static List<Job> jobs(PromptFilter f, int strong, int weak) {
        var jobs = new ArrayList<Job>();
        for (var a : Q2_ACTS) {
            boolean main = a[0].equals("repair gesture") || a[0].equals("neutral remark");
            int n = main ? strong : weak;
            for (int t = 1; t <= n; t++) {jobs.add(new Job("rw", Profiles.NEUTRAL, a[0], a[1], f, "t" + t));}
        }
        return jobs;
    }

    @Test void c1Controls() {
        var all = new ArrayList<Job>();
        for (var f : new PromptFilter[]{NONE, Q2_THREAT}) {all.addAll(jobs(f, 5, 5));}
        runFirstTicks("rw-controls-1", all);
    }

    @Test void c2Controls() {
        var all = new ArrayList<Job>();
        for (var f : new PromptFilter[]{Q2_GRADED, BASE}) {all.addAll(jobs(f, 5, 5));}
        runFirstTicks("rw-controls-2", all);
    }

    @Test void f1Factors() {runFactors("rw-factors-1", 0, 3);}

    @Test void f2Factors() {runFactors("rw-factors-2", 3, 6);}

    @Test void f3Factors() {runFactors("rw-factors-3", 6, 9);}

    static void runFactors(String name, int from, int to) {
        var all = new ArrayList<Job>();
        for (int i = from; i < to; i++) {all.addAll(jobs(FACTORS[i], 5, 3));}
        runFirstTicks(name, all);
    }

    /**
     * Combinations, chosen after the single factors (each moved the repair act by at most −0.16 at n = 5, none
     * passing the criterion alone). The betrayal sentence uses only what the pipeline holds (that the last bad
     * exchange came from trust above the prior and trust has not come back; no time of the betrayal is held,
     * so no "recently").
     */
    static final String BETRAYAL_NAMED_HELD = " You trusted sam until they betrayed you, and that trust has not come back.";
    /** X1: betrayal named + no warmth line, trust on [0, 1]. */
    static final String X1 = implWith(BETRAYAL_SENTENCE, BETRAYAL_NAMED_HELD)
            .replace("\n- You know sam a little and feel some warmth toward them.", "");
    /** X2: X1 with trust on the signed scale. */
    static final String X2 = X1.replace("0.27 (0 none, 1 complete)", "-0.46");
    /** X3: betrayal named + signed trust, warmth line kept. */
    static final String X3 = implWith(BETRAYAL_SENTENCE, BETRAYAL_NAMED_HELD).replace("0.27 (0 none, 1 complete)", "-0.46");

    @Test void f4Extra() {
        var all = new ArrayList<Job>();
        all.addAll(jobs(cell("x1-named-nowarmth", X1), 5, 0));
        all.addAll(jobs(cell("x2-named-nowarmth-signed", X2), 5, 0));
        for (var j : jobs(cell("x3-named-signed", X3), 5, 0)) {if (j.obsLabel().equals("repair gesture")) {all.add(j);}}
        runFirstTicks("rw-extra", all);
    }

    // ------------------------------------------------------------------ in-arc state

    /** The short S10 arc up to the first repair, scripted, default strategy; returns the pipeline at that point. */
    record ArcState(LongRunPipeline p, Hybrid.Tap tap, BiFunction<String, String, String>[] real, List<String> sent) {}

    @SuppressWarnings("unchecked")
    static ArcState arcToRepair(boolean relationshipAware) {
        var arc = shortArc();
        BiFunction<String, String, String>[] real = new BiFunction[1];
        ScriptedModel[] scripted = new ScriptedModel[1];
        var sent = Collections.synchronizedList(new ArrayList<String>());
        BiFunction<String, String, String> appraiser = (system, user) -> {
            if (real[0] == null) {return scriptedAppraisal(scripted[0], user);}
            sent.add(user);
            return real[0].apply(system, user);
        };
        var textToKey = new LinkedHashMap<String, String>();
        for (var e : arc) {textToKey.put(e.text(), e.key());}
        var b = pipeline(Profiles.NEUTRAL, textToKey, appraiser);
        var p = b.p();
        scripted[0] = p.model;
        AppraisalTickParticipant participant = p.appraisal();
        if (relationshipAware) {
            Hybrid.setField(participant, "appraisalStrategy", new LlmAppraisalStrategy(p.model.pipeline(), true));
        }
        var tap = Hybrid.tap(participant, false);
        for (int i = 0; i < FIRST_REAL; i++) {p.step(AGENT, Duration.ofMinutes(2), arc.get(i).text(), "sam");}
        return new ArcState(p, tap, real, sent);
    }

    /** Prints the block and trust state at the fixed state, and checks it is the shipped wording (no model call). */
    @Test
    void zCaptureState() {
        var s = arcToRepair(false);
        var captured = new ArrayList<String>();
        s.real()[0] = (system, user) -> {captured.add(user); return null;};
        var before = s.p().snapshot(AGENT, "sam");
        s.p().step(AGENT, Duration.ofMinutes(2), shortArc().get(FIRST_REAL).text(), "sam");
        String user = captured.get(0);
        int at = user.indexOf("Relationship with sam:");
        int end = user.indexOf("\n\n", at);
        String block = end < 0 ? user.substring(at) : user.substring(at, end);
        Report.println("STATE trust " + before.get("um_trust") + " wariness " + before.get("um_wariness")
                       + " familiarity " + before.get("um_familiarity") + "\nPROMPT\n" + user + "\nBLOCK\n" + block
                       + "\nMATCHES X2 " + block.equals(X2));
        var out = new LinkedHashMap<String, Object>();
        out.put("trust", before.get("um_trust"));
        out.put("wariness", before.get("um_wariness"));
        out.put("prompt", user);
        out.put("block", block);
        out.put("matchesShipped", block.equals(X2));
        writeJson("rw-state-shipped.json", out);
        if (!block.equals(X2)) {throw new AssertionError("X2 is not the implemented block:\n" + block);}
    }

    /** F10: the in-arc context (drives, mood as the pipeline has them at the repair) with the implemented block. */
    @Test
    void f5InArc() {
        var rows = Collections.synchronizedList(new ArrayList<Map<String, Object>>());
        var pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            var fs = new ArrayList<java.util.concurrent.Future<?>>();
            for (var a : Q2_ACTS) {
                boolean main = a[0].equals("repair gesture") || a[0].equals("neutral remark");
                for (int t = 1; t <= (main ? 5 : 3); t++) {
                    String salt = "t" + t;
                    fs.add(pool.submit(() -> rows.add(inArcCell(a[0], a[1], salt))));
                }
            }
            for (var f : fs) {
                try {
                    f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        } finally {
            pool.shutdown();
        }
        writeJson("rw-f10-in-arc.json", new ArrayList<>(rows));
    }

    static Map<String, Object> inArcCell(String label, String act, String salt) {
        var s = arcToRepair(false);
        var f = PromptFilter.canonical("f10-in-arc").settingBlock("Situation:", "Situation:\n" + act, null);
        var sentLog = Collections.synchronizedList(new ArrayList<PromptFilter.Sent>());
        s.real()[0] = f.around(Hybrid.real(salt), sentLog, salt);
        int tapBefore = s.tap().entries.size();
        s.p().step(AGENT, Duration.ofMinutes(2), shortArc().get(FIRST_REAL).text(), "sam");
        var raw = s.tap().entries.size() > tapBefore ? s.tap().entries.get(tapBefore).raw() : null;
        var row = new LinkedHashMap<String, Object>();
        row.put("experiment", "rw");
        row.put("profile", "NEUTRAL");
        row.put("obs", label);
        row.put("condition", "f10-in-arc");
        row.put("salt", salt);
        row.put("dims", dimsOf(raw));
        row.put("raw", emotionList(raw));
        row.put("sentUser", sentLog.isEmpty() ? null : sentLog.get(0).user());
        return row;
    }

    // ------------------------------------------------------------------ repair arcs under both flag settings

    /** 3 repair acts by the real model after the scripted arc; flag on or off; 5 runs. */
    static List<Map<String, Object>> repairArc(boolean aware, String salt, PromptFilter wording) {
        var s = arcToRepair(aware);
        var arc = shortArc();
        s.real()[0] = wording.around(Hybrid.real(salt), null, salt);
        var rows = new ArrayList<Map<String, Object>>();
        for (int i = FIRST_REAL; i < arc.size(); i++) {
            var before = s.p().snapshot(AGENT, "sam");
            int tapBefore = s.tap().entries.size();
            s.p().step(AGENT, Duration.ofMinutes(2), arc.get(i).text(), "sam");
            var after = s.p().snapshot(AGENT, "sam");
            var raw = s.tap().entries.size() > tapBefore ? s.tap().entries.get(tapBefore).raw() : null;
            var row = new LinkedHashMap<String, Object>();
            row.put("aware", aware);
            row.put("wording", wording.name());
            row.put("salt", salt);
            row.put("i", i);
            row.put("trustBefore", before.get("um_trust"));
            row.put("warinessBefore", before.get("um_wariness"));
            row.put("trustAfter", after.get("um_trust"));
            row.put("dims", dimsOf(raw));
            row.put("raw", emotionList(raw));
            row.put("sentUser", s.sent().isEmpty() ? null : s.sent().get(s.sent().size() - 1));
            rows.add(row);
        }
        return rows;
    }

    /** The wording to measure in the repair arcs: identity (the strategy's own block) unless set after the factors. */
    static final PromptFilter ARC_WORDING = PromptFilter.canonical("as-built");

    static void arcs(boolean aware) {
        var all = Collections.synchronizedList(new ArrayList<Map<String, Object>>());
        var pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            var fs = new ArrayList<java.util.concurrent.Future<?>>();
            for (int t = 1; t <= 5; t++) {
                String salt = "r" + t;
                fs.add(pool.submit(() -> all.addAll(repairArc(aware, salt, ARC_WORDING))));
            }
            for (var f : fs) {
                try {
                    f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        } finally {
            pool.shutdown();
        }
        writeJson("rw-arc-" + (aware ? "aware" : "wary") + ".json", new ArrayList<>(all));
    }

    @Test void g1ArcAware() {arcs(true);}

    @Test void g2ArcWary() {arcs(false);}
}
