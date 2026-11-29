package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.appraisal.EmotionMapper;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.appraisal.SecResult;
import org.junit.jupiter.api.BeforeAll;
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
        // Equal and opposite by construction. Since the scripted vectors were re-based on recorded real-model
        // replies the praise (conduciveness +0.55) and the dismissal (-0.30) are no longer mirrors, so the good
        // event here is the re-based dismissal with the sign of its conduciveness flipped (Situations.register).
        var p = pipeline(Profiles.NEUTRAL, m -> m.situation(Situations.MILD_POS,
                new ScriptedModel.Dims(0.35, 0.30, 0.55, 0.20, 0.20, 0.80, 0.80, 0.10, 0.80)));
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

    // Was finding 3 of the audit; fixed by making each positive emotion fire on the mirror of its negative
    // counterpart's condition in EmotionMapper (admiration scaled by the act's outcome, gratitude and hope at
    // the same thresholds as anger and fear).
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
        // The four prospect-settled emotions are left out: the pipeline replaces the mapper's guesses for them
        // with what the prior warrants (ProspectEmotions). Since the ramps (fix 5) the mapper's DISAPPOINTMENT
        // here is weighted by its relevance condition (relevance 0.55 is inside the ramp around 0.5).
        java.util.Set<io.casehub.neocortex.cognitive.EmotionType> settled = java.util.EnumSet.of(
                io.casehub.neocortex.cognitive.EmotionType.RELIEF, io.casehub.neocortex.cognitive.EmotionType.FEARS_CONFIRMED,
                io.casehub.neocortex.cognitive.EmotionType.SATISFACTION, io.casehub.neocortex.cognitive.EmotionType.DISAPPOINTMENT);
        double goodTotal = EmotionMapper.mapEmotions(List.of(new SecResult("t", good)), "s").stream()
                                        .filter(e -> !settled.contains(e.type()))
                                        .mapToDouble(e -> e.intensity()).sum();
        double badTotal = EmotionMapper.mapEmotions(List.of(new SecResult("t", bad)), "s").stream()
                                       .filter(e -> !settled.contains(e.type()))
                                       .mapToDouble(e -> e.intensity()).sum();
        // Changed with finding 3: this recorded the asymmetry (0.77 against 0.44, ADMIRATION 0.55 on the
        // good event). The good event is now JOY and GRATITUDE 0.22 each, the bad one ANGER and
        // DISAPPOINTMENT 0.22 each. Without the prospect-settled four: JOY + GRATITUDE 0.44 against ANGER 0.22,
        // and GRATITUDE mirrors ANGER.
        assertThat(goodTotal).isCloseTo(2 * badTotal, org.assertj.core.data.Offset.offset(0.005));
    }

    // Was finding 2 of the audit; fixed by letting the resource pool recover with the clock. Since finding 8
    // the mild events of this stream are below the regulation target, so they neither charge the pool nor
    // teach CAPS (pool 0, CAPS sum 65.715 throughout); S02SteadyStreamTest.regulatedStreamLeavesNoLastingFatigue
    // checks the same property on a stream that does charge the pool.
    @Test
    void noLastingResidueInSlowStores() {
        assertThat(rec.lastD("pool")).isLessThan(0.05);
        assertThat(rec.lastD("caps_max_w")).isCloseTo((Double) capsAtStart.get("caps_max_w"),
                org.assertj.core.data.Offset.offset(0.05));
    }
}
