package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Fix 4 (fear needs something still to come) and fix 5 (ramps across the mapper's hard thresholds), from
 * the first real-model run (findings 1 and 4).
 */
class EmotionMapperRampTest {

    static final Instant T = Instant.parse("2026-01-01T00:00:00Z");

    static Map<String, Double> dims(double rel, double cond, double ctrl, double nov, double urg,
                                    double intStd, double extStd, Double self, Double other) {
        var m = new HashMap<String, Double>();
        m.put(SecDimensions.RELEVANCE, rel);
        m.put(SecDimensions.CONDUCIVENESS, cond);
        m.put(SecDimensions.CONTROLLABILITY, ctrl);
        m.put(SecDimensions.NOVELTY, nov);
        m.put(SecDimensions.URGENCY, urg);
        m.put(SecDimensions.INTERNAL_STANDARDS, intStd);
        m.put(SecDimensions.EXTERNAL_STANDARDS, extStd);
        if (self != null) {m.put(SecDimensions.SELF_AGENCY, self);}
        if (other != null) {m.put(SecDimensions.OTHER_AGENCY, other);}
        return m;
    }

    static Map<EmotionType, Double> map(Map<String, Double> d) {
        var out = new EnumMap<EmotionType, Double>(EmotionType.class);
        for (CognitiveEmotion e : EmotionMapper.mapEmotions(List.of(new SecResult("t", d)), "s", T)) {
            out.merge(e.type(), e.intensity(), Math::max);
        }
        return out;
    }

    static Map<String, Double> with(Map<String, Double> d, String key, double v) {
        var m = new HashMap<>(d);
        m.put(key, v);
        return m;
    }

    // ------------------------------------------------------------------ fix 4: prospect vs outcome

    /** The loss as the real model appraised it (relevance .9, conduciveness −.85, control .05, urgency .3). */
    static Map<String, Double> loss() {
        return dims(0.9, -0.85, 0.05, 0.3, 0.3, 0.77, 0.9, 0.0, 0.1);
    }

    @Test
    void aLossThatHasAlreadyHappenedIsDistressNotFear() {
        var e = map(with(loss(), SecDimensions.STILL_TO_COME, 0.0));
        assertThat(e).doesNotContainKey(EmotionType.FEAR);
        assertThat(e.get(EmotionType.DISTRESS)).isCloseTo(0.9 * 0.85, within(1e-12));
    }

    @Test
    void aPastLossHasNoAvoidanceTendency() {
        var t = EmotionMapper.mapTendencies(List.of(new SecResult("t", with(loss(), SecDimensions.STILL_TO_COME, 0.0))));
        assertThat(t).extracting("readiness").doesNotContain(ActionReadiness.AVOIDANCE);
        var ahead = EmotionMapper.mapTendencies(List.of(new SecResult("t", with(loss(), SecDimensions.STILL_TO_COME, 1.0))));
        assertThat(ahead).extracting("readiness").contains(ActionReadiness.AVOIDANCE);
    }

    @Test
    void aThreatStillToComeIsFear() {
        var e = map(with(loss(), SecDimensions.STILL_TO_COME, 1.0));
        assertThat(e.get(EmotionType.FEAR)).isCloseTo(0.9 * 0.85, within(1e-12));
        assertThat(e).doesNotContainKey(EmotionType.DISTRESS);
    }

    @Test
    void anAmbiguousMiddleGivesBothScaled() {
        var e = map(with(loss(), SecDimensions.STILL_TO_COME, 0.5));
        assertThat(e.get(EmotionType.FEAR)).isCloseTo(0.5 * 0.9 * 0.85, within(1e-12));
        assertThat(e.get(EmotionType.DISTRESS)).isCloseTo(0.5 * 0.9 * 0.85, within(1e-12));
    }

    @Test
    void withoutTheCheckTheMapperBehavesAsBeforeItExisted() {
        // Absent: fear fires on the controllability rule alone, as today.
        var e = map(loss());
        assertThat(e.get(EmotionType.FEAR)).isEqualTo(0.9 * 0.85);
        assertThat(e).doesNotContainKey(EmotionType.DISTRESS);
    }

    @Test
    void hopeAlsoNeedsSomethingStillToCome() {
        var good = dims(0.6, 0.7, 0.5, 0.7, 0.1, 1.0, 1.0, 0.3, 0.3);
        assertThat(map(good)).containsKey(EmotionType.HOPE);
        assertThat(map(with(good, SecDimensions.STILL_TO_COME, 1.0))).containsKey(EmotionType.HOPE);
        var happened = map(with(good, SecDimensions.STILL_TO_COME, 0.0));
        assertThat(happened).doesNotContainKey(EmotionType.HOPE);
        assertThat(happened).containsKey(EmotionType.JOY);
    }

    @Test
    void aFearAboutAComingEventSettlesWhenTheEventOccurs() {
        var before = EmotionMapper.mapEmotions(List.of(new SecResult("t", with(loss(), SecDimensions.STILL_TO_COME, 0.9))), "s", T);
        var prior = ProspectEmotions.Prior.from(new AppraisalResult(before, List.of(), HabituationState.empty()));
        assertThat(prior.fear()).isGreaterThan(0.5);

        var happened = with(loss(), SecDimensions.STILL_TO_COME, 0.0);
        var raw = new AppraisalResult(EmotionMapper.mapEmotions(List.of(new SecResult("t", happened)), "s", T),
                                      List.of(), HabituationState.empty(), null, happened);
        var settled = ProspectEmotions.resolve(raw, prior, T);
        assertThat(settled.emotions()).extracting("type")
                                      .contains(EmotionType.FEARS_CONFIRMED, EmotionType.DISTRESS)
                                      .doesNotContain(EmotionType.FEAR);
    }

    // ------------------------------------------------------------------ fix 5: ramps

    @Test
    void exactlyOnAThresholdGivesASmallNonZeroEmotion() {
        // The interruption as the real model gave it: conduciveness exactly −0.20.
        var interruption = dims(0.33, -0.20, 0.77, 0.2, 0.22, 0.82, 0.63, 0.1, 0.87);
        var e = map(interruption);
        double negative = e.getOrDefault(EmotionType.ANGER, 0.0) + e.getOrDefault(EmotionType.DISTRESS, 0.0);
        assertThat(negative).isGreaterThan(0.0).isLessThan(0.33 * 0.20);
        // praise exactly at +0.20
        var praise = map(dims(0.5, 0.20, 0.5, 0.2, 0.1, 1.0, 1.0, 0.1, 0.9));
        assertThat(praise.get(EmotionType.JOY)).isCloseTo(0.5 * 0.5 * 0.20, within(1e-12));
    }

    @Test
    void angerAndDistressBlendAcrossTheControllabilityMidpoint() {
        var base = dims(0.8, -0.6, 0.5, 0.3, 0.3, 0.9, 0.9, 0.1, 0.9);
        var at = map(base);
        assertThat(at.get(EmotionType.ANGER)).isCloseTo(0.5 * 0.48, within(1e-12));
        assertThat(at.get(EmotionType.DISTRESS)).isCloseTo(0.5 * 0.48, within(1e-12));
        double prevAnger = -1;
        for (int i = 0; i <= 100; i++) {
            double k = 0.40 + 0.002 * i;
            var e = map(with(base, SecDimensions.CONTROLLABILITY, k));
            double anger = e.getOrDefault(EmotionType.ANGER, 0.0);
            assertThat(anger).as("anger at k=%.3f", k).isGreaterThanOrEqualTo(prevAnger);
            prevAnger = anger;
        }
    }

    /** Far from every threshold the mapper is unchanged to the bit. */
    @Test
    void farFromEveryThresholdTheResultIsUnchanged() {
        // The scripted insult (controllability exactly on the ramp's outer edge 0.6) and the attack.
        var insult = map(dims(0.80, -0.60, 0.60, 0.50, 0.40, 1.00, 0.30, 0.10, 0.90));
        assertThat(insult.get(EmotionType.ANGER)).isEqualTo(0.80 * 0.60);
        assertThat(insult.get(EmotionType.REPROACH)).isEqualTo(0.80 * (1.0 - 0.30));
        assertThat(insult).doesNotContainKeys(EmotionType.FEAR, EmotionType.DISTRESS);
        var attack = map(dims(1.00, -0.95, 0.10, 0.90, 0.95, 1.00, 1.00, 0.10, 0.80));
        assertThat(attack.get(EmotionType.FEAR)).isEqualTo(1.00 * 0.95);
        assertThat(attack).doesNotContainKeys(EmotionType.ANGER, EmotionType.DISTRESS);
    }

    /**
     * Continuity: over random appraisals, a change of 0.01 in any one input never changes any emotion's
     * intensity by more than {@link #CONTINUITY_BOUND}. The bound is the smoothstep's steepest slope
     * (1.5 over the ramp's full width 0.2: 0.075 per 0.01) on the two gates controllability enters for
     * distress, plus the intensity's own slope (0.01) and the emission floor (0.01).
     */
    static final double CONTINUITY_BOUND = 0.17;

    @Test
    void aSmallChangeInAnyInputNeverMovesAnyIntensityFar() {
        var rnd = new Random(42);
        String[] keys = {SecDimensions.RELEVANCE, SecDimensions.CONDUCIVENESS, SecDimensions.CONTROLLABILITY,
                         SecDimensions.NOVELTY, SecDimensions.URGENCY, SecDimensions.INTERNAL_STANDARDS,
                         SecDimensions.EXTERNAL_STANDARDS, SecDimensions.SELF_AGENCY, SecDimensions.OTHER_AGENCY,
                         SecDimensions.STILL_TO_COME};
        double worst = 0;
        for (int n = 0; n < 20_000; n++) {
            var d = new HashMap<String, Double>();
            for (var k : keys) {
                double v = SecDimensions.CONDUCIVENESS.equals(k) ? rnd.nextDouble() * 2 - 1 : rnd.nextDouble();
                d.put(k, Math.round(v * 20) / 20.0); // on the model's 0.05 grid: often exactly on a threshold
            }
            var a = map(d);
            for (var k : keys) {
                double lo = SecDimensions.CONDUCIVENESS.equals(k) ? -1 : 0;
                double v = Math.min(1, Math.max(lo, d.get(k) + (rnd.nextBoolean() ? 0.01 : -0.01)));
                var b = map(with(d, k, v));
                for (var type : EmotionType.values()) {
                    double diff = Math.abs(a.getOrDefault(type, 0.0) - b.getOrDefault(type, 0.0));
                    worst = Math.max(worst, diff);
                    assertThat(diff).as("%s moved by %s from %s=%s to %s in %s", type, diff, k, d.get(k), v, d)
                                    .isLessThanOrEqualTo(CONTINUITY_BOUND);
                }
            }
        }
        assertThat(worst).isGreaterThan(0.0);
    }

    @Test
    void eachEmotionIsMonotonicInItsOwnDriver() {
        var base = dims(0.7, 0.0, 0.3, 0.3, 0.3, 1.0, 1.0, 0.1, 0.9);
        double prevJoy = -1, prevFear = -1, prevReproach = -1;
        for (int i = 0; i <= 200; i++) {
            double c = -1 + 0.01 * i;
            var e = map(with(base, SecDimensions.CONDUCIVENESS, c));
            double joy = e.getOrDefault(EmotionType.JOY, 0.0);
            assertThat(joy).as("joy at c=%.2f", c).isGreaterThanOrEqualTo(prevJoy);
            prevJoy = joy;
        }
        for (int i = 0; i <= 100; i++) {
            double k = 1 - 0.01 * i; // fear rises as control falls
            var e = map(with(with(base, SecDimensions.CONDUCIVENESS, -0.6), SecDimensions.CONTROLLABILITY, k));
            double fear = e.getOrDefault(EmotionType.FEAR, 0.0);
            assertThat(fear).as("fear at k=%.2f", k).isGreaterThanOrEqualTo(prevFear);
            prevFear = fear;
        }
        for (int i = 0; i <= 100; i++) {
            double s = 1 - 0.01 * i; // reproach rises as the other's norm violation grows
            var e = map(with(base, SecDimensions.EXTERNAL_STANDARDS, s));
            double r = e.getOrDefault(EmotionType.REPROACH, 0.0);
            assertThat(r).as("reproach at ext=%.2f", s).isGreaterThanOrEqualTo(prevReproach);
            prevReproach = r;
        }
    }
}
