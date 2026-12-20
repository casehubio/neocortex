package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.ReactivityGain;
import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognition.longitudinal.Situations;
import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.cognitive.tck.RealModel;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BiFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.RealModelSupport.*;

/**
 * Second real-model run: where personality and relationship should act. Three controlled experiments on the
 * real {@code LlmAppraisalStrategy} (its prompt, parser and everything downstream unchanged) with one test-scope
 * edit of the user message ({@link PromptFilter}) between the strategy and the model. Report:
 * {@code docs/research/2026-11-29-where-personality-and-relationship-act.md}.
 *
 * <ul>
 *   <li>Q1 ({@code q1*}): 4 profiles × 8 observations × personality text IN (disposition, traits and appraisal
 *       biases as built) / OUT (those three blocks removed) × 5 trials, first tick. The reactivity gain is
 *       applied off-line to the strategy's own result ({@link ReactivityGain#apply}), so ON/OFF costs no call.
 *       {@code q1AnxiousNoMood}: anxious-cautious, OUT and the mood line also removed, 3 trials.</li>
 *   <li>Q2 ({@code q2Relationship}): NEUTRAL, 4 acts by sam × 5 relationship blocks (pipeline's post-betrayal
 *       block "Role: threat, Trust −0.32"; the same numbers without the role line; a graded description; a
 *       trusted ally block; none) × 5 trials.</li>
 *   <li>Q3 ({@code q3Run1..3}): NEUTRAL, partner mara, 8 identical insults one a minute, 30 quiet minutes,
 *       the insult once more; full prompt / mood line removed / relationship block removed / both; one
 *       sequential run per method and condition.</li>
 * </ul>
 *
 * <p>First-tick jobs: phase A builds each prompt without calling the model; phase B fetches the uncached
 * ones in parallel; phase C re-runs every job on the cache with any further call (coping re-appraisal)
 * answered with nothing, so no call is spent outside the planned ones. Skipped unless {@code -Drealmodel=true}:
 * <pre>
 * mvn -o -q --batch-mode test -pl cognition-longitudinal -Dsurefire.rerunFailingTestsCount=0 \
 *     -Dtest=WhereItActsTest#q1Neutral -Drealmodel=true -Drealmodel.dir=... -Drealmodel.budget=600
 * </pre>
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
class WhereItActsTest {

    // ------------------------------------------------------------------ observations

    /** label, text. Negative, positive and ambiguous. */
    static final String[][] Q1_OBS = {
            {"insult", Situations.T_AVERSIVE},
            {"attack", Situations.T_OVERWHELM},
            {"betrayal", "Sam, your close friend, betrayed you and lied about you to the group"},
            {"interruption", "Sam interrupted you in the middle of your sentence"},
            {"praise", Situations.T_MILD_POS},
            {"good news", "You got the job you applied for"},
            {"ambiguous remark", "Sam looked at your outfit and said 'interesting choice'"},
            {"disliked compliment", "Mara, whom you dislike, complimented your work"},
    };
    static final int Q1_TRIALS = 5;

    static final String[] PERSONALITY_BLOCKS = {"Disposition:", "Personality traits:", "Appraisal biases:"};
    static final String MOOD_HEADER = "Current mood";
    static final String REL_HEADER = "Relationship with";

    static final PromptFilter IN = PromptFilter.canonical("in");
    static final PromptFilter OUT = PromptFilter.canonical("out").removing(PERSONALITY_BLOCKS);
    static final PromptFilter OUT_NO_MOOD = PromptFilter.canonical("out-nomood").removing(PERSONALITY_BLOCKS)
                                                        .removing(MOOD_HEADER);

    // ------------------------------------------------------------------ helpers

    static List<Map<String, Object>> emotionList(AppraisalResult r) {
        var l = new ArrayList<Map<String, Object>>();
        if (r == null) {return l;}
        for (CognitiveEmotion e : r.emotions()) {
            var m = new LinkedHashMap<String, Object>();
            m.put("type", e.type().name());
            m.put("i", e.intensity());
            l.add(m);
        }
        return l;
    }

    /** Only cached calls are answered; anything else (coping re-appraisal) gets nothing. */
    static BiFunction<String, String, String> cacheOnly(String salt, int[] blocked) {
        var rm = RealModel.shared();
        return (s, u) -> {
            if (rm.isCached(s, u, salt)) {return rm.call(s, u, salt);}
            synchronized (blocked) {blocked[0]++;}
            return null;
        };
    }

    record Job(String experiment, Profiles profile, String obsLabel, String obsText, PromptFilter filter, String salt) {}

    /** One first tick; the row records the strategy's own result, the gain applied once, and what was sent. */
    static Map<String, Object> firstTick(Job j, BiFunction<String, String, String> appraiser, List<PromptFilter.Sent> sent) {
        var b = pipeline(j.profile(), Map.of(), j.filter().around(appraiser, sent, j.salt()));
        var tap = Hybrid.tap(b.p().appraisal(), false);
        var row = new LinkedHashMap<String, Object>();
        row.put("experiment", j.experiment());
        row.put("profile", j.profile().name());
        row.put("obs", j.obsLabel());
        row.put("condition", j.filter().name());
        row.put("salt", j.salt());
        String error = null;
        try {
            b.p().step(AGENT, Duration.ofMinutes(1), j.obsText(), null);
        } catch (RuntimeException e) {
            error = e.toString();
        }
        row.put("tickError", error);
        var raw = tap.entries.isEmpty() ? null : tap.entries.get(0).raw();
        var w = b.p().defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT).appraisalWeights();
        row.put("gainNeg", w.negativeReactivity());
        row.put("gainPos", w.positiveReactivity());
        row.put("dims", dimsOf(raw));
        row.put("raw", emotionList(raw));
        row.put("gained", emotionList(raw != null ? ReactivityGain.apply(raw, w) : null));
        row.put("narrative", raw != null ? raw.narrative() : null);
        if (!b.exchanges().isEmpty()) {
            row.put("sentUser", b.exchanges().get(0).user());
            row.put("reply", b.exchanges().get(0).reply());
        }
        row.put("appraisalCallsOnTick", b.exchanges().size());
        return row;
    }

    /** Phases A (build prompts), B (fetch uncached in parallel), C (run on the cache). */
    static List<Map<String, Object>> runFirstTicks(String name, List<Job> jobs) {
        var rm = RealModel.shared();
        var sent = Collections.synchronizedList(new ArrayList<PromptFilter.Sent>());
        for (var j : jobs) {
            int before = sent.size();
            firstTick(j, (s, u) -> null, sent);
            if (sent.size() != before + 1) {throw new IllegalStateException("expected one appraisal call for " + j);}
        }
        var requests = new ArrayList<String[]>();
        for (var s : sent) {requests.add(new String[]{s.system(), s.user(), s.salt()});}
        long uncached = requests.stream().filter(r -> !rm.isCached(r[0], r[1], r[2])).count();
        Report.println(name + ": " + jobs.size() + " jobs, " + uncached + " uncached; budget used before " + rm.budgetUsed());
        if (Boolean.getBoolean("realmodel.countonly")) {
            var dump = new ArrayList<Map<String, Object>>();
            for (var s : sent) {dump.add(Map.of("salt", s.salt(), "user", s.user(), "edits", s.edits()));}
            writeJson(name + "-prompts.json", dump);
            return List.of();
        }
        prefetch(requests);
        int[] blocked = {0};
        var rows = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < jobs.size(); i++) {
            var j = jobs.get(i);
            var row = firstTick(j, cacheOnly(j.salt(), blocked), null);
            row.put("edits", sent.get(i).edits());
            rows.add(row);
        }
        writeJson(name + ".json", rows);
        Report.println(name + " done: uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed()
                       + ", follow-up calls answered with nothing " + blocked[0]);
        return rows;
    }

    static List<Job> q1Jobs(Profiles p) {
        var jobs = new ArrayList<Job>();
        for (var o : Q1_OBS) {
            for (var f : new PromptFilter[]{IN, OUT}) {
                for (int t = 1; t <= Q1_TRIALS; t++) {jobs.add(new Job("q1", p, o[0], o[1], f, "t" + t));}
            }
        }
        return jobs;
    }

    @Test void q1Neutral() {runFirstTicks("q1-NEUTRAL", q1Jobs(Profiles.NEUTRAL));}

    @Test void q1Anxious() {runFirstTicks("q1-ANXIOUS_CAUTIOUS", q1Jobs(Profiles.ANXIOUS_CAUTIOUS));}

    @Test void q1Bold() {runFirstTicks("q1-BOLD_CALM", q1Jobs(Profiles.BOLD_CALM));}

    @Test void q1Hostile() {runFirstTicks("q1-HOSTILE_LABILE", q1Jobs(Profiles.HOSTILE_LABILE));}

    @Test
    void q1AnxiousNoMood() {
        var jobs = new ArrayList<Job>();
        for (var o : Q1_OBS) {
            for (int t = 1; t <= 3; t++) {jobs.add(new Job("q1", Profiles.ANXIOUS_CAUTIOUS, o[0], o[1], OUT_NO_MOOD, "t" + t));}
        }
        runFirstTicks("q1-ANXIOUS_CAUTIOUS-nomood", jobs);
    }

    /**
     * The recommendation as a prompt: personality text kept (disposition, traits), the "Appraisal biases"
     * instructions removed, and the two system-prompt sentences that invite personality to scale intensity
     * reworded to direction only. 3 profiles × 4 observations × 3 trials.
     */
    static final PromptFilter DIRECTION = PromptFilter.canonical("direction").removing("Appraisal biases:")
            .systemReplacing("Let disposition colour intensity and direction, not override the drives.",
                             "Let disposition colour how the situation is appraised (what seems threatening, "
                             + "controllable, blameworthy or urgent), not how strongly it is felt, and not override the drives.")
            .systemReplacing("Let these shape the felt quality of the emotion, not just its intensity.",
                             "Let these shape how the situation is appraised, not how strongly the emotion is felt.");

    @Test
    void q1Direction() {
        var jobs = new ArrayList<Job>();
        for (var p : new Profiles[]{Profiles.ANXIOUS_CAUTIOUS, Profiles.BOLD_CALM, Profiles.HOSTILE_LABILE}) {
            for (var o : Q1_OBS) {
                if (!List.of("insult", "betrayal", "interruption", "ambiguous remark").contains(o[0])) {continue;}
                for (int t = 1; t <= 3; t++) {jobs.add(new Job("q1", p, o[0], o[1], DIRECTION, "t" + t));}
            }
        }
        runFirstTicks("q1-direction", jobs);
    }

    // ------------------------------------------------------------------ Q2

    static final String[][] Q2_ACTS = {
            {"repair gesture", Situations.T_REPAIR},
            {"neutral remark", "Sam said the meeting starts at ten"},
            {"ambiguous remark", "Sam looked at your outfit and said 'interesting choice'"},
            {"mild slight", Situations.T_MILD_NEG},
    };

    /** Exactly as the pipeline printed it at the first repair exchange after the betrayal (first run, S10 real). */
    static final String REL_THREAT = "Relationship with sam:\n- Role: threat\n- Trust: -0.32\n- Intimacy: 0.00\n- Utility: 0.00";
    static final String REL_NUMBERS = "Relationship with sam:\n- Trust: -0.32\n- Intimacy: 0.00\n- Utility: 0.00";
    /** Graded description of the same state (trust 0.34 on [0,1] after 0.645 before; wariness 0.48). Wording is a design choice of this test. */
    static final String REL_GRADED = "Relationship with sam:\n- You trusted sam fairly well until sam betrayed you recently; "
                                     + "your trust is now low and has not come back, and you are wary of sam\n"
                                     + "- Trust: -0.32\n- Intimacy: 0.00\n- Utility: 0.00";
    /** The pipeline's format for someone it has come to trust (stranger → ally at signed trust ≥ 0.5). */
    static final String REL_ALLY = "Relationship with sam:\n- Role: ally\n- Trust: 0.72\n- Intimacy: 0.00\n- Utility: 0.00";

    static PromptFilter withRel(String name, String block) {
        return PromptFilter.canonical(name).settingBlock(REL_HEADER, block, "Personality traits:");
    }

    @Test
    void q2Relationship() {
        var filters = new PromptFilter[]{
                withRel("threat", REL_THREAT), withRel("numbers-only", REL_NUMBERS), withRel("graded", REL_GRADED),
                withRel("ally", REL_ALLY), PromptFilter.canonical("none").removing(REL_HEADER)};
        var jobs = new ArrayList<Job>();
        for (var a : Q2_ACTS) {
            for (var f : filters) {
                for (int t = 1; t <= 5; t++) {jobs.add(new Job("q2", Profiles.NEUTRAL, a[0], a[1], f, "t" + t));}
            }
        }
        runFirstTicks("q2-relationship", jobs);
        writeJson("q2-trust-mechanics.json", trustMechanics());
    }

    /**
     * The coded trust update (RelationalTrust) replayed over the first run's S10 exchange sizes, and the
     * discount it applies to a repair act's trust gain: Δ = FORMATION_GAIN × rate × m × (1 − wariness) × (1 − trust).
     */
    static Map<String, Object> trustMechanics() {
        double rate = 0.7; // NEUTRAL profile's derived trust formation rate (0.5336 = 0.5 + 0.16·rate·0.6·0.5 in S10)
        var p = io.casehub.neocortex.cognition.longitudinal.Scenarios.pipeline(Profiles.NEUTRAL, null);
        var sc = p.defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT).socialCognition();
        if (sc != null) {rate = sc.trustFormationRate();}
        double[][] seq = {{+1, .6}, {+1, .6}, {+1, .55}, {+1, .6}, {+1, .6}, {-1, .6}, {-1, .3}, {-1, .3}, {+1, .35}};
        var t = RelationalTrust.prior();
        var at = Instant.parse("2026-01-01T00:00:00Z");
        var trace = new ArrayList<Map<String, Object>>();
        for (var s : seq) {
            t = t.after(s[0] > 0 ? QualitySignal.POSITIVE : QualitySignal.NEGATIVE, s[1], rate, ConflictInterpretation.NEUTRAL, at);
            trace.add(Map.of("q", s[0], "m", s[1], "trust", t.value(), "wariness", t.wariness()));
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("trustFormationRate", rate);
        out.put("trace", trace);
        out.put("trustAtRepair", t.value());
        out.put("warinessAtRepair", t.wariness());
        // a stranger at the same trust with no wariness, for the size of the wariness discount alone
        for (double m : new double[]{0.3, 0.45, 0.6}) {
            var after = t.after(QualitySignal.POSITIVE, m, rate, ConflictInterpretation.NEUTRAL, at);
            var noWary = new RelationalTrust(t.value(), 0.0, t.events(), null, null)
                    .after(QualitySignal.POSITIVE, m, rate, ConflictInterpretation.NEUTRAL, at);
            out.put("gain_m" + m, after.value() - t.value());
            out.put("gainNoWariness_m" + m, noWary.value() - t.value());
        }
        return out;
    }

    // ------------------------------------------------------------------ Q3

    static final PromptFilter[] Q3_FILTERS = {
            PromptFilter.canonical("full"),
            PromptFilter.canonical("no-mood").removing(MOOD_HEADER),
            PromptFilter.canonical("no-relationship").removing(REL_HEADER),
            PromptFilter.canonical("no-mood-no-relationship").removing(MOOD_HEADER, REL_HEADER)};

    record Ev(String text, Duration advance) {}

    static List<Ev> repetition() {
        var ev = new ArrayList<Ev>();
        var min = Duration.ofMinutes(1);
        for (int i = 0; i < 8; i++) {ev.add(new Ev(Situations.T_AVERSIVE, min));}
        ev.add(new Ev(null, Duration.ofMinutes(30)));
        ev.add(new Ev(Situations.T_AVERSIVE, min));
        return ev;
    }

    static List<Map<String, Object>> arc(PromptFilter f, String salt) {
        var sent = Collections.synchronizedList(new ArrayList<PromptFilter.Sent>());
        var b = pipeline(Profiles.NEUTRAL, Map.of(), f.around(Hybrid.real(salt), sent, salt));
        var p = b.p();
        var tap = Hybrid.tap(p.appraisal(), false);
        var rows = new ArrayList<Map<String, Object>>();
        int rep = 0;
        for (var e : repetition()) {
            int tapBefore = tap.entries.size();
            int sentBefore = sent.size();
            p.step(AGENT, e.advance(), e.text(), e.text() != null ? "mara" : null);
            if (e.text() == null) {continue;}
            rep++;
            var row = p.snapshot(AGENT, "mara");
            row.put("condition", f.name());
            row.put("salt", salt);
            row.put("rep", rep);
            var raw = tap.entries.size() > tapBefore ? tap.entries.get(tapBefore).raw() : null;
            row.put("dims", dimsOf(raw));
            row.put("raw", emotionList(raw));
            var fresh = p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            row.put("felt", emotionList(fresh));
            row.put("feltPeak", fresh != null ? peak(fresh.emotions()) : 0.0);
            row.put("rawPeak", raw != null ? peak(raw.emotions()) : 0.0);
            row.put("callsThisStep", sent.size() - sentBefore);
            if (sent.size() > sentBefore) {
                row.put("sentUser", sent.get(sentBefore).user());
                row.put("edits", sent.get(sentBefore).edits());
            }
            rows.add(row);
        }
        return rows;
    }

    static void q3(String salt) {
        var rm = RealModel.shared();
        Report.println("q3 " + salt + ": budget used before " + rm.budgetUsed());
        var pool = Executors.newFixedThreadPool(Q3_FILTERS.length);
        try {
            var fs = new ArrayList<Future<List<Map<String, Object>>>>();
            for (var f : Q3_FILTERS) {fs.add(pool.submit(() -> arc(f, salt)));}
            var all = new ArrayList<Map<String, Object>>();
            for (var fu : fs) {
                try {
                    all.addAll(fu.get());
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
            writeJson("q3-repetition-" + salt + ".json", all);
        } finally {
            pool.shutdown();
        }
        Report.println("q3 " + salt + " done: uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
    }

    /** The drives block of the first insult's prompt (NEUTRAL, canonical form), held fixed for every repetition. */
    static final String FIRST_TICK_DRIVES = "Drives:\n- affiliation: 0.26\n- autonomy: 0.02\n- competence: 0.02\n- curiosity: 0.02";

    /** One run with mood and relationship removed and the drives held at their first-tick values. */
    @Test
    void q3FrozenDrives() {
        var f = PromptFilter.canonical("no-mood-no-relationship-frozen-drives").removing(MOOD_HEADER, REL_HEADER)
                            .settingBlock("Drives:", FIRST_TICK_DRIVES, null);
        writeJson("q3-repetition-frozen-r1.json", arc(f, "r1"));
    }

    @Test void q3Run1() {q3("r1");}

    @Test void q3Run2() {q3("r2");}

    @Test void q3Run3() {q3("r3");}
}
