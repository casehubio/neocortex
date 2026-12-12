package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.situational.DetectionResult;
import io.casehub.neocortex.cognition.situational.SituationalDetector;
import io.casehub.neocortex.cognition.situational.SituationalEvidence;
import io.casehub.neocortex.cognition.situational.SituationalMode;
import io.casehub.neocortex.cognition.situational.SituationalPersonalityConfigLoader;
import org.junit.jupiter.api.BeforeAll;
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
        // The host-path subclass runs this again in the same JVM; without the clear it would append to (and
        // its tests would read back) the hand-built run's recoveries.
        recoveries.clear();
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
        var settled = p.core.settlementParticipant() != null
                ? p.core.settlementParticipant().currentSettlement(AGENT, LongRunPipeline.TENANT)
                : java.util.Optional.<io.casehub.neocortex.cognition.settlement.TickCapsSettlement>empty();
        var evidence = SituationalEvidence.builder()
                .capsMediating(settled.map(s -> s.activations()).orElse(java.util.Map.of()))
                .capsRest(settled.map(s -> s.rest()).orElse(java.util.Map.of()))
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

    // Was finding 2 of the audit; fixed by letting the pool recover with the clock.
    @Test
    void regulationFatigueRecovers() {
        assertThat(recovery("pool").recovered()).isTrue();
    }

    // Was finding 1 of the audit; fixed by fading the last appraisal with time.
    @Test
    void theEventStopsBeingTheCurrentStateAfterItHasPassed() {
        assertThat(recovery("peak_intensity").recovered()).as("felt emotion").isTrue();
        assertThat(recovery("sb_laterality").recovered()).as("laterality").isTrue();
        assertThat(recovery("prompt_mentions_regulation").recovered()).as("prompt").isTrue();
        // With no new observation the reading relaxes to not knowing: a third on each state.
        assertThat(rec.lastD("tom_distressed")).as("reading of the partner")
                .isCloseTo(1.0 / 3.0, org.assertj.core.data.Offset.offset(0.02));
    }

    // Was finding 7 of the audit; fixed by handing the detector the agent's own CAPS network settled on
    // the situation (the settle regulation already makes), so the caps_mediating evidence exists.
    @Test
    void anOverwhelmingThreatEngagesStressAndDisplacesTraits() {
        assertThat(rec.max("sit_stress", SHOCK, SHOCK + 10)).isGreaterThan(0.5);
        assertThat(rec.max("sit_anx_shift", SHOCK, SHOCK + 30)).isGreaterThan(0.0);
    }

    // Changed with finding 7: this recorded that the detector could not engage (exogenous evidence at
    // most 0.6, not engaged). With the CAPS mediating evidence supplied it records that the attack
    // engages STRESS on its own evidence: exogenous 0.306 -> 0.503, total 0.415 -> 0.674.
    @Test
    void detectorEvidenceForTheRecord() {
        assertThat(detectionAtShock.exogenousEvidence().get(SituationalMode.STRESS)).isGreaterThan(0.4);
        assertThat(detectionAtShock.isEngaged(SituationalMode.STRESS)).isTrue();
    }

    @Test
    void stressReleasesWithTime() {
        assertThat(rec.d(SHOCK + 120, "sit_stress")).as("STRESS two hours after the attack").isEqualTo(0.0);
        // The trait displacement returns on the integrator's own 6-hour constant (DynamicsConfig.tauReturn).
        double peak = rec.max("sit_anx_shift", SHOCK, SHOCK + 60);
        assertThat(rec.d(SHOCK + 360, "sit_anx_shift")).as("anxiousness shift six hours after").isLessThan(peak / 2);
        assertThat(rec.d(SHOCK + 600, "sit_anx_shift")).isLessThan(rec.d(SHOCK + 300, "sit_anx_shift"));
    }

    // Was finding 1 of the audit; fixed by fading the last appraisal with time.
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

    // Was finding 18 of the audit; fixed by recording mood history only when mood has moved.
    @Test
    void moodHistoryStopsGrowingOnceMoodIsBack() {
        assertThat(rec.lastD("memories") - rec.d(SHOCK + 300, "memories")).isLessThan(5);
    }
}
