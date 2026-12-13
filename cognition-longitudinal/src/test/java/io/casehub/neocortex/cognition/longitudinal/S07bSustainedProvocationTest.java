package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.eidos.api.AmpdFacet;
import io.casehub.neocortex.cognition.interaction.InteractionDynamics;
import io.casehub.neocortex.cognition.interaction.Speaker;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 7b: personality under sustained provocation. Fifty identical insults from mara one a minute with
 * interaction dynamics wired, then an hour of quiet, for the four scenario-7 profiles and an "irritable" profile that
 * reacts to a single insult exactly as the neutral one does (negative reactivity 1.0: Hostility 70 and Depressivity
 * 20 cancel in it) but builds irritation faster and holds it longer (Hostility). The scripted appraisal gives every
 * profile the same check vector, so what differs is only what the pipeline derives from personality.
 *
 * <p>Properties, stated before measuring (longitudinal audit, "Since this audit: personality under sustained
 * provocation"). Literature: high trait anger goes with more state anger across provocations (Deffenbacher et al.
 * 1996, abstract); trait anger acts on aggression only under provocation (Bettencourt et al. 2006, abstract); hostile
 * rumination sustains and intensifies anger, effortful control dampens it (Wilkowski &amp; Robinson 2010, abstract).
 * Whether the asymptote under extreme sustained provocation differs between people is not established; the
 * properties are about onset, the felt level mid-arc, and the irritation state reaching what is felt.
 */
class S07bSustainedProvocationTest {

    static final int INSULTS = 50;
    static final Map<String, Run> runs = new LinkedHashMap<>();

    /**
     * {@code irritation} is read after each insult; {@code irritationMet} is the irritation the insult's assessment
     * met: the pattern read at the moment of the insult, before it is taken in (0 before the first).
     */
    record Run(double[] felt, double[] irritation, double[] irritationMet, double[] patience, double[] provocation,
               double[] quietIrritation, int[] quietMarks) {
        /** The anger floor at insult {@code n}: the provocation times the irritation the assessment met. */
        double floor(int n) {return provocation[n - 1] * irritationMet[n - 1];}


        int firstBelowPatience(double level) {
            for (int i = 0; i < patience.length; i++) {if (patience[i] < level) {return i + 1;}}
            return Integer.MAX_VALUE;
        }
    }

    static final int[] QUIET = {10, 30, 60};

    @BeforeAll
    static void run() {
        runs.clear();
        for (var profile : Profiles.values()) {
            runs.put(profile.name(), arc(profile.descriptor(AGENT, LongRunPipeline.TENANT), "s07b-" + profile));
        }
        runs.put("IRRITABLE", arc(Profiles.withFacets(AGENT, LongRunPipeline.TENANT,
                List.of(new AmpdFacet("Hostility", 70), new AmpdFacet("Depressivity", 20))), "s07b-IRRITABLE"));
        var sb = new StringBuilder("profile,n,felt,irritation,patience,provocation\n");
        for (var e : runs.entrySet()) {
            for (int n : new int[]{1, 2, 3, 5, 10, 20, 30, 50}) {
                var r = e.getValue();
                sb.append(String.format(Locale.ROOT, "%s,%d,%.3f,%.3f,%.3f,%.3f%n", e.getKey(), n, r.felt[n - 1],
                        r.irritation[n - 1], r.patience[n - 1], r.provocation[n - 1]));
            }
            for (int k = 0; k < QUIET.length; k++) {
                sb.append(String.format(Locale.ROOT, "%s,quiet+%d,,%.3f,,%n", e.getKey(), QUIET[k], e.getValue().quietIrritation[k]));
            }
        }
        Report.println("S07b\n" + sb);
    }

    static Run arc(io.casehub.eidos.api.AgentDescriptor descriptor, String name) {
        var p = Scenarios.pipeline(descriptor, null, true);
        var dyn = (InteractionDynamics) LongRunPipeline.tryField(p.core, "interactionDynamics");
        var rec = new Recorder(name);
        double[] felt = new double[INSULTS], irr = new double[INSULTS], pat = new double[INSULTS], prov = new double[INSULTS];
        double[] met = new double[INSULTS];
        for (int i = 0; i < INSULTS; i++) {
            // The minute passes first, so the pattern read here is the one the insult's assessment meets.
            p.clock.advance(MINUTE);
            met[i] = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").map(x -> x.effectiveIrritation()).orElse(0.0);
            p.step(AGENT, java.time.Duration.ZERO, same(AVERSIVE, T_AVERSIVE), "mara");
            var row = p.snapshot(AGENT, "mara");
            var fresh = p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT).orElseThrow();
            felt[i] = fresh.emotions().stream().mapToDouble(x -> x.intensity()).max().orElse(0.0);
            var pattern = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElseThrow();
            irr[i] = pattern.effectiveIrritation();
            pat[i] = pattern.patience();
            var hist = dyn.history(AGENT, LongRunPipeline.TENANT, "mara").stream()
                          .filter(r -> r.speaker() == Speaker.PARTNER).toList();
            prov[i] = hist.get(hist.size() - 1).provocation();
            row.put("irritation", irr[i]);
            row.put("patience", pat[i]);
            row.put("provocation", prov[i]);
            rec.add(row);
        }
        double[] quiet = new double[QUIET.length];
        int t = 0;
        for (int k = 0; k < QUIET.length; k++) {
            while (t < QUIET[k]) {
                p.step(AGENT, MINUTE, null, null);
                rec.add(p.snapshot(AGENT, "mara"));
                t++;
            }
            quiet[k] = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElseThrow().effectiveIrritation();
        }
        rec.write();
        return new Run(felt, irr, met, pat, prov, quiet, QUIET);
    }

    static Run r(String profile) {return runs.get(profile);}

    // Irritation reaches what is felt. Same reaction to one insult, same appraisal, more irritation. Three claims
    // at insults 10, 20, 30 and 50:
    //  - direction: the irritable agent feels more than the neutral one;
    //  - the floor's meaning: each agent feels at least its standing irritation voiced as anger, the provocation
    //    the scale and the irritation its assessment met the share (p·E);
    //  - size: where the floor is what the neutral agent feels (its felt response equals its floor), the irritable
    //    agent feels at least half of the irritation difference voiced at the act's provocation. That size is the
    //    floor regime's own, so it is claimed only there.
    // Under the habituation law set on the human benchmark (experiment protocol, section 15) the reproach loses
    // 1.7% per repetition and stays above the floor for the whole 50-insult run (neutral agent at insult 30: felt
    // 0.651, floor 0.493), so the floor regime is entered at 0 of the 4 insults and irritation reaches the felt
    // response as gain only: a felt difference of 0.0105, 0.009, 0.009, 0.010. Under the law before it the reproach
    // fell below the floor from about insult 20 (neutral agent at insult 30: felt 0.493 = floor) and the
    // differences were 0.016, 0.018, 0.029, 0.027.
    @Test
    void theIrritableAgentFeelsItsIrritationUnderSustainedProvocation() {
        var irritable = r("IRRITABLE");
        var neutral = r("NEUTRAL");
        var tight = org.assertj.core.data.Offset.offset(1e-9);
        assertThat(irritable.felt[0]).isCloseTo(neutral.felt[0], tight);
        int[] marks = {10, 20, 30, 50};
        int floorBinds = 0;
        for (int n : marks) {
            if (Math.abs(neutral.felt[n - 1] - neutral.floor(n)) <= 1e-9) {floorBinds++;}
        }
        for (int n : marks) {
            double dE = irritable.irritation[n - 1] - neutral.irritation[n - 1];
            double dFelt = irritable.felt[n - 1] - neutral.felt[n - 1];
            assertThat(dE).as("irritation differs at %d", n).isGreaterThan(0.01);
            assertThat(dFelt).as("the irritable agent feels more at insult %d", n).isGreaterThan(0.0);
            for (var run : List.of(neutral, irritable)) {
                assertThat(run.felt[n - 1]).as("felt at insult %d is at least the floor p·E (%.3f × %.3f)", n,
                                 run.provocation[n - 1], run.irritationMet[n - 1])
                                 .isGreaterThanOrEqualTo(run.floor(n) - 1e-9);
            }
            if (Math.abs(neutral.felt[n - 1] - neutral.floor(n)) <= 1e-9) {
                assertThat(dFelt).as("felt difference at insult %d (irritation +%.3f, provocation %.3f); the floor binds "
                                 + "for the neutral agent at %d of the %d insults checked", n, dE,
                                 irritable.provocation[n - 1], floorBinds, marks.length)
                                 .isGreaterThanOrEqualTo(0.5 * irritable.provocation[n - 1] * dE);
            }
        }
        Report.println(String.format(Locale.ROOT, "S07b: the anger floor binds for the neutral agent at %d of the %d "
                + "insults checked (10, 20, 30, 50)", floorBinds, marks.length));
    }

    // Onset: a more hostile, labile agent runs out of patience after fewer insults, a calm, bold one after more.
    // Direction: high trait anger, more frequent and more intense state anger (Deffenbacher et al. 1996).
    @Test
    void patienceRunsOutSoonerForTheHostileAndLaterForTheCalm() {
        int hostile = r("HOSTILE_LABILE").firstBelowPatience(0.5);
        int neutral = r("NEUTRAL").firstBelowPatience(0.5);
        int calm = r("BOLD_CALM").firstBelowPatience(0.5);
        assertThat(hostile).isLessThan(neutral);
        assertThat(neutral).isLessThan(calm);
        assertThat(calm).as("not endlessly patient").isLessThanOrEqualTo(INSULTS);
    }

    // Mid-arc felt level: at the tenth insult hostile-labile > neutral > bold-calm, each by at least 0.03.
    @Test
    void midArcTheHostileFeelsMoreAndTheCalmLess() {
        double h = r("HOSTILE_LABILE").felt[9], n = r("NEUTRAL").felt[9], b = r("BOLD_CALM").felt[9];
        assertThat(h).isGreaterThan(n + 0.03);
        assertThat(n).isGreaterThan(b + 0.03);
    }

    // Afterwards: irritation toward mara is held longer by the hostile agent (slower leak) and the irritable one.
    @Test
    void afterwardsTheHostileHoldsIrritationLonger() {
        for (int k = 0; k < QUIET.length; k++) {
            assertThat(r("HOSTILE_LABILE").quietIrritation[k]).as("quiet +%d", QUIET[k]).isGreaterThan(r("NEUTRAL").quietIrritation[k]);
            assertThat(r("IRRITABLE").quietIrritation[k]).as("quiet +%d", QUIET[k]).isGreaterThan(r("NEUTRAL").quietIrritation[k]);
            assertThat(r("NEUTRAL").quietIrritation[k]).as("quiet +%d", QUIET[k]).isGreaterThan(r("BOLD_CALM").quietIrritation[k]);
        }
    }

    // Not endlessly patient and not fading away: every profile still feels the 50th insult at least as its first,
    // less 0.05 (the S05b property), and stays below 1.
    @Test
    void noProfileFadesAwayOrPins() {
        for (var e : runs.entrySet()) {
            var run = e.getValue();
            assertThat(run.felt[INSULTS - 1]).as(e.getKey()).isGreaterThanOrEqualTo(run.felt[0] - 0.05).isLessThan(0.95);
        }
    }
}
