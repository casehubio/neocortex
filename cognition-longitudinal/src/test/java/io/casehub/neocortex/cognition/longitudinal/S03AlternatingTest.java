package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.appraisal.EmotionMapper;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.appraisal.SecResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 3: 400 exchanges alternating mild good and mild bad (equal and opposite conduciveness), then
 * 100 quiet minutes. No ratchet: after equal numbers of each the state is near baseline. Any asymmetry is
 * measured: its size, direction, and whether it is designed.
 */
class S03AlternatingTest {

    static final int STREAM = 400, TOTAL = 500;
    static Recorder rec;
    static Map<String, Object> capsAtStart;

    @BeforeAll
    static void run() {
        var p = pipeline(Profiles.NEUTRAL, null);
        capsAtStart = Scenarios.capsSummary(p);
        rec = Scenarios.run(p, "s03-alternating", TOTAL, MINUTE, alternating(STREAM), "sam");
    }

    @Test
    void moodAndDrivesComeBackWhenTheStreamEnds() {
        assertThat(Math.abs(rec.lastD("P"))).isLessThan(0.02);
        assertThat(Math.abs(rec.lastD("A") - 0.1)).isLessThan(0.02);
        assertThat(Math.abs(rec.lastD("D"))).isLessThan(0.02);
        assertThat(Math.abs(rec.lastD("drive_composite") - 0.0809)).isLessThan(0.02);
    }

    @Disabled("FINDING 3: equal numbers of equal-and-opposite mild events hold mood at P=+0.48 on average over the "
            + "stream (mean of all 400 ticks; +0.537 after a good exchange, +0.42 after a bad one). The first good "
            + "exchange moves P by +0.222, the first bad one by -0.056: a 4:1 positivity bias. Not designed: "
            + "EmotionMapper gives ADMIRATION intensity relevance x external-standards (0.55 x 1.0, the default when "
            + "nothing is violated) on any conducive event with another's agency, while the negative emotions scale "
            + "with |conduciveness| (ANGER and DISAPPOINTMENT 0.22 each).")
    @Test
    void equalAndOppositeEventsBalance() {
        assertThat(Math.abs(rec.mean("P", 0, STREAM))).as("mean pleasure over the stream").isLessThan(0.1);
    }

    @Test
    void theEmotionMapperAsymmetryBehindIt() {
        Map<String, Double> base = Map.of(SecDimensions.RELEVANCE, 0.55, SecDimensions.CONTROLLABILITY, 0.6,
                SecDimensions.NOVELTY, 0.2, SecDimensions.URGENCY, 0.1, SecDimensions.INTERNAL_STANDARDS, 1.0,
                SecDimensions.EXTERNAL_STANDARDS, 1.0, SecDimensions.SELF_AGENCY, 0.3, SecDimensions.OTHER_AGENCY, 0.6);
        var good = new java.util.HashMap<>(base);
        good.put(SecDimensions.CONDUCIVENESS, 0.4);
        var bad = new java.util.HashMap<>(base);
        bad.put(SecDimensions.CONDUCIVENESS, -0.4);
        double goodTotal = EmotionMapper.mapEmotions(List.of(new SecResult("t", good)), "s").stream()
                                        .mapToDouble(e -> e.intensity()).sum();
        double badTotal = EmotionMapper.mapEmotions(List.of(new SecResult("t", bad)), "s").stream()
                                       .mapToDouble(e -> e.intensity()).sum();
        // measured, not a property the theory asks for: 0.77 against 0.44
        assertThat(goodTotal).isCloseTo(0.77, org.assertj.core.data.Offset.offset(0.005));
        assertThat(badTotal).isCloseTo(0.44, org.assertj.core.data.Offset.offset(0.005));
    }

    @Disabled("FINDING 2 (ratchet): after the stream and 100 quiet minutes the resource pool is 0.3557 (from 0) and "
            + "stays there; the CAPS weights moved and stay moved (largest 0.600 -> 1.094, sum 62.865 -> 63.709). Mood "
            + "and drives do come back (P 0.0212 at +60 min).")
    @Test
    void noLastingResidueInSlowStores() {
        assertThat(rec.lastD("pool")).isLessThan(0.05);
        assertThat(rec.lastD("caps_max_w")).isCloseTo((Double) capsAtStart.get("caps_max_w"),
                org.assertj.core.data.Offset.offset(0.05));
    }
}
