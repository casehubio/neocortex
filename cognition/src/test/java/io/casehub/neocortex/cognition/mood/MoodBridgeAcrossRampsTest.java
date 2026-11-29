package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.cognition.appraisal.EmotionMapper;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.appraisal.SecResult;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The appraisal-to-mood signal for a fixed appraisal severity does not depend on whether a check sits on one of
 * the emotion mapper's ramps (rationale §2.11, §3; S10 FINDING 21). On a ramp one response is split between two
 * emotions of one partition (fear / anger / distress of an obstructive event; remorse / shame of a self-blamed
 * one); the signal must lie within the range of the pushes of the partition's whole members, not dip to about
 * half of them because each half is weighted by its own intensity.
 */
class MoodBridgeAcrossRampsTest {

    static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    static final Set<EmotionType> OBSTRUCTIVE = EnumSet.of(EmotionType.FEAR, EmotionType.ANGER, EmotionType.DISTRESS);
    static final Set<EmotionType> SELF_BLAME = EnumSet.of(EmotionType.REMORSE, EmotionType.SHAME);

    /** The scripted betrayal of the long-run harness (Situations.BETRAYAL), controllability varied. */
    static Map<String, Double> betrayal(double controllability) {
        var d = new LinkedHashMap<String, Double>();
        d.put(SecDimensions.RELEVANCE, 0.95);
        d.put(SecDimensions.CONDUCIVENESS, -0.85);
        d.put(SecDimensions.CONTROLLABILITY, controllability);
        d.put(SecDimensions.NOVELTY, 0.90);
        d.put(SecDimensions.URGENCY, 0.60);
        d.put(SecDimensions.INTERNAL_STANDARDS, 1.00);
        d.put(SecDimensions.EXTERNAL_STANDARDS, 0.10);
        d.put(SecDimensions.SELF_AGENCY, 0.05);
        d.put(SecDimensions.OTHER_AGENCY, 0.95);
        return d;
    }

    /** A self-caused failure (internal standards violated), controllability varied: remorse against shame. */
    static Map<String, Double> selfFailure(double controllability) {
        var d = new LinkedHashMap<String, Double>();
        d.put(SecDimensions.RELEVANCE, 0.80);
        d.put(SecDimensions.CONDUCIVENESS, -0.10);
        d.put(SecDimensions.CONTROLLABILITY, controllability);
        d.put(SecDimensions.NOVELTY, 0.30);
        d.put(SecDimensions.URGENCY, 0.30);
        d.put(SecDimensions.INTERNAL_STANDARDS, 0.20);
        d.put(SecDimensions.EXTERNAL_STANDARDS, 1.00);
        d.put(SecDimensions.SELF_AGENCY, 0.90);
        d.put(SecDimensions.OTHER_AGENCY, 0.05);
        return d;
    }

    static List<CognitiveEmotion> map(Map<String, Double> dims) {
        return EmotionMapper.mapEmotions(List.of(new SecResult("probe", dims)), "probe", T0);
    }

    /** The partition's emotions replaced by one whole emotion of {@code type} carrying the partition's whole response. */
    static List<CognitiveEmotion> whole(List<CognitiveEmotion> emotions, Set<EmotionType> partition, EmotionType type,
                                        double intensity) {
        var out = new ArrayList<CognitiveEmotion>();
        boolean added = false;
        for (var e : emotions) {
            if (!partition.contains(e.type())) {out.add(e); continue;}
            if (!added) {
                // the PAD the mapper would give the whole emotion: its projection at that intensity, with the
                // same arousal boost the members carry (the member's arousal above its own projection, rescaled)
                var unit = AlmaPadTable.project(e.type(), e.intensity());
                double boost = e.intensity() > 0 ? (e.pad().arousal() - unit.arousal()) / e.intensity() : 0.0;
                var pad = AlmaPadTable.project(type, intensity);
                out.add(new CognitiveEmotion(type, intensity, e.subjectId(), e.onset(), EmotionSource.INTRINSIC,
                        new io.casehub.neocortex.cognitive.PadProjection(pad.pleasure(), pad.arousal() + boost * intensity,
                                                                        pad.dominance())));
                added = true;
            }
        }
        return out;
    }

    static double partitionTotal(List<CognitiveEmotion> emotions, Set<EmotionType> partition) {
        return emotions.stream().filter(e -> partition.contains(e.type())).mapToDouble(CognitiveEmotion::intensity).sum();
    }

    static String row(double c, List<CognitiveEmotion> es, double[] push) {
        var sb = new StringBuilder(String.format(Locale.ROOT, "c %.2f | P %+.4f A %+.4f D %+.4f |", c, push[0], push[1], push[2]));
        for (var e : es) {sb.append(String.format(Locale.ROOT, " %s %.3f", e.type(), e.intensity()));}
        return sb.toString();
    }

    /**
     * The sweep the finding asked for, printed: the pleasure push of the scripted betrayal across controllability
     * 0.20–0.70 (the fear ramp 0.30–0.50 and the anger ramp 0.40–0.60). The push stays within the pushes of the
     * three whole emotions of the obstructive partition (each carrying the partition's whole response).
     */
    @Test
    void theBetrayalPushStaysWithinItsWholeEmotionsAcrossTheRamps() {
        assertHull("betrayal", MoodBridgeAcrossRampsTest::betrayal, OBSTRUCTIVE,
                   new EmotionType[]{EmotionType.FEAR, EmotionType.DISTRESS, EmotionType.ANGER});
    }

    @Test
    void aSelfBlamedFailureStaysWithinRemorseAndShameAcrossTheRamp() {
        assertHull("self-failure", MoodBridgeAcrossRampsTest::selfFailure, SELF_BLAME,
                   new EmotionType[]{EmotionType.REMORSE, EmotionType.SHAME});
    }

    interface Vector {Map<String, Double> at(double c);}

    static void assertHull(String name, Vector v, Set<EmotionType> partition, EmotionType[] members) {
        var log = new StringBuilder("\n" + name + " sweep (signal = EmotionCentre.signal)\n");
        for (int k = 0; k <= 50; k++) {
            double c = 0.20 + 0.01 * k;
            var es = map(v.at(c));
            double[] push = EmotionCentre.signal(es);
            log.append(row(c, es, push)).append('\n');
            double total = partitionTotal(es, partition);
            if (total <= 0) {continue;}
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
            for (var m : members) {
                double p = EmotionCentre.signal(whole(es, partition, m, Math.min(1.0, total)))[0];
                lo = Math.min(lo, p);
                hi = Math.max(hi, p);
            }
            assertThat(push[0]).as("%s pleasure push at controllability %.2f (whole members %.4f..%.4f)", name, c, lo, hi)
                               .isBetween(lo - 1e-9, hi + 1e-9);
        }
        System.out.println(log);
    }

    @Test
    void aSingleEmotionOrAnAppraisalWithNoSplitPartitionIsUnchangedToTheBit() {
        var single = List.of(e(EmotionType.ANGER, 0.65));
        assertThat(EmotionCentre.signal(single)).containsExactly(oldSignal(single));
        // the scripted betrayal outside both ramps (controllability 0.20: fear whole) and the friendly exchange
        for (var es : List.of(map(betrayal(0.20)), map(betrayal(0.70)), map(friendly()))) {
            assertThat(EmotionCentre.signal(es)).containsExactly(oldSignal(es));
        }
        var none = List.<CognitiveEmotion>of();
        assertThat(EmotionCentre.signal(none)).isNull();
    }

    static Map<String, Double> friendly() {
        var d = new LinkedHashMap<String, Double>();
        d.put(SecDimensions.RELEVANCE, 0.60);
        d.put(SecDimensions.CONDUCIVENESS, 0.65);
        d.put(SecDimensions.CONTROLLABILITY, 0.70);
        d.put(SecDimensions.NOVELTY, 0.30);
        d.put(SecDimensions.URGENCY, 0.10);
        d.put(SecDimensions.INTERNAL_STANDARDS, 1.00);
        d.put(SecDimensions.EXTERNAL_STANDARDS, 1.00);
        d.put(SecDimensions.SELF_AGENCY, 0.30);
        d.put(SecDimensions.OTHER_AGENCY, 0.80);
        return d;
    }

    static CognitiveEmotion e(EmotionType t, double i) {
        return new CognitiveEmotion(t, i, "s", T0, EmotionSource.INTRINSIC, AlmaPadTable.project(t, i));
    }

    /** The bridge as it was before partitions were pooled (AppraisalTickParticipant.bridgeToMood, unclamped). */
    static double[] oldSignal(List<CognitiveEmotion> es) {
        double total = es.stream().mapToDouble(CognitiveEmotion::intensity).sum();
        return new double[]{
                es.stream().mapToDouble(x -> x.intensity() * x.pad().pleasure()).sum() / total,
                es.stream().mapToDouble(x -> x.intensity() * x.pad().arousal()).sum() / total,
                es.stream().mapToDouble(x -> x.intensity() * x.pad().dominance()).sum() / total};
    }

    /** Measurement only, for the report: pleasure push before and after pooling against the whole members. */
    @Test
    void printTheSweepBeforeAndAfter() {
        var log = new StringBuilder();
        for (var name : List.of("betrayal", "self-failure")) {
            Vector v = name.equals("betrayal") ? MoodBridgeAcrossRampsTest::betrayal : MoodBridgeAcrossRampsTest::selfFailure;
            var partition = name.equals("betrayal") ? OBSTRUCTIVE : SELF_BLAME;
            var members = name.equals("betrayal") ? new EmotionType[]{EmotionType.FEAR, EmotionType.DISTRESS, EmotionType.ANGER}
                                                  : new EmotionType[]{EmotionType.REMORSE, EmotionType.SHAME};
            log.append("\nSWEEP ").append(name).append(" | c | before P | after P | whole members P lo..hi\n");
            for (int k = 0; k <= 25; k++) {
                double c = 0.20 + 0.02 * k;
                var es = map(v.at(c));
                double total = partitionTotal(es, partition);
                double lo = Double.NaN, hi = Double.NaN;
                for (var m : members) {
                    double p = EmotionCentre.signal(whole(es, partition, m, Math.min(1.0, total)))[0];
                    lo = Double.isNaN(lo) ? p : Math.min(lo, p);
                    hi = Double.isNaN(hi) ? p : Math.max(hi, p);
                }
                log.append(String.format(Locale.ROOT, "SWEEP %s | %.2f | %+.4f | %+.4f | %+.4f..%+.4f%n", name, c,
                                         oldSignal(es)[0], EmotionCentre.signal(es)[0], lo, hi));
            }
        }
        System.out.println(log);
    }
}
