package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 7: scenarios 2, 4 and 5 for four profiles. The appraisal model is scripted, so every profile is
 * handed the same check vector for the same event (a real model is given the personality as prompt text;
 * the derived negative / positive reactivity gains scale felt emotion intensity mechanically). What differs between profiles
 * is therefore only what the deterministic pipeline derives from personality.
 */
class S07PersonalityContrastTest {

    static final Map<Profiles, Map<String, Double>> metrics = new EnumMap<>(Profiles.class);
    static final List<String> indistinguishable = new ArrayList<>();

    @BeforeAll
    static void run() {
        metrics.clear();
        indistinguishable.clear();
        for (var profile : Profiles.values()) {
            var m = new LinkedHashMap<String, Double>();
            var pos = Scenarios.run(pipeline(profile, null), "s07-" + profile + "-pos", 300, MINUTE,
                                    steady(MILD_POS, T_MILD_POS, 150), "sam");
            m.put("pos.baseline_P", pos.d(0, "P") - 0.0);
            put(m, "pos.eq", pos, 100, 150);
            m.put("pos.end_P", pos.lastD("P"));
            var neg = Scenarios.run(pipeline(profile, null), "s07-" + profile + "-neg", 300, MINUTE,
                                    steady(MILD_NEG, T_MILD_NEG, 150), "sam");
            put(m, "neg.eq", neg, 100, 150);
            m.put("neg.pool_at_150", neg.d(149, "pool"));
            m.put("neg.caps_max_w", neg.d(149, "caps_max_w"));
            var shock = Scenarios.run(pipeline(profile, null), "s07-" + profile + "-shock", 200, MINUTE,
                                      shock(30), "sam");
            m.put("idle.P", shock.d(29, "P"));
            m.put("idle.A", shock.d(29, "A"));
            m.put("idle.D", shock.d(29, "D"));
            m.put("idle.composite", shock.d(29, "drive_composite"));
            m.put("shock.P", shock.d(30, "P"));
            m.put("shock.A", shock.d(30, "A"));
            m.put("shock.D", shock.d(30, "D"));
            m.put("shock.autonomy", shock.d(30, "drive_autonomy"));
            m.put("shock.P_half", (double) (Recovery.of(shock, "P", 30, shock.d(29, "P"), 0.01).halfRow() - 30));
            m.put("shock.pool", shock.d(30, "pool"));
            m.put("shock.laterality", shock.d(30, "sb_laterality"));
            m.put("shock.convergence", shock.d(30, "sb_convergence"));
            m.put("shock.sit_stress", shock.max("sit_stress", 30, 60));
            var rep = Scenarios.run(pipeline(profile, null), "s07-" + profile + "-rep", 60, MINUTE,
                                    repetition(50), "mara");
            m.put("rep.intensity_1", rep.d(0, "peak_intensity"));
            m.put("rep.intensity_10", rep.d(9, "peak_intensity"));
            m.put("rep.intensity_50", rep.d(49, "peak_intensity"));
            m.put("rep.P_min", rep.min("P", 0, 50));
            m.put("rep.A_max", rep.max("A", 0, 50));
            m.put("rep.pool", rep.d(49, "pool"));
            m.put("rep.familiarity", rep.d(49, "um_familiarity"));
            // The same repetition with interaction dynamics wired: where hostility and lability act on repeated
            // provocation (irritation gain and leak), which the unwired pipeline does not have.
            var repw = Scenarios.run(Scenarios.pipeline(profile.descriptor(AGENT, LongRunPipeline.TENANT), null, true),
                                     "s07-" + profile + "-rep-wired", 60, MINUTE, repetition(50), "mara");
            m.put("repw.intensity_1", repw.d(0, "peak_intensity"));
            m.put("repw.intensity_10", repw.d(9, "peak_intensity"));
            m.put("repw.intensity_50", repw.d(49, "peak_intensity"));
            m.put("repw.A_max", repw.max("A", 0, 50));
            metrics.put(profile, m);
        }
        var sb = new StringBuilder("metric");
        for (var profile : Profiles.values()) {sb.append(',').append(profile);}
        sb.append(",spread\n");
        for (var key : metrics.get(Profiles.NEUTRAL).keySet()) {
            sb.append(key);
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (var profile : Profiles.values()) {
                double v = metrics.get(profile).get(key);
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
                sb.append(',').append(String.format(Locale.ROOT, "%.4f", v));
            }
            sb.append(',').append(String.format(Locale.ROOT, "%.4f", hi - lo)).append('\n');
            if (hi - lo < 0.01) {indistinguishable.add(key);}
        }
        Report.println("S07\n" + sb);
        Report.println("S07 indistinguishable (spread < 0.01): " + indistinguishable);
    }

    static void put(Map<String, Double> m, String prefix, Recorder r, int from, int to) {
        for (var c : new String[]{"P", "A", "D", "drive_composite", "drive_affiliation", "drive_competence",
                "drive_autonomy", "drive_curiosity", "sb_breadth", "sb_depth", "sb_laterality", "sb_convergence"}) {
            m.put(prefix + "_" + c, r.mean(c, from, to));
        }
    }

    static double v(Profiles p, String key) {return metrics.get(p).get(key);}

    @Test
    void profilesStartFromDifferentRestingMoods() {
        assertThat(v(Profiles.ANXIOUS_CAUTIOUS, "idle.P")).isLessThan(v(Profiles.BOLD_CALM, "idle.P"));
    }

    @Test
    void anxiousCautiousHasTheDarkerResponseToTheShock() {
        assertThat(v(Profiles.ANXIOUS_CAUTIOUS, "shock.P")).isLessThan(v(Profiles.BOLD_CALM, "shock.P") - 0.05);
    }

    // Finding 11 (enabled). Before the reaction-size gain the shock moved every profile by exactly the same
    // amount from its own resting mood (A +0.500 for all four, P -0.304) and hostile-labile's highest arousal
    // under mockery was 0.384 against neutral 0.459. With the derived negative / positive reactivity applied to
    // felt intensity (ReactivityGain): shock A change anxious-cautious +0.502, bold-calm +0.432, neutral +0.500;
    // 10th insult 0.536 vs 0.082; hostile-labile highest arousal 0.550 vs neutral 0.459.
    @Test
    void anxiousCautiousIsMoreArousedAndHabituatesMoreSlowly() {
        assertThat(v(Profiles.ANXIOUS_CAUTIOUS, "shock.A") - v(Profiles.ANXIOUS_CAUTIOUS, "idle.A"))
                .isGreaterThan(v(Profiles.BOLD_CALM, "shock.A") - v(Profiles.BOLD_CALM, "idle.A") + 0.05);
        assertThat(v(Profiles.ANXIOUS_CAUTIOUS, "rep.intensity_10"))
                .isGreaterThan(v(Profiles.BOLD_CALM, "rep.intensity_10") + 0.05);
    }

    // Was FINDING 22: hostile-labile's highest arousal under the repeated insult was 0.171 against neutral's 0.215
    // (0.550 against 0.459 on the vectors before the re-basing). Trace (Findings2223TraceTest): the order is the same
    // with regulation off (0.181 against 0.225), so regulation does not invert it; regulation takes about 0.010 of
    // arousal from each. The two profiles rest at different arousal (hostile-labile 0.040, neutral 0.100, from the
    // disposition axes), and the assertion compared levels. As a change from its own resting level hostile-labile's
    // arousal rises more (0.131 against 0.115) and it feels the insult more (0.567 against 0.480, the derived negative
    // reactivity). The old pass came from the first tick only: the hostile reproach (0.650) crossed the coping
    // opportunity threshold (0.6), and the scripted coping reply, listing no remaining emotions, removed the
    // low-arousal reproach from the mood centre and left anger: arousal 0.351 without regulation, 0.550 with.
    // Property, restated from the source (Larsen & Ketelaar 1991, confirmed: neuroticism goes with a stronger
    // response to negative induction, a change, not a level): the hostile-labile agent feels the insult more and its
    // arousal rises further above its own resting level. The difference in arousal rise is small in this unwired run
    // (0.016), because hostile-labile habituates faster (rate 0.34 from the bold axis and impulsivity, against 0.20).
    @Test
    void hostileLabileReactsMoreToTheInsult() {
        assertThat(v(Profiles.HOSTILE_LABILE, "rep.intensity_1")).isGreaterThan(v(Profiles.NEUTRAL, "rep.intensity_1") + 0.05);
        assertThat(v(Profiles.HOSTILE_LABILE, "rep.A_max") - v(Profiles.HOSTILE_LABILE, "idle.A"))
                .isGreaterThan(v(Profiles.NEUTRAL, "rep.A_max") - v(Profiles.NEUTRAL, "idle.A"));
    }

    // With interaction dynamics wired, hostility and lability raise irritation faster and hold it longer (rationale,
    // temporal dynamics section 4). Under continued provocation by the same person the high-trait-anger agent should
    // stay angrier: high trait anger goes with ruminative attention to hostile thoughts and less effortful control of
    // them (Wilkowski & Robinson 2008, abstract), and rumination about a provocation sustains anger (Bushman et al.
    // 2005). So the 50th insult is felt more by hostile-labile than by neutral, and its arousal rises further.
    @Test
    void wiredHostileLabileStaysAngrierUnderRepeatedProvocation() {
        assertThat(v(Profiles.HOSTILE_LABILE, "repw.intensity_50")).isGreaterThan(v(Profiles.NEUTRAL, "repw.intensity_50"));
        assertThat(v(Profiles.HOSTILE_LABILE, "repw.A_max") - v(Profiles.HOSTILE_LABILE, "idle.A"))
                .isGreaterThan(v(Profiles.NEUTRAL, "repw.A_max") - v(Profiles.NEUTRAL, "idle.A"));
    }
}
