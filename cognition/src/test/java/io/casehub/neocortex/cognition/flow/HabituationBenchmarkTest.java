package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.appraisal.AppraisalContext;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.HabituationState;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.journal.CognitiveEntry.SignalHop;
import io.casehub.neocortex.cognition.regulation.RegulationContext;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static io.casehub.neocortex.cognition.flow.FlowHost.NEU;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * The habituation benchmark in the scripted pipeline: the same event presented ten times, ten seconds apart, to a
 * neutral agent, with the felt intensity read from the signal trace after every presentation. Protocol:
 * {@code docs/research/2026-12-13-habituation-experiment-protocol.md}, section 8 (predictions S1 and S2) and
 * section 13 (closed-form results R1).
 *
 * <p>The appraisal step is the real one inside the real pipeline (the flow harness's host on both assembly
 * paths); only the appraisal strategy is scripted: on every presentation it returns the same single emotion at the
 * same intensity. No model is called. The <b>rating</b> of a presentation is the felt intensity × 30
 * ({@code appraisal.felt}); the <b>slope</b> is the least-squares slope of the ratings over presentations 1..N.
 *
 * <p><b>Stage 1 (this file as first written, 2026-12-13): the current law.</b> These tests characterise the law
 * the code has today, {@code remaining = (1 − rate × (1 − intensity))^repetitions}. They do not compare the model
 * with people; the published human slopes are kept beside each condition for the stage that does.
 *
 * <p>Measured on 2026-12-13: S1 holds on both assembly paths. S2 holds for the negative conditions and does not
 * hold for the positive ones; see {@link #KNOWN}.
 *
 * <p>With {@code -Dhabituation.report=<file>} the measured numbers are written there as Markdown.
 */
class HabituationBenchmarkTest {

    /** Presentations per run and the time between them: protocol LA3 (ten presentations, ten seconds apart). */
    static final int N = 10;
    static final Duration GAP = Duration.ofSeconds(10);
    /** Top of the rating scale: protocol LA2 (rating on the 0–30 scale / 30 = intensity). */
    static final double SCALE = 30.0;
    /** The rate a neutral profile derives; asserted from the trace on every presentation. */
    static final double NEUTRAL_RATE = 0.2;
    /** Protocol S1 and S2: slopes agree to within 0.01 rating points per presentation. */
    static final double SLOPE_TOLERANCE = 0.01;
    static final double EPS = 1e-9;

    /** The identical narrative text of every presentation (a statement: not a request, not a repair). */
    static final String KEY = "picture";
    static final String TEXT = "The same photograph is on the screen again";
    static final String PARTNER = "sam";

    /**
     * One published condition (Yartsev, John &amp; Ayduk 2026; protocol section 4, B1–B4): mean first rating, human
     * slope and its t. {@code currentLawSlope} is the closed-form slope of the current law at rate 0.2 (protocol
     * section 13, table R1) — the value S1 expects of the pipeline.
     */
    record Condition(String name, EmotionType type, double firstRating, double humanSlope, double t, double currentLawSlope) {
        double intensity() {return firstRating / SCALE;}
        double bandLow() {return humanSlope - 2 * Math.abs(humanSlope) / t;}
        double bandHigh() {return humanSlope + 2 * Math.abs(humanSlope) / t;}
    }

    static final List<Condition> CONDITIONS = List.of(
            new Condition("Study 1 negative", EmotionType.DISTRESS, 24.8, -0.45, 5.84, -0.746),
            new Condition("Study 1 positive", EmotionType.JOY, 19.98, -0.63, 7.43, -1.021),
            new Condition("Study 2 negative", EmotionType.DISTRESS, 18.42, -0.25, 5.11, -1.045),
            new Condition("Study 2 positive", EmotionType.JOY, 10.21, -0.37, 7.19, -0.801));

    /**
     * The check vector of the S2 script: the one check that says nobody caused the event. Interaction dynamics reads
     * an appraisal with no other-agency check as fully caused by the partner, which makes any unpleasant event from
     * a partner a provoking act; S2 is about an act that is not provoking.
     */
    static final Map<String, Double> NOBODY_CAUSED_IT = Map.of(SecDimensions.OTHER_AGENCY, 0.0);

    /** How the host records the agent's side of the exchange after each presentation that came from a partner. */
    enum Reply {
        /** The host ticks and records nothing. */
        NONE,
        /** The agent's reply differs every time ({@link #VARIED_REPLIES}). */
        VARIED,
        /** {@link FlowHost#step}: the same reply every time ("I hear you."). */
        CANNED
    }

    /** Replies with no wording in common, so that the agent is not also repeating itself. */
    static final List<String> VARIED_REPLIES = List.of(
            "Noted.", "That one again, fine.", "I see what you mean now.", "Thanks for showing me.",
            "Give me a moment with this.", "All right, carry on.", "Understood, go ahead.",
            "Yes, I have looked closely.", "Okay, next whenever ready.", "Seen it; nothing to add.");

    /** Interest and joy lost at full boredom ({@code InteractionModulation.BOREDOM_DAMPING}, not visible from here). */
    static final double BOREDOM_DAMPING = 0.5;

    /**
     * Predictions that do not hold, left for the owner to decide, by the emotion scripted. A known case is checked
     * to depart in exactly the way described and is then reported as skipped with its numbers; one that holds
     * fails, so the entry is removed once the behaviour changes. Nothing was changed to make it hold (protocol
     * section 12: no change to the law until the other stage that alters the felt emotion is understood).
     */
    static final Map<EmotionType, String> KNOWN = Map.of(EmotionType.JOY,
            "S2 does not hold for JOY: when the same event comes from an interaction partner, the agent's boredom "
            + "(the monotony of the partner's repeated turn, InteractionDynamics.commit) damps JOY at "
            + "appraisal.interaction-amplify by 1 - 0.5 x boredom from the third presentation on, on top of habituation");

    // ------------------------------------------------------------------ the scripted appraisal

    /** Returns the same single emotion at the same intensity, with the same check vector, on every call. */
    static final class Script implements AppraisalStrategy {
        final EmotionType type;
        final double intensity;
        final Map<String, Double> checks;
        final AtomicInteger calls = new AtomicInteger();
        volatile Clock clock;

        Script(EmotionType type, double intensity, Map<String, Double> checks) {
            this.type = type;
            this.intensity = intensity;
            this.checks = checks;
        }

        @Override
        public AppraisalResult appraise(AppraisalContext context) {
            calls.incrementAndGet();
            var emotion = new CognitiveEmotion(type, intensity, context.agentId(), clock.instant(), EmotionSource.INTRINSIC,
                                               AlmaPadTable.project(type, intensity));
            return new AppraisalResult(List.of(emotion), List.of(), HabituationState.empty(), null, checks);
        }
    }

    // ------------------------------------------------------------------ one run

    /** What the trace recorded for one presentation: every appraisal hop's numbers, by hop name. */
    record Presentation(int number, Map<String, Map<String, Double>> hops) {

        double value(String hop, String key) {
            var h = hops.get(hop);
            Double v = h == null ? null : h.get(key);
            return v == null ? Double.NaN : v;
        }

        /** Emotions a hop recorded: type (with #n for a second of one type) to intensity. */
        Map<String, Double> emotions(String hop) {
            var out = new TreeMap<String, Double>();
            var h = hops.get(hop);
            if (h != null) {h.forEach((k, v) -> {if (k.startsWith("emotion.")) {out.put(k.substring(8), v);}});}
            return out;
        }
    }

    record Run(FlowHost.Path path, EmotionType type, double intensity, boolean interaction, Reply reply,
               Map<String, Double> checks, int appraisalCalls, List<Presentation> presentations) {

        double felt(int k) {return presentations.get(k).value("appraisal.felt", "emotion." + type.name());}

        double[] ratings() {
            double[] out = new double[presentations.size()];
            for (int k = 0; k < out.length; k++) {out[k] = SCALE * felt(k);}
            return out;
        }

        double slope() {return leastSquaresSlope(ratings());}
    }

    static Run run(FlowHost.Path path, EmotionType type, double intensity, Map<String, Double> checks,
                   boolean interaction, Reply reply, int n, Duration gap) {
        var script = new Script(type, intensity, checks);
        var config = interaction ? CognitionConfig.all()
                                 : CognitionConfig.all().without(CognitionConfig.Subsystem.INTERACTION_DYNAMICS);
        // A host bean displaces the production default appraisal strategy; everything else is the pipeline's own.
        var h = new FlowHost(path, config, false, host -> {
            script.clock = host.clock;
            host.beans.put(AppraisalStrategy.class, script);
        }, f -> {});
        String partner = interaction ? PARTNER : null;
        String observation = KEY + ": " + TEXT;
        for (int k = 0; k < n; k++) {
            if (partner == null || reply == Reply.CANNED) {
                h.step(NEU, gap, KEY, TEXT, partner);
                continue;
            }
            // FlowHost.step with the agent's side of the exchange left out or varied.
            h.clock.advance(gap);
            h.core.tick(NEU, TENANT, h.descriptors.get(NEU), (a, t) -> Set.of(partner), observation, partner,
                        new RegulationContext(null, List.of(partner), null));
            if (reply == Reply.VARIED) {
                h.core.recordInteraction(NEU, TENANT, partner, observation, VARIED_REPLIES.get(k % VARIED_REPLIES.size()));
                h.memory.store(MemoryInput.of(Subject.of("agent", NEU), ExperienceEvents.DOMAIN, TENANT, TEXT)
                                          .withAttributes(Map.of("event-type", "observation", "subject", partner)));
            }
        }
        // The appraisal hops of each tick, in the order recorded; a tick is delimited by its raw appraisal.
        var presentations = new ArrayList<Presentation>();
        Map<String, Map<String, Double>> current = null;
        for (var e : h.journal.entries()) {
            if (!(e instanceof SignalHop hop) || !hop.agentId().equals(NEU) || !hop.hop().startsWith("appraisal.")) {continue;}
            if (hop.hop().equals("appraisal.raw")) {
                current = new LinkedHashMap<>();
                presentations.add(new Presentation(presentations.size() + 1, current));
            }
            if (current != null) {current.put(hop.hop(), hop.values());}
        }
        return new Run(path, type, intensity, interaction, reply, checks, script.calls.get(), List.copyOf(presentations));
    }

    // ------------------------------------------------------------------ the closed form

    /** Earlier presentations that still count at presentation k+1 (k = 0..): {@code k × 0.5^(gap / 30 min)}. */
    static double closedFormRepetitions(int k, Duration gap) {
        return k * Math.pow(0.5, gap.toMillis() / (30.0 * 60_000.0));
    }

    /** The current law: {@code intensity × (1 − rate × (1 − intensity))^repetitions}. */
    static double currentLawFelt(double intensity, double repetitions, double rate) {
        return intensity * Math.pow(1.0 - rate * (1.0 - intensity), repetitions);
    }

    static double[] currentLawRatings(double intensity, int n, Duration gap) {
        double[] out = new double[n];
        for (int k = 0; k < n; k++) {out[k] = SCALE * currentLawFelt(intensity, closedFormRepetitions(k, gap), NEUTRAL_RATE);}
        return out;
    }

    static double leastSquaresSlope(double[] ys) {
        int n = ys.length;
        double mx = (n + 1) / 2.0, my = 0;
        for (double y : ys) {my += y / n;}
        double sxy = 0, sxx = 0;
        for (int k = 0; k < n; k++) {
            sxy += (k + 1 - mx) * (ys[k] - my);
            sxx += (k + 1 - mx) * (k + 1 - mx);
        }
        return sxy / sxx;
    }

    // ------------------------------------------------------------------ S1

    /**
     * S1: the pipeline's four slopes equal the closed-form slopes of the current law (protocol section 13, R1:
     * −0.746, −1.021, −1.045, −0.801) to within 0.01, and nothing but habituation changes the felt emotion.
     */
    @TestFactory
    Stream<DynamicTest> s1_currentLawSlopesEqualTheClosedForm() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var c : CONDITIONS) {
                tests.add(DynamicTest.dynamicTest("S1 " + path + " " + c.name(), () -> {
                    var run = run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE, N, GAP);
                    REPORT.s1.put(path + " | " + c.name(), new Measured(c, run, Double.NaN));
                    var problems = new ArrayList<String>();
                    structure(run, problems);
                    problems.addAll(afterHabituation(run));
                    closedForm(run, "appraisal.felt", problems);
                    if (Math.abs(run.slope() - c.currentLawSlope()) > SLOPE_TOLERANCE) {
                        problems.add("slope " + f4(run.slope()) + " is not within " + SLOPE_TOLERANCE + " of the closed form "
                                     + c.currentLawSlope());
                    }
                    if (!problems.isEmpty()) {fail("S1 " + c.name() + ": " + String.join("; ", problems) + "\n" + firstThree(run));}
                }));
            }
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ S2

    /**
     * S2: the same four runs with interaction dynamics on and the event coming from an interaction partner whose act
     * is not provoking; the slopes are within 0.01 of S1's. The agent's reply differs every time, so the agent does
     * not also repeat itself (which the dynamics count as monotony of its own).
     */
    @TestFactory
    Stream<DynamicTest> s2_slopesUnchangedWhenTheEventComesFromAPartnerWhoseActIsNotProvoking() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var c : CONDITIONS) {
                tests.add(DynamicTest.dynamicTest("S2 " + path + " " + c.name(), () -> {
                    var alone = run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE, N, GAP);
                    var run = run(path, c.type(), c.intensity(), NOBODY_CAUSED_IT, true, Reply.VARIED, N, GAP);
                    REPORT.s2.put(path + " | " + c.name(), new Measured(c, run, alone.slope()));
                    var problems = new ArrayList<String>();
                    structure(run, problems);
                    // Habituation itself is the closed form with or without the partner.
                    closedForm(run, "appraisal.habituation", problems);
                    for (var p : run.presentations()) {
                        var amplify = p.hops().getOrDefault("appraisal.interaction-amplify", Map.of());
                        if (!amplify.containsKey("provocation")) {
                            problems.add("presentation " + p.number() + ": interaction dynamics did not act on the tick");
                        } else if (amplify.get("provocation") != 0.0) {
                            problems.add("presentation " + p.number() + ": the act is provoking (" + amplify.get("provocation") + ")");
                        }
                    }
                    var departures = afterHabituation(run);
                    boolean slopeHolds = Math.abs(run.slope() - alone.slope()) <= SLOPE_TOLERANCE;
                    String slopes = "slope " + f4(run.slope()) + " against S1's " + f4(alone.slope());
                    String known = KNOWN.get(c.type());
                    if (known == null) {
                        if (!slopeHolds) {problems.add(slopes + ": not within " + SLOPE_TOLERANCE);}
                        problems.addAll(departures);
                        if (!problems.isEmpty()) {fail("S2 " + c.name() + ": " + String.join("; ", problems) + "\n" + firstThree(run));}
                        return;
                    }
                    // The known departure, and nothing else: felt = habituated x (1 - 0.5 x boredom) on every presentation.
                    String key = "emotion." + c.type().name();
                    for (var p : run.presentations()) {
                        double want = p.value("appraisal.habituation", key)
                                      * (1.0 - BOREDOM_DAMPING * p.value("appraisal.interaction-amplify", "boredom"));
                        if (!(Math.abs(p.value("appraisal.felt", key) - want) <= EPS)) {
                            problems.add("presentation " + p.number() + ": felt " + p.value("appraisal.felt", key)
                                         + " is not the habituated intensity damped by boredom, " + want);
                        }
                    }
                    if (!problems.isEmpty()) {fail("S2 " + c.name() + ": " + String.join("; ", problems) + "\n" + firstThree(run));}
                    if (slopeHolds && departures.isEmpty()) {
                        fail("S2 " + c.name() + ": listed as a known finding but holds (" + slopes + "); remove it from KNOWN");
                    }
                    org.junit.jupiter.api.Assumptions.abort("known finding: " + known + " | " + c.name() + " " + path + ": " + slopes
                                                            + "; " + departures.size() + " of " + N + " presentations differ");
                }));
            }
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ observations (printed, not asserted)

    /**
     * Other kinds of emotion and other scripts, run and reported without assertions: FEAR in place of DISTRESS and
     * LOVE in place of JOY (emotion only, and with the flow harness's recorded check vectors, under which the
     * prospect stage has something to settle), and the S2 runs under the other ways a host may record the agent's
     * side of the exchange.
     */
    @Test
    void observations_otherKindsOfEmotionAndOtherScripts() {
        var path = FlowHost.Path.FACTORY;
        // The check vectors FlowHost registers for an unpleasant and a pleasant act (recorded real-model means).
        var aversive = checks(0.60, -0.50, 0.40, 0.30, 0.40, 0.70, 0.20, 0.05, 0.90);
        var friendly = checks(0.55, 0.60, 0.45, 0.30, 0.10, 0.85, 0.90, 0.10, 0.85);
        for (var c : CONDITIONS) {
            boolean negative = c.type() == EmotionType.DISTRESS;
            var other = negative ? EmotionType.FEAR : EmotionType.LOVE;
            var vector = negative ? aversive : friendly;
            String v = negative ? "aversive checks" : "friendly checks";
            REPORT.observations.put(c.name() + " | " + c.type() + ", emotion only",
                                    run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE, N, GAP));
            REPORT.observations.put(c.name() + " | " + other + ", emotion only",
                                    run(path, other, c.intensity(), Map.of(), false, Reply.NONE, N, GAP));
            REPORT.observations.put(c.name() + " | " + c.type() + ", " + v,
                                    run(path, c.type(), c.intensity(), vector, false, Reply.NONE, N, GAP));
            REPORT.observations.put(c.name() + " | " + other + ", " + v,
                                    run(path, other, c.intensity(), vector, false, Reply.NONE, N, GAP));
            REPORT.observations.put(c.name() + " | " + other + ", from a partner, nobody caused it, reply " + Reply.VARIED,
                                    run(path, other, c.intensity(), NOBODY_CAUSED_IT, true, Reply.VARIED, N, GAP));
            for (var reply : Reply.values()) {
                REPORT.observations.put(c.name() + " | " + c.type() + ", from a partner, nobody caused it, reply " + reply,
                                        run(path, c.type(), c.intensity(), NOBODY_CAUSED_IT, true, reply, N, GAP));
            }
            REPORT.observations.put(c.name() + " | " + c.type() + ", from a partner, no check vector, reply " + Reply.VARIED,
                                    run(path, c.type(), c.intensity(), Map.of(), true, Reply.VARIED, N, GAP));
        }
    }

    static Map<String, Double> checks(double relevance, double conduciveness, double controllability, double novelty,
                                      double urgency, double internalStandards, double externalStandards,
                                      double selfAgency, double otherAgency) {
        var out = new TreeMap<String, Double>();
        out.put(SecDimensions.RELEVANCE, relevance);
        out.put(SecDimensions.CONDUCIVENESS, conduciveness);
        out.put(SecDimensions.CONTROLLABILITY, controllability);
        out.put(SecDimensions.NOVELTY, novelty);
        out.put(SecDimensions.URGENCY, urgency);
        out.put(SecDimensions.INTERNAL_STANDARDS, internalStandards);
        out.put(SecDimensions.EXTERNAL_STANDARDS, externalStandards);
        out.put(SecDimensions.SELF_AGENCY, selfAgency);
        out.put(SecDimensions.OTHER_AGENCY, otherAgency);
        return out;
    }

    // ------------------------------------------------------------------ checks

    /**
     * What must hold of any run for its slope to mean anything: one traced appraisal per presentation, every stage
     * traced, one emotion throughout, the neutral rate, every reaction gain exactly 1, and the repetitions the closed
     * form assumes. (The appraisal strategy itself may be called more often: coping re-appraises its reinterpretation
     * through the strategy directly, outside the appraisal step; the report gives the count.)
     */
    static void structure(Run run, List<String> problems) {
        if (run.presentations().size() != N) {problems.add(run.presentations().size() + " appraisals traced for " + N + " presentations");}
        String key = "emotion." + run.type().name();
        for (var p : run.presentations()) {
            int k = p.number() - 1;
            for (var stage : SignalTraceTest.APPRAISAL_STAGES) {
                if (!p.hops().containsKey(stage)) {problems.add("presentation " + p.number() + ": no " + stage + " hop"); continue;}
                var emotions = p.emotions(stage);
                if (!emotions.keySet().equals(Set.of(run.type().name()))) {
                    problems.add("presentation " + p.number() + " " + stage + ": emotions " + emotions + ", expected only " + run.type());
                }
            }
            if (p.value("appraisal.raw", key) != run.intensity()) {
                problems.add("presentation " + p.number() + ": raw " + p.value("appraisal.raw", key) + " is not the scripted " + run.intensity());
            }
            if (p.value("appraisal.habituation", "rate") != NEUTRAL_RATE) {
                problems.add("presentation " + p.number() + ": rate " + p.value("appraisal.habituation", "rate") + " is not " + NEUTRAL_RATE);
            }
            double reps = p.value("appraisal.habituation", "repetitions");
            if (!(Math.abs(reps - closedFormRepetitions(k, GAP)) <= EPS)) {
                problems.add("presentation " + p.number() + ": repetitions " + reps + ", closed form " + closedFormRepetitions(k, GAP));
            }
            var reactivity = p.hops().getOrDefault("appraisal.reactivity", Map.of());
            if (!reactivity.containsKey("gain.negative")) {problems.add("presentation " + p.number() + ": no reaction gain recorded");}
            reactivity.forEach((name, v) -> {
                if (name.startsWith("gain.") && v != 1.0) {problems.add("presentation " + p.number() + ": " + name + " = " + v);}
            });
        }
    }

    /** Presentations whose felt intensity is not the habituated one: a stage after habituation acted on the emotion. */
    static List<String> afterHabituation(Run run) {
        var out = new ArrayList<String>();
        String key = "emotion." + run.type().name();
        for (var p : run.presentations()) {
            double habituated = p.value("appraisal.habituation", key), felt = p.value("appraisal.felt", key);
            if (!(Math.abs(habituated - felt) <= EPS)) {
                out.add("presentation " + p.number() + ": felt " + felt + " is not the habituated " + habituated
                        + " (first stage that differs: " + firstStageOff(p, key, habituated, "appraisal.habituation") + ")");
            }
        }
        return out;
    }

    /** Every presentation's intensity at {@code hop} is the current law's, to 1e-9. */
    static void closedForm(Run run, String hop, List<String> problems) {
        String key = "emotion." + run.type().name();
        for (var p : run.presentations()) {
            double want = currentLawFelt(run.intensity(), closedFormRepetitions(p.number() - 1, GAP), NEUTRAL_RATE);
            double got = p.value(hop, key);
            if (!(Math.abs(got - want) <= EPS)) {
                problems.add("presentation " + p.number() + ": " + hop + " " + got + ", closed form " + want);
            }
        }
    }

    /** The first stage after {@code from} whose value for {@code key} is not {@code expected}. */
    static String firstStageOff(Presentation p, String key, double expected, String from) {
        var stages = SignalTraceTest.APPRAISAL_STAGES;
        for (var stage : stages.subList(stages.indexOf(from) + 1, stages.size())) {
            double v = p.value(stage, key);
            if (!(Math.abs(v - expected) <= EPS)) {return stage + " " + v;}
        }
        return "none";
    }

    /** Every appraisal hop of presentations 1–3 with its numbers (PAD projections left out), for a report. */
    static String firstThree(Run run) {
        var sb = new StringBuilder();
        for (var p : run.presentations().subList(0, Math.min(3, run.presentations().size()))) {
            sb.append("presentation ").append(p.number()).append('\n');
            p.hops().forEach((hop, values) -> {
                var shown = new TreeMap<String, Double>(values);
                shown.keySet().removeIf(k -> k.startsWith("pad."));
                sb.append("  ").append(hop).append(' ').append(shown).append('\n');
            });
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ the report

    record Measured(Condition condition, Run run, double s1Slope) {}

    static final class Report {
        final Map<String, Measured> s1 = new java.util.concurrent.ConcurrentSkipListMap<>();
        final Map<String, Measured> s2 = new java.util.concurrent.ConcurrentSkipListMap<>();
        final Map<String, Run> observations = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
    }

    static final Report REPORT = new Report();

    /** Prints the measured numbers and, with {@code -Dhabituation.report=<file>}, writes them there. */
    @AfterAll
    static void writeReport() throws java.io.IOException {
        var sb = new StringBuilder();
        sb.append("# Habituation benchmark in the scripted pipeline — stage 1 (current law)\n\n");
        sb.append("Written by `HabituationBenchmarkTest` from the run itself. ").append(N).append(" presentations, ")
          .append(GAP.toSeconds()).append(" s apart, agent `").append(NEU).append("` (every facet at the midpoint; rate ")
          .append(NEUTRAL_RATE).append(" and every reaction gain 1.0 asserted from the trace). Rating = felt intensity (`appraisal.felt`) x ")
          .append((int) SCALE).append(". Slope = least-squares slope of the ratings over presentations 1..").append(N).append(".\n\n");

        sb.append("## S1 — current law against the closed form\n\n");
        sb.append("Interaction dynamics off, no partner, the script returns the emotion and no check vector.\n\n");
        sb.append("| Path | Condition | Emotion | First rating | Pipeline slope | Closed form (R1) | Difference | Human slope | +-2 SE band | Strategy calls |\n|---|---|---|---|---|---|---|---|---|---|\n");
        REPORT.s1.forEach((name, m) -> {
            var c = m.condition();
            sb.append("| ").append(m.run().path()).append(" | ").append(c.name()).append(" | ").append(c.type()).append(" | ")
              .append(c.firstRating()).append(" | ").append(f4(m.run().slope())).append(" | ").append(c.currentLawSlope()).append(" | ")
              .append(f4(m.run().slope() - c.currentLawSlope())).append(" | ").append(c.humanSlope()).append(" | ")
              .append(f4(c.bandLow())).append(" .. ").append(f4(c.bandHigh())).append(" | ").append(m.run().appraisalCalls()).append(" |\n");
        });
        sb.append("\nStrategy calls above ").append(N).append(": coping re-appraises its reinterpretation through the appraisal strategy "
                  + "directly (`CopingMicroLoop.reEvaluate`), outside the appraisal step; ").append(N).append(" appraisals are traced in every run.\n\n");
        ratings(sb, REPORT.s1);

        sb.append("\n## S2 — the same from a partner whose act is not provoking\n\n");
        sb.append("Interaction dynamics on, partner `").append(PARTNER).append("`, the script also returns other-agency 0, the agent's reply differs every time.\n\n");
        sb.append("| Path | Condition | Emotion | Pipeline slope | S1 slope | Difference | Within ").append(SLOPE_TOLERANCE)
          .append(" | Provocation (max) | Impatience (max) | Boredom at presentation 1 / ").append(N).append(" |\n|---|---|---|---|---|---|---|---|---|---|\n");
        REPORT.s2.forEach((name, m) -> {
            var c = m.condition();
            var run = m.run();
            double impatience = 0;
            for (var p : run.presentations()) {impatience = Math.max(impatience, p.value("appraisal.interaction-shift", "impatience"));}
            sb.append("| ").append(run.path()).append(" | ").append(c.name()).append(" | ").append(c.type()).append(" | ")
              .append(f4(run.slope())).append(" | ").append(f4(m.s1Slope())).append(" | ").append(f4(run.slope() - m.s1Slope())).append(" | ")
              .append(Math.abs(run.slope() - m.s1Slope()) <= SLOPE_TOLERANCE ? "yes" : "**no**").append(" | ")
              .append(maxProvocation(run)).append(" | ").append(f4(impatience)).append(" | ").append(boredom(run)).append(" |\n");
        });
        sb.append('\n');
        ratings(sb, REPORT.s2);
        sb.append("\nWhere S2 departs (factory path): habituated intensity (`appraisal.habituation`), boredom and felt intensity "
                  + "(`appraisal.interaction-amplify`, `appraisal.felt`); felt = habituated x (1 - ").append(BOREDOM_DAMPING).append(" x boredom), asserted to 1e-9.\n\n");
        REPORT.s2.forEach((name, m) -> {
            var run = m.run();
            if (run.path() != FlowHost.Path.FACTORY || afterHabituation(run).isEmpty()) {return;}
            String key = "emotion." + run.type().name();
            sb.append("- ").append(m.condition().name()).append(" (").append(run.type()).append(")\n\n");
            sb.append("  | Presentation | Habituated | Boredom | Felt | Felt / habituated |\n  |---|---|---|---|---|\n");
            for (var p : run.presentations()) {
                double hab = p.value("appraisal.habituation", key), felt = p.value("appraisal.felt", key);
                sb.append("  | ").append(p.number()).append(" | ").append(f4(hab)).append(" | ")
                  .append(f4(p.value("appraisal.interaction-amplify", "boredom"))).append(" | ").append(f4(felt)).append(" | ")
                  .append(f4(felt / hab)).append(" |\n");
            }
            sb.append('\n');
        });

        sb.append("## Observations (not asserted; factory path)\n\n");
        sb.append("\"aversive checks\" and \"friendly checks\" are the check vectors the flow harness registers for an unpleasant and a pleasant act. "
                  + "\"no check vector\" from a partner: interaction dynamics reads an absent other-agency check as fully caused by the partner.\n\n");
        sb.append("| Condition | Script | Slope of the scripted emotion | Ratings 1..").append(N).append(" of the scripted emotion | Other emotions felt (presentation: type intensity) "
                  + "| Felt = habituated | Boredom 1 / ").append(N).append(" | Provocation (max) |\n|---|---|---|---|---|---|---|---|\n");
        REPORT.observations.forEach((name, run) -> {
            var others = new ArrayList<String>();
            for (var p : run.presentations()) {
                p.emotions("appraisal.felt").forEach((type, v) -> {
                    if (!type.equals(run.type().name())) {others.add(p.number() + ": " + type + " " + f4(v));}
                });
            }
            sb.append("| ").append(name).append(" | ").append(f4(run.slope())).append(" | ").append(join(run.ratings())).append(" | ")
              .append(others.isEmpty() ? "none" : String.join(", ", others)).append(" | ").append(afterHabituation(run).isEmpty() ? "yes" : "no").append(" | ")
              .append(run.interaction() ? boredom(run) + " | " + maxProvocation(run) : "- | -").append(" |\n");
        });

        sb.append("\n## Appraisal hops of presentations 1-3 (Study 1 runs)\n\n");
        REPORT.observations.forEach((name, run) -> {
            if (!name.startsWith(CONDITIONS.get(0).name()) && !name.startsWith(CONDITIONS.get(1).name())) {return;}
            if (name.contains("reply " + Reply.NONE) || name.contains("reply " + Reply.CANNED)) {return;}
            sb.append("### ").append(name).append("\n\n```\n").append(firstThree(run)).append("```\n\n");
        });

        System.out.println(sb);
        String file = System.getProperty("habituation.report");
        if (file != null && !file.isBlank()) {
            var path = java.nio.file.Path.of(file);
            if (path.getParent() != null) {java.nio.file.Files.createDirectories(path.getParent());}
            java.nio.file.Files.writeString(path, sb.toString());
        }
    }

    private static void ratings(StringBuilder sb, Map<String, Measured> rows) {
        sb.append("Ratings, presentations 1..").append(N).append(" (closed form of the current law beneath each):\n\n");
        rows.forEach((name, m) -> {
            sb.append("- ").append(name).append(": ").append(join(m.run().ratings())).append('\n');
            sb.append("  - closed form: ").append(join(currentLawRatings(m.condition().intensity(), N, GAP))).append('\n');
        });
    }

    private static double maxProvocation(Run run) {
        double provocation = 0;
        for (var p : run.presentations()) {provocation = Math.max(provocation, p.value("appraisal.interaction-amplify", "provocation"));}
        return provocation;
    }

    private static String boredom(Run run) {
        var ps = run.presentations();
        return f4(ps.get(0).value("appraisal.interaction-amplify", "boredom")) + " / "
               + f4(ps.get(ps.size() - 1).value("appraisal.interaction-amplify", "boredom"));
    }

    static String f4(double v) {return String.format(Locale.ROOT, "%.4f", v);}

    static String join(double[] xs) {
        var out = new ArrayList<String>();
        for (double x : xs) {out.add(String.format(Locale.ROOT, "%.3f", x));}
        return String.join(", ", out);
    }
}
