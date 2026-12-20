package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.appraisal.ReactivityGain;
import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognition.longitudinal.Situations;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.RealModelSupport.*;

/**
 * First real-model check of the appraisal: twelve short observations, one tick each on a fresh pipeline,
 * scripted model vs the real {@code LlmAppraisalStrategy} talking to a small real model (see {@link RealModel}).
 * Report: {@code docs/research/2026-11-29-real-model-first-run.md}.
 *
 * <p>Skipped unless {@code -Drealmodel=true}. Run:
 * <pre>
 * mvn -o -q --batch-mode test -pl cognition-longitudinal -Dsurefire.rerunFailingTestsCount=0 \
 *     -Dtest=RealModelAppraisalProbeTest -Drealmodel=true
 * </pre>
 * Every call is cached (see {@link RealModel}); with the cache present a rerun makes no model call
 * ({@code -Drealmodel.offline=true} enforces that). Output: {@code target/longitudinal/RealModelAppraisalProbeTest.txt}
 * and JSON in {@code target/longitudinal/realmodel/}.
 *
 * <ul>
 *   <li>plumbing: a fixed set of malformed replies through the real strategy and tick (no model call), and an
 *       audit of every real reply against the schema the strategy asks for;</li>
 *   <li>realism: per observation, real check values (3 trials, neutral profile) against the scripted vector;</li>
 *   <li>personality: four profiles, with the personality text in the appraisal prompt (3 trials) and with it
 *       blanked from the prompt only (2 trials) — the mechanical gain applies in both;</li>
 *   <li>noise: ten trials of two observations.</li>
 * </ul>
 *
 * <p>Budget policy in {@link #probe}: after the first run's budget was spent, new model calls are allowed only
 * for the hostile-labile profile's first present trial; every other job runs only if its call is already
 * cached (the first run's noise jobs and most hostile-labile trials are therefore not in the results). Remove
 * the policy block to run the full set (254 first-tick calls plus the coping re-appraisals they trigger).
 * The surefire fork is killed after 300 seconds (parent POM); a run that is cut off resumes from the cache.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RealModelAppraisalProbeTest {

    /** label, scripted key (nearest scripted category, null = none), text. */
    static final String[][] OBS = {
            {"insult", Situations.AVERSIVE, Situations.T_AVERSIVE},
            {"praise", Situations.MILD_POS, Situations.T_MILD_POS},
            {"threat (attack)", Situations.OVERWHELM, Situations.T_OVERWHELM},
            {"loss", Situations.MILD_NEG, "You learn that your old dog died this morning"},
            {"neutral remark", Situations.NEUTRAL, Situations.T_NEUTRAL},
            {"apology", Situations.APOLOGY, Situations.T_APOLOGY},
            {"betrayal by a friend", Situations.BETRAYAL, "Sam, your close friend, betrayed you and lied about you to the group"},
            {"good news", Situations.MILD_POS, "You got the job you applied for"},
            {"interruption", Situations.COLD, "Sam interrupted you in the middle of your sentence"},
            {"boredom / repetition", Situations.NEUTRAL, "Sam told you the same long story for the fifth time"},
            {"ambiguous remark", null, "Sam looked at your outfit and said 'interesting choice'"},
            {"compliment from a disliked person", Situations.MILD_POS, "Mara, whom you dislike, complimented your work"},
    };
    static final int PRESENT_TRIALS = 3, ABSENT_TRIALS = 2, NOISE_TRIALS = 10;
    static final int[] NOISE_OBS = {0, 10};

    static Map<String, String> textToKey() {
        var m = new LinkedHashMap<String, String>();
        for (var o : OBS) {if (o[1] != null) {m.put(o[2], o[1]);}}
        return m;
    }

    /** One tick of one observation on a fresh pipeline; the record of what happened. */
    static Map<String, Object> runOne(Profiles profile, String[] obs, BiFunction<String, String, String> appraiser,
                                      boolean hidePersonality, String condition, String salt) {
        var b = pipeline(profile, textToKey(), appraiser);
        var tap = Hybrid.tap(b.p().appraisal(), hidePersonality);
        var row = new LinkedHashMap<String, Object>();
        row.put("profile", profile.name());
        row.put("obs", obs[0]);
        row.put("condition", condition);
        row.put("salt", salt);
        String error = null;
        try {
            b.p().step(AGENT, Duration.ofMinutes(1), obs[2], null);
        } catch (RuntimeException e) {
            error = e.toString();
        }
        row.put("tickError", error);
        var entry = tap.last();
        var raw = entry != null ? entry.raw() : null;
        var fresh = b.p().appraisal().freshResult(AGENT, LongRunPipeline.TENANT).orElse(null);
        var w = b.p().defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT).appraisalWeights();
        row.put("gainNeg", w.negativeReactivity());
        row.put("gainPos", w.positiveReactivity());
        row.put("dims", dimsOf(raw));
        row.put("rawEmotions", emotions(raw));
        row.put("finalEmotions", emotions(fresh));
        row.put("rawPeak", raw != null ? peak(raw.emotions()) : 0.0);
        row.put("rawPeakNeg", raw != null ? peakNeg(raw.emotions()) : 0.0);
        row.put("rawPeakPos", raw != null ? peakPos(raw.emotions()) : 0.0);
        row.put("finalPeak", fresh != null ? peak(fresh.emotions()) : 0.0);
        row.put("finalPeakNeg", fresh != null ? peakNeg(fresh.emotions()) : 0.0);
        row.put("finalPeakPos", fresh != null ? peakPos(fresh.emotions()) : 0.0);
        // The gain applied once to this raw result, for comparison with what the tick produced.
        var gainedOnce = raw != null ? ReactivityGain.apply(raw, w) : null;
        row.put("gainOncePeakNeg", gainedOnce != null ? peakNeg(gainedOnce.emotions()) : 0.0);
        var m = b.p().mood.currentMood(AGENT, LongRunPipeline.TENANT).orElse(null);
        row.put("P", m != null ? m.pleasure() : Double.NaN);
        row.put("A", m != null ? m.arousal() : Double.NaN);
        if (!b.exchanges().isEmpty()) {
            var ex = b.exchanges().get(b.exchanges().size() - 1);
            row.put("promptChars", ex.user().length());
            row.put("reply", ex.reply());
            var a = ReplyAudit.audit(ex.reply());
            row.put("auditClean", a.clean());
            row.put("auditOutcome", a.strategyOutcome());
            row.put("auditMissing", a.missing());
            row.put("auditOutOfRange", a.outOfRange());
            row.put("auditNonNumeric", a.nonNumeric());
            row.put("auditExtra", a.extraDims());
            row.put("auditTextOutside", a.textOutsideJson());
            row.put("auditNarrative", a.narrative());
            row.put("auditUnknownTendencies", a.unknownTendencies());
            row.put("userPrompt", ex.user());
        }
        return row;
    }

    record Job(Profiles profile, String[] obs, boolean hide, String condition, String salt) {}

    static List<Job> jobs() {
        var jobs = new ArrayList<Job>();
        for (var profile : Profiles.values()) {
            for (var o : OBS) {
                for (int t = 1; t <= PRESENT_TRIALS; t++) {jobs.add(new Job(profile, o, false, "present", "t" + t));}
                for (int t = 1; t <= ABSENT_TRIALS; t++) {jobs.add(new Job(profile, o, true, "absent", "t" + t));}
            }
        }
        for (int i : NOISE_OBS) {
            for (int t = PRESENT_TRIALS + 1; t <= NOISE_TRIALS; t++) {
                jobs.add(new Job(Profiles.NEUTRAL, OBS[i], false, "present", "t" + t));
            }
        }
        return jobs;
    }

    @Test
    @Order(1)
    void malformedRepliesDegradeSafely() {
        // No model call: fixed bad replies through the real strategy and the full tick.
        String[][] cases = {
                {"prose, no JSON", "I feel hurt and embarrassed, I want to leave."},
                {"empty reply", ""},
                {"JSON without dimensions", "{\"narrative\":\"I feel hurt.\"}"},
                {"truncated JSON", "{\"narrative\":\"I feel hurt.\",\"dimensions\":{\"relevance\":0.9,\"conduciveness\":-0.7"},
                {"numbers as strings", "{\"narrative\":\"x\",\"dimensions\":{\"relevance\":\"0.9\",\"conduciveness\":\"-0.7\",\"controllability\":\"0.5\"}}"},
                {"out of range", "{\"narrative\":\"x\",\"dimensions\":{\"relevance\":-0.5,\"conduciveness\":-3.0,\"controllability\":1.7,\"novelty\":2.0,\"urgency\":-1.0,\"internal-standards\":1.0,\"external-standards\":0.2,\"self-agency\":0.0,\"other-agency\":1.0}}"},
                {"0-10 scale", "{\"narrative\":\"x\",\"dimensions\":{\"relevance\":8,\"conduciveness\":-6,\"controllability\":5,\"novelty\":4,\"urgency\":3,\"internal-standards\":9,\"external-standards\":2,\"self-agency\":1,\"other-agency\":9}}"},
                {"fenced JSON with trailing prose", "```json\n{\"narrative\":\"I feel hurt.\",\"dimensions\":{\"relevance\":0.8,\"conduciveness\":-0.6,\"controllability\":0.6,\"novelty\":0.5,\"urgency\":0.4,\"internal-standards\":1.0,\"external-standards\":0.3,\"self-agency\":0.1,\"other-agency\":0.9}}\n```\nThat is my appraisal."},
                {"two JSON objects", "{\"narrative\":\"a\"}\n{\"dimensions\":{\"relevance\":0.8}}"},
        };
        var sb = new StringBuilder("Q1 malformed replies (no model call; NEUTRAL; observation = insult)\n");
        sb.append("case | tick error | fresh result | n emotions | emotions | dims kept | mood P | mood A\n");
        var rows = new ArrayList<Map<String, Object>>();
        for (var c : cases) {
            var row = runOne(Profiles.NEUTRAL, OBS[0], (s, u) -> c[1], false, "malformed", c[0]);
            var b = row;
            sb.append(c[0]).append(" | ").append(b.get("tickError")).append(" | ")
              .append(!"".equals(b.get("finalEmotions")) || (double) b.get("finalPeak") > 0 ? "yes" : "no/empty")
              .append(" | ").append(((String) b.get("finalEmotions")).isEmpty() ? 0 : ((String) b.get("finalEmotions")).split(" ").length / 2)
              .append(" | ").append(b.get("finalEmotions")).append(" | ").append(b.get("dims"))
              .append(" | ").append(f((double) b.get("P"))).append(" | ").append(f((double) b.get("A"))).append('\n');
            rows.add(row);
        }
        Report.println(sb);
        writeJson("q1-malformed.json", rows);
    }

    @Test
    @Order(2)
    void probe() {
        var jobs = jobs();
        // Phase A: build every first-tick prompt without calling the model (the prompt is fixed before the call).
        var requests = new ArrayList<String[]>();
        for (var j : jobs) {
            String salt = j.salt();
            runOne(j.profile(), j.obs(), (s, u) -> {requests.add(new String[]{s, u, salt}); return null;},
                   j.hide(), j.condition(), salt);
        }
        var rm = RealModel.shared();
        long uncached = requests.stream().filter(r -> !rm.isCached(r[0], r[1], r[2])).count();
        Report.println("probe: " + jobs.size() + " jobs, " + requests.size() + " prompts, " + uncached
                       + " uncached; budget used before " + rm.budgetUsed());
        if (Boolean.getBoolean("realmodel.dryrun")) {
            // Only show what would be sent.
            var dump = new ArrayList<Map<String, String>>();
            for (var r : requests) {dump.add(Map.of("salt", r[2], "user", r[1], "systemChars", "" + r[0].length()));}
            writeJson("dryrun-prompts.json", dump);
            return;
        }
        // Phase B: fetch the uncached ones in parallel.
        // Budget policy after the first two runs (see the report): new calls only for the hostile-labile
        // profile's first present trial; any other uncached job is left out of phase C.
        var allowed = new ArrayList<String[]>();
        var skipped = new java.util.HashSet<String>();
        for (int i = 0; i < jobs.size(); i++) {
            var j = jobs.get(i);
            var r = requests.get(i);
            boolean cached = rm.isCached(r[0], r[1], r[2]);
            boolean allowNew = j.profile() == Profiles.HOSTILE_LABILE && j.condition().equals("present")
                               && j.salt().equals("t1");
            if (cached || allowNew) {allowed.add(r);} else {skipped.add(i + "");}
        }
        Report.println("probe: " + allowed.stream().filter(r -> !rm.isCached(r[0], r[1], r[2])).count()
                       + " new calls allowed; " + skipped.size() + " uncached jobs left out");
        if (Boolean.getBoolean("realmodel.countonly")) {return;}
        prefetch(allowed);
        // Phase C: run every job against the (now cached) real model, and the scripted model once per profile.
        var rows = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < jobs.size(); i++) {
            if (skipped.contains(i + "")) {continue;}
            var j = jobs.get(i);
            rows.add(runOne(j.profile(), j.obs(), Hybrid.real(j.salt()), j.hide(), j.condition(), j.salt()));
        }
        for (var profile : Profiles.values()) {
            for (var o : OBS) {rows.add(runOne(profile, o, null, false, "scripted", ""));}
        }
        writeJson("q2-q5-probe.json", rows);
        Report.println("probe done: cached hits " + rm.cachedHits() + ", uncached this run " + rm.uncachedThisRun()
                       + ", budget used " + rm.budgetUsed() + (rm.budgetError() != null ? " ERROR " + rm.budgetError() : ""));
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
