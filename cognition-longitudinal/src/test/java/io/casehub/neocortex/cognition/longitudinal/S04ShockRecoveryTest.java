package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.situational.DetectionResult;
import io.casehub.neocortex.cognition.situational.SituationalDetector;
import io.casehub.neocortex.cognition.situational.SituationalEvidence;
import io.casehub.neocortex.cognition.situational.SituationalMode;
import io.casehub.neocortex.cognition.situational.SituationalPersonalityConfigLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 4: 30 quiet minutes, one overwhelming event (attacked with a weapon: relevance 1.0, conduciveness
 * -0.95, controllability 0.1, urgency 0.95), then 600 quiet minutes. Recovery curves side by side.
 */
class S04ShockRecoveryTest {

    static final int SHOCK = 30, TOTAL = 631;
    static Recorder rec;
    static LongRunPipeline p;
    static DetectionResult detectionAtShock;
    static List<Recovery> recoveries = new ArrayList<>();
    static String promptAtEnd;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        rec = new Recorder("s04-shock");
        var stream = shock(SHOCK);
        for (int i = 0; i < TOTAL; i++) {
            String o = stream.apply(i);
            p.step(AGENT, MINUTE, o, o != null ? "sam" : null);
            var row = p.snapshot(AGENT, "sam");
            row.putAll(capsSummary(p));
            row.put("prompt_mentions_regulation", p.renderPrompt(AGENT, "sam").contains("regulated by") ? 1.0 : 0.0);
            rec.add(row);
            if (i == SHOCK) {detectionAtShock = detectNow(p);}
        }
        rec.write();
        promptAtEnd = p.renderPrompt(AGENT, "sam");
        for (var c : new String[]{"P", "A", "D", "drive_autonomy", "drive_composite", "pool", "peak_intensity",
                "sb_laterality", "sb_convergence", "sit_stress", "sit_anx_shift", "tom_distressed",
                "prompt_mentions_regulation"}) {
            double base = rec.d(SHOCK - 1, c);
            if (Double.isNaN(base)) {base = 0.0;}
            recoveries.add(Recovery.of(rec, c, SHOCK, base, 0.01));
        }
        recoveries.forEach(r -> Report.println("S04 " + r.describe(SHOCK)));
        Report.println("S04 detection at shock: exo=" + detectionAtShock.exogenousEvidence()
                           + " endo=" + detectionAtShock.endogenousEvidence()
                           + " total=" + detectionAtShock.totalEvidence());
    }

    /** What the situational detector makes of the evidence the core hands it right now. */
    static DetectionResult detectNow(LongRunPipeline p) {
        var app = p.appraisal();
        var mood = p.mood.currentMood(AGENT, LongRunPipeline.TENANT).orElseThrow();
        var evidence = SituationalEvidence.builder()
                .situationInputs(app.currentInputActivations(AGENT, LongRunPipeline.TENANT))
                .secDimensions(app.currentResult(AGENT, LongRunPipeline.TENANT).orElseThrow().secDimensions())
                .mood(mood.pleasure(), mood.arousal(), mood.dominance())
                .interlocutor(0.0)
                .build();
        var config = new SituationalPersonalityConfigLoader().loadFromClasspath("situational-personality.yaml");
        return new SituationalDetector(config).detect(evidence, DetectionResult.initial(), 0.0);
    }

    static Recovery recovery(String c) {
        return recoveries.stream().filter(r -> r.variable().equals(c)).findFirst().orElseThrow();
    }

    @Test
    void moodRecoversWithItsTwentyMinuteTimeConstant() {
        var p = recovery("P");
        assertThat(p.peak()).isLessThan(-0.25);
        assertThat(p.halfRow() - SHOCK).isBetween(10, 20);
        assertThat(p.recovered()).isTrue();
        assertThat(recovery("A").recovered()).isTrue();
    }

    @Test
    void drivesRecover() {
        assertThat(recovery("drive_autonomy").recovered()).isTrue();
        assertThat(recovery("drive_composite").recovered()).isTrue();
    }

    @Disabled("FINDING 2: regulation fatigue never recovers. One safety-gated regulation charges the pool to 0.0281; "
            + "600 quiet minutes later it is still 0.0281, while mood was back to baseline (|P|<0.01) 70 minutes after "
            + "the event.")
    @Test
    void regulationFatigueRecovers() {
        assertThat(recovery("pool").recovered()).isTrue();
    }

    @Disabled("FINDING 1: the appraisal of one event stays the agent's current emotional state for ever. Ten hours "
            + "after the attack: peak emotion FEAR 0.95 (AppraisalTickParticipant.currentResult is never aged), the "
            + "prompt still carries the regulation wording, search-budget laterality is still 0.000 (pre-shock 0.075) "
            + "because SearchBudgetTickParticipant.threatIntensity reads the stale AVOIDANCE tendency, convergence "
            + "settles at 0.200 instead of 0.175, and the partner is still read as DISTRESSED (0.71). Mood, the "
            + "faster variable it fed, recovered in 70 minutes.")
    @Test
    void theEventStopsBeingTheCurrentStateAfterItHasPassed() {
        assertThat(recovery("peak_intensity").recovered()).as("felt emotion").isTrue();
        assertThat(recovery("sb_laterality").recovered()).as("laterality").isTrue();
        assertThat(recovery("prompt_mentions_regulation").recovered()).as("prompt").isTrue();
        assertThat(recovery("tom_distressed").recovered()).as("reading of the partner").isTrue();
    }

    @Disabled("FINDING 7: situational personality cannot engage. Being attacked with a weapon gives the STRESS detector "
            + "exogenous evidence 0.306, endogenous evidence 0.711, total 0.415 (shown in the output); threshold_on "
            + "is 0.50. 40% of the STRESS exogenous weight is caps_mediating, which no caller "
            + "of SituationalEvidence.builder() supplies, and the detector multiplies by exogenous evidence, so mood and "
            + "appraisal alone can never engage a mode. In every scenario of this module sit_stress, sit_flow and every "
            + "facet displacement stay 0.000.")
    @Test
    void anOverwhelmingThreatEngagesStressAndDisplacesTraits() {
        assertThat(rec.max("sit_stress", SHOCK, SHOCK + 10)).isGreaterThan(0.5);
        assertThat(rec.max("sit_anx_shift", SHOCK, SHOCK + 30)).isGreaterThan(0.0);
    }

    @Test
    void detectorEvidenceForTheRecord() {
        assertThat(detectionAtShock.exogenousEvidence().get(SituationalMode.STRESS)).isLessThanOrEqualTo(0.6);
        assertThat(detectionAtShock.isEngaged(SituationalMode.STRESS)).isFalse();
    }

    @Disabled("FINDING 1: a prospect held ten hours ago is still the prior. After the attack and 600 quiet minutes, "
            + "the next good exchange is appraised against the attack's FEAR as the held prospect "
            + "(ProspectEmotions.Prior.from(results.get(agentKey)) has no age limit), so it carries RELIEF (see output).")
    @Test
    void aFearFromTenHoursAgoIsNoLongerAProspect() {
        var q = pipeline(Profiles.NEUTRAL, null);
        q.step(AGENT, MINUTE, io.casehub.neocortex.cognition.longitudinal.Situations.same(
                io.casehub.neocortex.cognition.longitudinal.Situations.OVERWHELM,
                io.casehub.neocortex.cognition.longitudinal.Situations.T_OVERWHELM), "sam");
        for (int i = 0; i < 600; i++) {q.step(AGENT, MINUTE, null, null);}
        q.step(AGENT, MINUTE, io.casehub.neocortex.cognition.longitudinal.Situations.obs(
                io.casehub.neocortex.cognition.longitudinal.Situations.MILD_POS,
                io.casehub.neocortex.cognition.longitudinal.Situations.T_MILD_POS, 1), "sam");
        var types = q.appraisal().currentResult(AGENT, LongRunPipeline.TENANT).orElseThrow().emotions().stream()
                     .map(e -> e.type().name() + String.format(java.util.Locale.ROOT, "=%.3f", e.intensity())).toList();
        Report.println("S04 emotions of a good exchange 10 hours after the attack: " + types);
        assertThat(types).noneMatch(t -> t.startsWith("RELIEF"));
    }

    @Disabled("FINDING 18: mood history grows for ever after one event. The factory's mood persister (installed here "
            + "as CognitionCoreFactory installs it) stores a mood memory on every mood tick that changed anything; "
            + "exponential decay never lands exactly on the baseline, so after the attack one mood memory is written "
            + "every two minutes for the rest of the run: 1 before the event, 144 at +285 minutes, 302 at +600, while "
            + "|P| has been below 0.0001 since about +190 minutes.")
    @Test
    void moodHistoryStopsGrowingOnceMoodIsBack() {
        assertThat(rec.lastD("memories") - rec.d(SHOCK + 300, "memories")).isLessThan(5);
    }
}
