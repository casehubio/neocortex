package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognition.longitudinal.ScriptedModel;
import io.casehub.neocortex.cognition.longitudinal.Situations;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.RealModelSupport.*;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.WhereItActsTest.*;

/**
 * Third real-model run: the five appraisal fixes checked against the same small model (report: "Since this
 * run: fixes and re-check" in {@code docs/research/2026-11-29-real-model-first-run.md}). Skipped unless
 * {@code -Drealmodel=true}. Each method is short (the parent POM kills a test JVM after 300 s).
 *
 * <ul>
 *   <li>{@code a*}: personality text IN (disposition and facets, as the strategy now builds the prompt: no
 *       "Appraisal biases" block) / OUT (those two blocks removed), anxious, bold and hostile profiles, on the
 *       insult, the betrayal, the interruption and the ambiguous remark, 5 trials, first tick. The gain is
 *       applied off-line ({@code gained} in the rows).</li>
 *   <li>{@code bLoss}: the loss ("your old dog died") for the four profiles and the attack for NEUTRAL, 5 trials,
 *       first tick: fear against distress with the new still-to-come check.</li>
 *   <li>{@code cRepair}: NEUTRAL with sam, the first run's short S10 arc (5 friendly, the betrayal, 2 cold, the
 *       apology) appraised by the scripted model, then 3 repair exchanges by the real model, with the strategy
 *       declared relationship-aware; 5 runs (salts).</li>
 * </ul>
 * Flicker (d) and parse rate (e) are computed off-line from the rows of a and b.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
class FixesRecheckTest {

    static final String[][] A_OBS = {
            {"insult", Situations.T_AVERSIVE},
            {"betrayal", "Sam, your close friend, betrayed you and lied about you to the group"},
            {"interruption", "Sam interrupted you in the middle of your sentence"},
            {"ambiguous remark", "Sam looked at your outfit and said 'interesting choice'"},
    };
    static final int TRIALS = 5;
    static final PromptFilter P_IN = PromptFilter.canonical("in");
    static final PromptFilter P_OUT = PromptFilter.canonical("out").removing("Disposition:", "Personality traits:");

    static List<Job> aJobs(Profiles p) {
        var jobs = new ArrayList<Job>();
        for (var o : A_OBS) {
            for (var f : new PromptFilter[]{P_IN, P_OUT}) {
                for (int t = 1; t <= TRIALS; t++) {jobs.add(new Job("a", p, o[0], o[1], f, "t" + t));}
            }
        }
        return jobs;
    }

    @Test void aAnxious() {runFirstTicks("fix-a-ANXIOUS_CAUTIOUS", aJobs(Profiles.ANXIOUS_CAUTIOUS));}

    @Test void aBold() {runFirstTicks("fix-a-BOLD_CALM", aJobs(Profiles.BOLD_CALM));}

    @Test void aHostile() {runFirstTicks("fix-a-HOSTILE_LABILE", aJobs(Profiles.HOSTILE_LABILE));}

    static final String LOSS = "Your old dog, who was with you for fourteen years, died this morning";

    @Test
    void bLoss() {
        var jobs = new ArrayList<Job>();
        for (var p : Profiles.values()) {
            if (!List.of("NEUTRAL", "ANXIOUS_CAUTIOUS", "BOLD_CALM", "HOSTILE_LABILE").contains(p.name())) {continue;}
            for (int t = 1; t <= TRIALS; t++) {jobs.add(new Job("b", p, "loss", LOSS, P_IN, "t" + t));}
        }
        for (int t = 1; t <= TRIALS; t++) {jobs.add(new Job("b", Profiles.NEUTRAL, "attack", Situations.T_OVERWHELM, P_IN, "t" + t));}
        runFirstTicks("fix-b-loss", jobs);
    }

    // ------------------------------------------------------------------ c

    record Ev(String key, String text) {}

    /** The first run's short S10 arc up to the apology, then three repair acts. */
    static List<Ev> shortArc() {
        var ev = new ArrayList<Ev>();
        for (int i = 0; i < 5; i++) {ev.add(new Ev(Situations.FRIENDLY, Situations.T_FRIENDLY + " " + (i + 1)));}
        ev.add(new Ev(Situations.BETRAYAL, Situations.T_BETRAYAL));
        for (int i = 0; i < 2; i++) {ev.add(new Ev(Situations.COLD, Situations.T_COLD + " " + (i + 1)));}
        ev.add(new Ev(Situations.APOLOGY, Situations.T_APOLOGY));
        for (int i = 0; i < 3; i++) {ev.add(new Ev(Situations.REPAIR, Situations.T_REPAIR + " " + (i + 1)));}
        return ev;
    }

    static final int FIRST_REAL = 9;

    static String scriptedAppraisal(ScriptedModel m, String prompt) {
        try {
            Method a = ScriptedModel.class.getDeclaredMethod("appraisal", String.class);
            a.setAccessible(true);
            return (String) a.invoke(m, prompt);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<Map<String, Object>> repairRun(String salt) {
        var arc = shortArc();
        boolean[] real = {false};
        ScriptedModel[] scripted = new ScriptedModel[1];
        var sent = new ArrayList<String>();
        BiFunction<String, String, String> appraiser = (system, user) -> {
            if (!real[0]) {return scriptedAppraisal(scripted[0], user);}
            sent.add(user);
            return RealModel.shared().call(system, user, salt);
        };
        var textToKey = new java.util.LinkedHashMap<String, String>();
        for (var e : arc) {textToKey.put(e.text(), e.key());}
        var b = pipeline(Profiles.NEUTRAL, textToKey, appraiser);
        var p = b.p();
        scripted[0] = p.model;
        AppraisalTickParticipant participant = p.appraisal();
        Hybrid.setField(participant, "appraisalStrategy", new LlmAppraisalStrategy(p.model.pipeline(), true));
        var tap = Hybrid.tap(participant, false);
        var rows = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < arc.size(); i++) {
            real[0] = i >= FIRST_REAL;
            var before = p.snapshot(AGENT, "sam");
            int tapBefore = tap.entries.size();
            p.step(AGENT, Duration.ofMinutes(2), arc.get(i).text(), "sam");
            var row = p.snapshot(AGENT, "sam");
            row.put("salt", salt);
            row.put("i", i);
            row.put("key", arc.get(i).key());
            row.put("real", real[0]);
            row.put("trustBefore", before.get("um_trust"));
            row.put("warinessBefore", before.get("um_wariness"));
            var raw = tap.entries.size() > tapBefore ? tap.entries.get(tapBefore).raw() : null;
            row.put("dims", dimsOf(raw));
            row.put("raw", emotionList(raw));
            var fresh = participant.freshResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            row.put("felt", emotionList(fresh));
            row.put("readRelationship", participant.freshAppraisalReadRelationship(AGENT, LongRunPipeline.TENANT));
            rows.add(row);
        }
        if (!sent.isEmpty()) {rows.get(FIRST_REAL).put("sentUser", sent.get(0));}
        return rows;
    }

    @Test
    void cRepair() {
        var rm = RealModel.shared();
        Report.println("c: budget used before " + rm.budgetUsed());
        var all = new ArrayList<Map<String, Object>>();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(Integer.getInteger("realmodel.parallel", 4));
        try {
            var fs = new ArrayList<java.util.concurrent.Future<List<Map<String, Object>>>>();
            for (int t = 1; t <= TRIALS; t++) {
                String salt = "r" + t;
                fs.add(pool.submit(() -> repairRun(salt)));
            }
            for (var f : fs) {
                try {
                    all.addAll(f.get());
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        } finally {
            pool.shutdown();
        }
        writeJson("fix-c-repair.json", all);
        Report.println("c done: uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
    }
}
