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
 * {@code docs/research/2026-12-13-habituation-experiment-protocol.md}, section 8 (predictions S1 to S5), section 13
 * (closed-form results R1 to R6) and section 14 (stage 1 of this test).
 *
 * <p>The appraisal step is the real one inside the real pipeline (the flow harness's host on both assembly
 * paths); only the appraisal strategy is scripted: on every presentation it returns the same single emotion at the
 * same intensity. No model is called. The <b>rating</b> of a presentation is the felt intensity × 30
 * ({@code appraisal.felt}); the <b>slope</b> is the least-squares slope of the ratings over presentations 1..N.
 *
 * <p><b>Stage 2 (2026-12-13): the law is a fixed share per repetition, one constant per valence</b>
 * ({@code HabituationResponse}). The tests compare the pipeline with the closed form of that law and with the
 * published human slopes (S3, B5, B8, B9), with the same event coming from a partner (S2), with a bold and a
 * conservative agent (S4) and with one presentation a minute (S5).
 *
 * <p><b>Stage 1 (this file as first written, 2026-12-13)</b> characterised the law the code had then,
 * {@code remaining = (1 − rate × (1 − intensity))^repetitions}. What it measured is kept in {@link Stage1Record}.
 *
 * <p>With {@code -Dhabituation.report=<file>} the measured numbers are written there as Markdown.
 */
class HabituationBenchmarkTest {

    /** Presentations per run and the time between them: protocol LA3 (ten presentations, ten seconds apart). */
    static final int N = 10;
    static final Duration GAP = Duration.ofSeconds(10);
    /** Top of the rating scale: protocol LA2 (rating on the 0–30 scale / 30 = intensity). */
    static final double SCALE = 30.0;
    /** The rate a neutral profile derives; asserted from the trace on every presentation of a neutral agent. */
    static final double NEUTRAL_RATE = 0.2;
    /**
     * The closed form's own copy of the law's two constants, so that the pipeline is compared with the protocol's
     * numbers and not with itself.
     *
     * <p><b>Provenance:</b> published finding — protocol section 13, R5 (Yartsev, John &amp; Ayduk 2026, full text
     * and supplement read 2026-12-13): share of the emotion lost per repetition at the neutral rate, negative 0.017
     * (studies: 0.0197, 0.0144), positive 0.04 (studies: 0.0366, 0.0432).
     */
    static final double NEGATIVE_SHARE = 0.017, POSITIVE_SHARE = 0.04;
    /** The scripted emotions whose pleasure is positive; the others scripted here (DISTRESS, FEAR) are negative. */
    static final Set<EmotionType> POSITIVE = Set.of(EmotionType.JOY, EmotionType.LOVE);
    /** Protocol S1 to S3: slopes agree to within 0.01 rating points per presentation. */
    static final double SLOPE_TOLERANCE = 0.01;
    static final double EPS = 1e-9;

    /** The identical narrative text of every presentation (a statement: not a request, not a repair). */
    static final String KEY = "picture";
    static final String TEXT = "The same photograph is on the screen again";
    static final String PARTNER = "sam";

    /**
     * One published condition (Yartsev, John &amp; Ayduk 2026; protocol section 4, B1–B4): mean first rating, human
     * slope and its t. {@code lawSlope} is the closed-form slope of the law at the two constants and rate 0.2
     * (protocol section 13, R5, to four decimals from the closed-form script) — the value S3 expects of the
     * pipeline. {@code oldLawSlope} is the closed-form slope of the replaced law (R1), kept as the record of S1.
     */
    record Condition(String name, EmotionType type, double firstRating, double humanSlope, double t, double lawSlope,
                     double oldLawSlope) {
        double intensity() {return firstRating / SCALE;}
        double bandLow() {return humanSlope - 2 * Math.abs(humanSlope) / t;}
        double bandHigh() {return humanSlope + 2 * Math.abs(humanSlope) / t;}
        boolean inBand(double slope) {return slope >= bandLow() && slope <= bandHigh();}
    }

    static final List<Condition> CONDITIONS = List.of(
            new Condition("Study 1 negative", EmotionType.DISTRESS, 24.8, -0.45, 5.84, -0.3925, -0.746),
            new Condition("Study 1 positive", EmotionType.JOY, 19.98, -0.63, 7.43, -0.6794, -1.021),
            new Condition("Study 2 negative", EmotionType.DISTRESS, 18.42, -0.25, 5.11, -0.2915, -1.045),
            new Condition("Study 2 positive", EmotionType.JOY, 10.21, -0.37, 7.19, -0.3472, -0.801));

    /**
     * What stage 1 of this test measured on 2026-12-13 under the replaced law
     * {@code remaining = (1 − rate × (1 − intensity))^repetitions}, rate 0.2, both assembly paths identical. A
     * record only: nothing reads these. Conditions in the order of {@link #CONDITIONS}.
     *
     * <p>S1 (no partner) held: the pipeline's slopes equalled the closed form of that law (R1: −0.746, −1.021,
     * −1.045, −0.801) to within 0.01, and felt equalled the closed form to 1e-9 on every presentation. S2 (the
     * same event from a partner whose act is not provoking, the agent's reply varied) held for DISTRESS and did
     * not hold for JOY, which boredom damps after habituation ({@link #KNOWN}); with the harness's canned reply
     * the JOY slopes were −1.4335 and −0.9014. FEAR equalled DISTRESS and LOVE equalled JOY exactly when the
     * script returned the emotion alone.
     */
    static final class Stage1Record {
        static final double[] S1_SLOPES = {-0.7464, -1.0211, -1.0445, -0.8008};
        static final double[][] S1_RATINGS = {
                {24.800, 23.944, 23.117, 22.318, 21.547, 20.803, 20.085, 19.391, 18.722, 18.075},
                {19.980, 18.650, 17.409, 16.250, 15.169, 14.159, 13.217, 12.337, 11.516, 10.750},
                {18.420, 17.003, 15.695, 14.488, 13.374, 12.345, 11.396, 10.519, 9.710, 8.963},
                {10.210, 8.868, 7.702, 6.689, 5.810, 5.046, 4.383, 3.807, 3.306, 2.872}};
        /** From a partner, other-agency 0, varied reply; boredom rose from 0 to 0.4602 by the tenth presentation. */
        static final double[] S2_SLOPES = {-0.7464, -1.3200, -1.0445, -0.8768};

        private Stage1Record() {}
    }

    /** The agent a run is about: its id in the harness, its risk position and the rate that position derives. */
    record Agent(String id, String risk, double rate) {}

    /** The harness's neutral agent: every facet at the midpoint, risk "measured". */
    static final Agent NEUTRAL = new Agent(NEU, "measured", 0.2);
    /** The neutral agent's descriptor with the risk position alone changed (the rates the derivation gives). */
    static final Agent BOLD = new Agent("neu-bold", "bold", 0.3);
    static final Agent CONSERVATIVE = new Agent("neu-conservative", "conservative", 0.1);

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
     * fails, so the entry is removed once the behaviour changes. Nothing was changed to make it hold: boredom
     * damping belongs to interaction dynamics and is not part of the habituation law (protocol section 14).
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

    record Run(FlowHost.Path path, Agent subject, EmotionType type, double intensity, boolean interaction, Reply reply,
               Map<String, Double> checks, int n, Duration gap, int appraisalCalls, List<Presentation> presentations) {

        double felt(int k) {return presentations.get(k).value("appraisal.felt", "emotion." + type.name());}

        double repetitions(int k) {return presentations.get(k).value("appraisal.habituation", "repetitions");}

        double[] ratings() {
            double[] out = new double[presentations.size()];
            for (int k = 0; k < out.length; k++) {out[k] = SCALE * felt(k);}
            return out;
        }

        double slope() {return leastSquaresSlope(ratings());}
    }

    /** The published design: the neutral agent, ten presentations, ten seconds apart. */
    static Run run(FlowHost.Path path, EmotionType type, double intensity, Map<String, Double> checks,
                   boolean interaction, Reply reply) {
        return run(path, NEUTRAL, type, intensity, checks, interaction, reply, N, GAP);
    }

    static Run run(FlowHost.Path path, Agent subject, EmotionType type, double intensity, Map<String, Double> checks,
                   boolean interaction, Reply reply, int n, Duration gap) {
        var script = new Script(type, intensity, checks);
        var config = interaction ? CognitionConfig.all()
                                 : CognitionConfig.all().without(CognitionConfig.Subsystem.INTERACTION_DYNAMICS);
        // A host bean displaces the production default appraisal strategy; everything else is the pipeline's own.
        var h = new FlowHost(path, config, false, host -> {
            script.clock = host.clock;
            host.beans.put(AppraisalStrategy.class, script);
        }, f -> {});
        String agent = subject.id();
        if (!h.descriptors.containsKey(agent)) {
            // The neutral agent's descriptor with another risk position; the pipeline derives the rate from it.
            h.descriptors.put(agent, FlowHost.descriptor(agent, "collaborative", "principled", subject.risk(),
                                                         "semi-autonomous", "compromising", FlowHost.neutralFacets()));
        }
        String partner = interaction ? PARTNER : null;
        String observation = KEY + ": " + TEXT;
        for (int k = 0; k < n; k++) {
            if (partner == null || reply == Reply.CANNED) {
                h.step(agent, gap, KEY, TEXT, partner);
                continue;
            }
            // FlowHost.step with the agent's side of the exchange left out or varied.
            h.clock.advance(gap);
            h.core.tick(agent, TENANT, h.descriptors.get(agent), (a, t) -> Set.of(partner), observation, partner,
                        new RegulationContext(null, List.of(partner), null));
            if (reply == Reply.VARIED) {
                h.core.recordInteraction(agent, TENANT, partner, observation, VARIED_REPLIES.get(k % VARIED_REPLIES.size()));
                h.memory.store(MemoryInput.of(Subject.of("agent", agent), ExperienceEvents.DOMAIN, TENANT, TEXT)
                                          .withAttributes(Map.of("event-type", "observation", "subject", partner)));
            }
        }
        // The appraisal hops of each tick, in the order recorded; a tick is delimited by its raw appraisal.
        var presentations = new ArrayList<Presentation>();
        Map<String, Map<String, Double>> current = null;
        for (var e : h.journal.entries()) {
            if (!(e instanceof SignalHop hop) || !hop.agentId().equals(agent) || !hop.hop().startsWith("appraisal.")) {continue;}
            if (hop.hop().equals("appraisal.raw")) {
                current = new LinkedHashMap<>();
                presentations.add(new Presentation(presentations.size() + 1, current));
            }
            if (current != null) {current.put(hop.hop(), hop.values());}
        }
        return new Run(path, subject, type, intensity, interaction, reply, checks, n, gap, script.calls.get(),
                       List.copyOf(presentations));
    }

    // ------------------------------------------------------------------ the closed form

    /** Earlier presentations that still count at presentation k+1 (k = 0..): {@code k × 0.5^(gap / 30 min)}. */
    static double closedFormRepetitions(int k, Duration gap) {
        return k * Math.pow(0.5, gap.toMillis() / (30.0 * 60_000.0));
    }

    /** Share of the emotion lost per repetition: the constant for its valence × rate / neutral rate. */
    static double share(EmotionType type, double rate) {
        return (POSITIVE.contains(type) ? POSITIVE_SHARE : NEGATIVE_SHARE) * rate / NEUTRAL_RATE;
    }

    /** The law: {@code intensity × (1 − share)^repetitions}. */
    static double lawFelt(EmotionType type, double intensity, double repetitions, double rate) {
        return intensity * Math.pow(1.0 - share(type, rate), repetitions);
    }

    static double[] lawRatings(EmotionType type, double intensity, double rate, int n, Duration gap) {
        double[] out = new double[n];
        for (int k = 0; k < n; k++) {out[k] = SCALE * lawFelt(type, intensity, closedFormRepetitions(k, gap), rate);}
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

    // ------------------------------------------------------------------ S3, B5

    /**
     * S3: the pipeline's four slopes lie inside the ±2 SE bands of the published slopes and equal the closed form
     * of the law (−0.3925, −0.6794, −0.2915, −0.3472) to within 0.01; nothing but habituation changes the felt
     * emotion.
     *
     * <p>S1, the same check against the replaced law, expected −0.746, −1.021, −1.045 and −0.801 and held
     * ({@link Stage1Record}).
     */
    @TestFactory
    Stream<DynamicTest> s3_slopesLieInsideThePublishedBandsAndEqualTheClosedForm() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var c : CONDITIONS) {
                tests.add(DynamicTest.dynamicTest("S3 " + path + " " + c.name(), () -> {
                    var run = run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE);
                    REPORT.s3.put(path + " | " + c.name(), new Measured(c, run, Double.NaN));
                    var problems = new ArrayList<String>();
                    structure(run, problems);
                    problems.addAll(afterHabituation(run));
                    closedForm(run, "appraisal.felt", problems);
                    if (Math.abs(run.slope() - c.lawSlope()) > SLOPE_TOLERANCE) {
                        problems.add("slope " + f4(run.slope()) + " is not within " + SLOPE_TOLERANCE + " of the closed form "
                                     + c.lawSlope());
                    }
                    if (!c.inBand(run.slope())) {
                        problems.add("slope " + f4(run.slope()) + " is outside the published band " + f4(c.bandLow()) + " .. "
                                     + f4(c.bandHigh()));
                    }
                    if (!problems.isEmpty()) {fail("S3 " + c.name() + ": " + String.join("; ", problems) + "\n" + firstThree(run));}
                }));
            }
        }
        return tests.stream();
    }

    /** B5: in both studies the positive picture's rating falls faster than the negative one's. */
    @TestFactory
    Stream<DynamicTest> b5_positiveFallsFasterThanNegativeInBothStudies() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (int study = 0; study < 2; study++) {
                var negative = CONDITIONS.get(2 * study);
                var positive = CONDITIONS.get(2 * study + 1);
                tests.add(DynamicTest.dynamicTest("B5 " + path + " Study " + (study + 1), () -> {
                    double neg = run(path, negative.type(), negative.intensity(), Map.of(), false, Reply.NONE).slope();
                    double pos = run(path, positive.type(), positive.intensity(), Map.of(), false, Reply.NONE).slope();
                    REPORT.lines.add("B5 " + path + " " + negative.name() + " " + f4(neg) + ", " + positive.name() + " " + f4(pos)
                                     + ": positive falls faster = " + (pos < neg));
                    if (!(pos < neg)) {fail("B5: positive slope " + f4(pos) + " is not steeper than negative " + f4(neg));}
                }));
            }
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ B9

    /**
     * B9, same kind, same slope: at the same first rating FEAR falls exactly as DISTRESS and LOVE exactly as JOY.
     * Asserted with no partner and the emotion alone scripted; the runs with a partner and with check vectors are
     * in the observations.
     */
    @TestFactory
    Stream<DynamicTest> b9_emotionsOfTheSameValenceFallAlike() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var c : CONDITIONS) {
                var other = c.type() == EmotionType.DISTRESS ? EmotionType.FEAR : EmotionType.LOVE;
                tests.add(DynamicTest.dynamicTest("B9 " + path + " " + c.name() + " " + other + " = " + c.type(), () -> {
                    var a = run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE);
                    var b = run(path, other, c.intensity(), Map.of(), false, Reply.NONE);
                    REPORT.lines.add("B9 " + path + " " + c.name() + ": " + c.type() + " " + f4(a.slope()) + ", " + other + " "
                                     + f4(b.slope()));
                    var problems = new ArrayList<String>();
                    structure(b, problems);
                    problems.addAll(afterHabituation(b));
                    closedForm(b, "appraisal.felt", problems);
                    for (int k = 0; k < N; k++) {
                        if (!(Math.abs(a.felt(k) - b.felt(k)) <= EPS)) {
                            problems.add("presentation " + (k + 1) + ": " + c.type() + " " + a.felt(k) + ", " + other + " " + b.felt(k));
                        }
                    }
                    if (!(Math.abs(a.slope() - b.slope()) <= EPS)) {problems.add("slopes " + a.slope() + " and " + b.slope());}
                    if (!problems.isEmpty()) {fail("B9 " + c.name() + ": " + String.join("; ", problems) + "\n" + firstThree(b));}
                }));
            }
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ B8

    /** B8's two first ratings in Study 1: one SD above the mean (capped at the top of the scale) and one below. */
    static final double B8_STRONG = 30.0, B8_WEAK = 14.47;

    /**
     * B8, direction only (protocol rule D1): the stronger first reaction falls by more rating points per
     * presentation than the weaker one, for negative and for positive emotion. At the two constants the closed form
     * gives −0.4748 against −0.2290 and −1.0201 against −0.4920 (the runs are checked against it); people's slopes
     * were −.54 against −.28 and −1.33 against −.28. (Protocol section 13, R4 lists −0.544 against −0.263 and −0.946
     * against −0.456 for this law: those are at the shares calibrated on Study 1, 0.0197 and 0.0366.)
     */
    @TestFactory
    Stream<DynamicTest> b8_theStrongerReactionFallsByMoreRatingPoints() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var type : List.of(EmotionType.DISTRESS, EmotionType.JOY)) {
                tests.add(DynamicTest.dynamicTest("B8 " + path + " " + type, () -> {
                    var strong = run(path, type, B8_STRONG / SCALE, Map.of(), false, Reply.NONE);
                    var weak = run(path, type, B8_WEAK / SCALE, Map.of(), false, Reply.NONE);
                    REPORT.lines.add("B8 " + path + " " + type + ": first rating " + B8_STRONG + " slope " + f4(strong.slope())
                                     + ", first rating " + B8_WEAK + " slope " + f4(weak.slope()));
                    var problems = new ArrayList<String>();
                    for (var run : List.of(strong, weak)) {
                        structure(run, problems);
                        problems.addAll(afterHabituation(run));
                        closedForm(run, "appraisal.felt", problems);
                    }
                    if (!(strong.slope() < weak.slope())) {
                        problems.add("the stronger reaction (slope " + f4(strong.slope()) + ") does not fall by more than the weaker ("
                                     + f4(weak.slope()) + ")");
                    }
                    if (!problems.isEmpty()) {fail("B8 " + type + ": " + String.join("; ", problems) + "\n" + firstThree(strong));}
                }));
            }
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ S2

    /**
     * S2 under the law: the same four runs with interaction dynamics on and the event coming from an interaction
     * partner whose act is not provoking. The agent's reply differs every time, so the agent does not also repeat
     * itself (which the dynamics count as monotony of its own).
     *
     * <p>In every run the habituation stage's own output is the closed form. For DISTRESS the felt emotion is the
     * habituated one and the slope is within 0.01 of the slope with no partner. For JOY it is not expected to be
     * ({@link #KNOWN}): felt = habituated × (1 − 0.5 × boredom), asserted, and the slope is reported against the
     * published band without being required to fall inside it.
     */
    @TestFactory
    Stream<DynamicTest> s2_theSameEventFromAPartnerWhoseActIsNotProvoking() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var c : CONDITIONS) {
                tests.add(DynamicTest.dynamicTest("S2 " + path + " " + c.name(), () -> {
                    var alone = run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE);
                    var run = run(path, c.type(), c.intensity(), NOBODY_CAUSED_IT, true, Reply.VARIED);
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
                    String slopes = "slope " + f4(run.slope()) + " against " + f4(alone.slope()) + " with no partner";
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
                                                            + "; " + departures.size() + " of " + N + " presentations differ; published band "
                                                            + f4(c.bandLow()) + " .. " + f4(c.bandHigh()) + ": "
                                                            + (c.inBand(run.slope()) ? "inside" : "outside"));
                }));
            }
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ S4

    /**
     * S4: a bold and a conservative agent, otherwise the neutral agent (every facet at the midpoint). The pipeline
     * derives their rates from the descriptor (0.3 and 0.1, read from the trace), and the share of the emotion lost
     * per repetition is in the ratio 3 to 1.
     *
     * <p>The share is computed from two successive felt intensities: {@code 1 − (felt(k+1) / felt(k))^(1 / d)},
     * where {@code d} is the difference between the repetitions the trace records for the two presentations (0.9962
     * at a ten-second gap, because a little of each occurrence has already worn off). Without that correction,
     * {@code 1 − felt(k+1) / felt(k)}, the ratio is 3.0001 for DISTRESS and 3.0002 for JOY.
     */
    @TestFactory
    Stream<DynamicTest> s4_aBoldAgentLosesThreeTimesTheShareOfAConservativeOne() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            for (var c : CONDITIONS.subList(0, 2)) {
                tests.add(DynamicTest.dynamicTest("S4 " + path + " " + c.type(), () -> {
                    var bold = run(path, BOLD, c.type(), c.intensity(), Map.of(), false, Reply.NONE, N, GAP);
                    var conservative = run(path, CONSERVATIVE, c.type(), c.intensity(), Map.of(), false, Reply.NONE, N, GAP);
                    REPORT.s4.put(path + " | " + c.type(), List.of(bold, conservative));
                    var problems = new ArrayList<String>();
                    for (var run : List.of(bold, conservative)) {
                        // The rate the derivation gives for the risk position alone, and the rate the pipeline used.
                        var axes = new io.casehub.neocortex.cognitive.index.DispositionAxes(
                                "collaborative", "principled", run.subject().risk(), "semi-autonomous", "compromising");
                        double derived = io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine.derive(
                                io.casehub.neocortex.cognitive.index.DescriptorView.of(run.subject().id(), axes, List.of(), List.of()))
                                .habituationConfig().habituationRate();
                        if (derived != run.subject().rate()) {
                            problems.add(run.subject().risk() + ": the derivation gives rate " + derived + ", not " + run.subject().rate());
                        }
                        structure(run, problems);
                        problems.addAll(afterHabituation(run));
                        closedForm(run, "appraisal.felt", problems);
                        for (int k = 0; k + 1 < N; k++) {
                            if (!(Math.abs(measuredShare(run, k) - share(run.type(), run.subject().rate())) <= EPS)) {
                                problems.add(run.subject().risk() + " presentations " + (k + 1) + " to " + (k + 2) + ": share "
                                             + measuredShare(run, k) + ", expected " + share(run.type(), run.subject().rate()));
                            }
                        }
                    }
                    if (problems.isEmpty()) {
                        double ratio = measuredShare(bold, 0) / measuredShare(conservative, 0);
                        if (!(Math.abs(ratio - 3.0) <= 1e-6)) {problems.add("share ratio " + ratio + ", expected 3");}
                        double plain = plainShare(bold, 0) / plainShare(conservative, 0);
                        if (!(Math.abs(plain - 3.0) <= 0.001)) {problems.add("uncorrected share ratio " + plain + ", expected 3 within 0.001");}
                    }
                    if (!problems.isEmpty()) {fail("S4 " + c.type() + ": " + String.join("; ", problems) + "\n" + firstThree(bold));}
                }));
            }
        }
        return tests.stream();
    }

    /** Share lost per repetition, from the felt intensities of presentations k+1 and k+2 and their repetitions. */
    static double measuredShare(Run run, int k) {
        return 1.0 - Math.pow(run.felt(k + 1) / run.felt(k), 1.0 / (run.repetitions(k + 1) - run.repetitions(k)));
    }

    /** The same without the correction for what has worn off between two presentations. */
    static double plainShare(Run run, int k) {
        return 1.0 - run.felt(k + 1) / run.felt(k);
    }

    // ------------------------------------------------------------------ S5

    /** S5's design (Mutschler et al. 2016; protocol B11): thirty presentations, one a minute, DISTRESS at 0.5. */
    static final int S5_N = 30;
    static final Duration S5_GAP = Duration.ofMinutes(1);
    static final double S5_INTENSITY = 0.5;

    /**
     * S5: one presentation a minute, thirty presentations, DISTRESS at 0.5: between 55% and 70% of the first
     * response is left at the thirtieth (closed form 61.5%).
     *
     * <p>People's rated unpleasantness did not fall at all in this design (Mutschler et al. 2016). The model's miss
     * is an open benchmark under rule D5 of the protocol, and this number is expected to change when the recovery
     * rule is settled.
     */
    @TestFactory
    Stream<DynamicTest> s5_onePresentationAMinuteLeavesAboutSixtyPercentAfterThirty() {
        var tests = new ArrayList<DynamicTest>();
        for (var path : FlowHost.Path.values()) {
            tests.add(DynamicTest.dynamicTest("S5 " + path, () -> {
                var run = run(path, NEUTRAL, EmotionType.DISTRESS, S5_INTENSITY, Map.of(), false, Reply.NONE, S5_N, S5_GAP);
                REPORT.s5.put(path.name(), run);
                var problems = new ArrayList<String>();
                structure(run, problems);
                problems.addAll(afterHabituation(run));
                closedForm(run, "appraisal.felt", problems);
                double left = run.felt(S5_N - 1) / run.felt(0);
                if (!(left >= 0.55 && left <= 0.70)) {problems.add("share of the first response left at presentation " + S5_N + ": " + left);}
                if (!problems.isEmpty()) {fail("S5: " + String.join("; ", problems) + "\n" + firstThree(run));}
            }));
        }
        return tests.stream();
    }

    // ------------------------------------------------------------------ observations (printed, not asserted)

    /**
     * Other scripts, run and reported without assertions: FEAR in place of DISTRESS and LOVE in place of JOY with
     * the flow harness's recorded check vectors (under which the prospect stage has something to settle) and from a
     * partner, and the S2 runs under the other ways a host may record the agent's side of the exchange.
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
                                    run(path, c.type(), c.intensity(), Map.of(), false, Reply.NONE));
            REPORT.observations.put(c.name() + " | " + other + ", emotion only",
                                    run(path, other, c.intensity(), Map.of(), false, Reply.NONE));
            REPORT.observations.put(c.name() + " | " + c.type() + ", " + v,
                                    run(path, c.type(), c.intensity(), vector, false, Reply.NONE));
            REPORT.observations.put(c.name() + " | " + other + ", " + v,
                                    run(path, other, c.intensity(), vector, false, Reply.NONE));
            REPORT.observations.put(c.name() + " | " + other + ", from a partner, nobody caused it, reply " + Reply.VARIED,
                                    run(path, other, c.intensity(), NOBODY_CAUSED_IT, true, Reply.VARIED));
            for (var reply : Reply.values()) {
                REPORT.observations.put(c.name() + " | " + c.type() + ", from a partner, nobody caused it, reply " + reply,
                                        run(path, c.type(), c.intensity(), NOBODY_CAUSED_IT, true, reply));
            }
            REPORT.observations.put(c.name() + " | " + c.type() + ", from a partner, no check vector, reply " + Reply.VARIED,
                                    run(path, c.type(), c.intensity(), Map.of(), true, Reply.VARIED));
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
     * traced, one emotion throughout, the rate the agent's risk position derives, every reaction gain exactly 1, and
     * the repetitions the closed form assumes. (The appraisal strategy itself may be called more often: coping
     * re-appraises its reinterpretation through the strategy directly, outside the appraisal step; the report gives
     * the count.)
     */
    static void structure(Run run, List<String> problems) {
        if (run.presentations().size() != run.n()) {
            problems.add(run.presentations().size() + " appraisals traced for " + run.n() + " presentations");
        }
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
            if (p.value("appraisal.habituation", "rate") != run.subject().rate()) {
                problems.add("presentation " + p.number() + ": rate " + p.value("appraisal.habituation", "rate") + " is not "
                             + run.subject().rate());
            }
            double reps = p.value("appraisal.habituation", "repetitions");
            if (!(Math.abs(reps - closedFormRepetitions(k, run.gap())) <= EPS)) {
                problems.add("presentation " + p.number() + ": repetitions " + reps + ", closed form " + closedFormRepetitions(k, run.gap()));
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

    /** Every presentation's intensity at {@code hop} is the law's, to 1e-9. */
    static void closedForm(Run run, String hop, List<String> problems) {
        String key = "emotion." + run.type().name();
        for (var p : run.presentations()) {
            double want = lawFelt(run.type(), run.intensity(), closedFormRepetitions(p.number() - 1, run.gap()), run.subject().rate());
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

    record Measured(Condition condition, Run run, double aloneSlope) {}

    static final class Report {
        final Map<String, Measured> s3 = new java.util.concurrent.ConcurrentSkipListMap<>();
        final Map<String, Measured> s2 = new java.util.concurrent.ConcurrentSkipListMap<>();
        final Map<String, List<Run>> s4 = new java.util.concurrent.ConcurrentSkipListMap<>();
        final Map<String, Run> s5 = new java.util.concurrent.ConcurrentSkipListMap<>();
        final java.util.Set<String> lines = new java.util.concurrent.ConcurrentSkipListSet<>();
        final Map<String, Run> observations = java.util.Collections.synchronizedMap(new LinkedHashMap<>());
    }

    static final Report REPORT = new Report();

    /** Prints the measured numbers and, with {@code -Dhabituation.report=<file>}, writes them there. */
    @AfterAll
    static void writeReport() throws java.io.IOException {
        var sb = new StringBuilder();
        sb.append("# Habituation benchmark in the scripted pipeline — stage 2 (fixed share per repetition, one constant per valence)\n\n");
        sb.append("Written by `HabituationBenchmarkTest` from the run itself. Unless a section says otherwise: ").append(N)
          .append(" presentations, ").append(GAP.toSeconds()).append(" s apart, agent `").append(NEU)
          .append("` (every facet at the midpoint; rate ").append(NEUTRAL_RATE)
          .append(" and every reaction gain 1.0 asserted from the trace). Rating = felt intensity (`appraisal.felt`) x ")
          .append((int) SCALE).append(". Slope = least-squares slope of the ratings over presentations 1..").append(N).append(".\n\n");

        sb.append("## S3 — the law against the published slopes and the closed form\n\n");
        sb.append("Interaction dynamics off, no partner, the script returns the emotion and no check vector.\n\n");
        sb.append("| Path | Condition | Emotion | First rating | Pipeline slope | Closed form | Difference | Human slope | +-2 SE band | Inside | Strategy calls |\n|---|---|---|---|---|---|---|---|---|---|---|\n");
        REPORT.s3.forEach((name, m) -> {
            var c = m.condition();
            sb.append("| ").append(m.run().path()).append(" | ").append(c.name()).append(" | ").append(c.type()).append(" | ")
              .append(c.firstRating()).append(" | ").append(f4(m.run().slope())).append(" | ").append(c.lawSlope()).append(" | ")
              .append(f4(m.run().slope() - c.lawSlope())).append(" | ").append(c.humanSlope()).append(" | ")
              .append(f4(c.bandLow())).append(" .. ").append(f4(c.bandHigh())).append(" | ").append(c.inBand(m.run().slope()) ? "yes" : "**no**")
              .append(" | ").append(m.run().appraisalCalls()).append(" |\n");
        });
        sb.append("\nStrategy calls above ").append(N).append(": coping re-appraises its reinterpretation through the appraisal strategy "
                  + "directly (`CopingMicroLoop.reEvaluate`), outside the appraisal step; ").append(N).append(" appraisals are traced in every run.\n\n");
        ratings(sb, REPORT.s3);

        sb.append("\n## B5, B8, B9 (asserted; no partner)\n\n");
        REPORT.lines.forEach(line -> sb.append("- ").append(line).append('\n'));

        sb.append("\n## S2 — the same from a partner whose act is not provoking\n\n");
        sb.append("Interaction dynamics on, partner `").append(PARTNER).append("`, the script also returns other-agency 0, the agent's reply differs every time. "
                  + "The habituation stage's output equals the closed form in every run (asserted to 1e-9).\n\n");
        sb.append("| Path | Condition | Emotion | Pipeline slope | Slope with no partner | Difference | Within ").append(SLOPE_TOLERANCE)
          .append(" | +-2 SE band | Inside | Provocation (max) | Impatience (max) | Boredom at presentation 1 / ").append(N).append(" |\n|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        REPORT.s2.forEach((name, m) -> {
            var c = m.condition();
            var run = m.run();
            double impatience = 0;
            for (var p : run.presentations()) {impatience = Math.max(impatience, p.value("appraisal.interaction-shift", "impatience"));}
            sb.append("| ").append(run.path()).append(" | ").append(c.name()).append(" | ").append(c.type()).append(" | ")
              .append(f4(run.slope())).append(" | ").append(f4(m.aloneSlope())).append(" | ").append(f4(run.slope() - m.aloneSlope())).append(" | ")
              .append(Math.abs(run.slope() - m.aloneSlope()) <= SLOPE_TOLERANCE ? "yes" : "**no**").append(" | ")
              .append(f4(c.bandLow())).append(" .. ").append(f4(c.bandHigh())).append(" | ").append(c.inBand(run.slope()) ? "yes" : "**no**").append(" | ")
              .append(maxProvocation(run)).append(" | ").append(f4(impatience)).append(" | ").append(boredom(run)).append(" |\n");
        });
        sb.append('\n');
        ratings(sb, REPORT.s2);
        sb.append("\nWhere felt is not the habituated intensity (factory path): habituated intensity (`appraisal.habituation`), boredom and felt intensity "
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

        sb.append("## S4 — a bold and a conservative agent\n\n");
        sb.append("The neutral agent's descriptor with the risk position alone changed; the rate is the one the pipeline derived, read from the trace. "
                  + "Share = 1 - (felt(2) / felt(1))^(1 / d), d = the difference between the two presentations' traced repetitions; "
                  + "uncorrected share = 1 - felt(2) / felt(1).\n\n");
        sb.append("| Path | Emotion | Risk | Rate in the trace | Share | Uncorrected share | Slope | Ratings 1..").append(N).append(" |\n|---|---|---|---|---|---|---|---|\n");
        REPORT.s4.forEach((name, runs) -> {
            for (var run : runs) {
                sb.append("| ").append(run.path()).append(" | ").append(run.type()).append(" | ").append(run.subject().risk()).append(" | ")
                  .append(run.presentations().get(0).value("appraisal.habituation", "rate")).append(" | ")
                  .append(String.format(Locale.ROOT, "%.6f", measuredShare(run, 0))).append(" | ")
                  .append(String.format(Locale.ROOT, "%.6f", plainShare(run, 0))).append(" | ").append(f4(run.slope())).append(" | ")
                  .append(join(run.ratings())).append(" |\n");
            }
            sb.append("| ").append(runs.get(0).path()).append(" | ").append(runs.get(0).type()).append(" | bold / conservative | | ")
              .append(String.format(Locale.ROOT, "%.6f", measuredShare(runs.get(0), 0) / measuredShare(runs.get(1), 0))).append(" | ")
              .append(String.format(Locale.ROOT, "%.6f", plainShare(runs.get(0), 0) / plainShare(runs.get(1), 0))).append(" | | |\n");
        });

        sb.append("\n## S5 — one presentation a minute, thirty presentations\n\n");
        sb.append("DISTRESS at ").append(S5_INTENSITY).append(", ").append(S5_N).append(" presentations, ").append(S5_GAP.toSeconds())
          .append(" s apart, no partner. People's rated unpleasantness did not fall in this design (Mutschler et al. 2016); open benchmark under rule D5.\n\n");
        sb.append("| Path | Left at presentation ").append(S5_N).append(" | Closed form | Block means (six blocks of five), share of the first response | Felt 1..").append(S5_N).append(" |\n|---|---|---|---|---|\n");
        REPORT.s5.forEach((name, run) -> {
            var blocks = new ArrayList<String>();
            for (int b = 0; b < S5_N / 5; b++) {
                double sum = 0;
                for (int k = 5 * b; k < 5 * b + 5; k++) {sum += run.felt(k);}
                blocks.add(String.format(Locale.ROOT, "%.2f", sum / 5 / run.felt(0)));
            }
            double[] felt = new double[run.presentations().size()];
            for (int k = 0; k < felt.length; k++) {felt[k] = run.felt(k);}
            sb.append("| ").append(name).append(" | ").append(f4(run.felt(S5_N - 1) / run.felt(0))).append(" | ")
              .append(f4(Math.pow(1 - NEGATIVE_SHARE, closedFormRepetitions(S5_N - 1, S5_GAP)))).append(" | ")
              .append(String.join(", ", blocks)).append(" | ").append(join(felt)).append(" |\n");
        });

        sb.append("\n## Observations (not asserted; factory path)\n\n");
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
        sb.append("Ratings, presentations 1..").append(N).append(" (closed form of the law beneath each):\n\n");
        rows.forEach((name, m) -> {
            sb.append("- ").append(name).append(": ").append(join(m.run().ratings())).append('\n');
            sb.append("  - closed form: ").append(join(lawRatings(m.condition().type(), m.condition().intensity(), NEUTRAL_RATE, N, GAP))).append('\n');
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
