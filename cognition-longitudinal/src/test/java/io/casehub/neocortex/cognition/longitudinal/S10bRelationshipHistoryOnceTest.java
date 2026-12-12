package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Duration;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Fix 3b: relationship history acts on one act once. The S10 arc twice on the same scripted vectors: once with
 * the appraisal strategy as the harness builds it (not declared relationship-aware: wariness discounts each good
 * exchange, as before), once with the same strategy declared relationship-aware (as the production default bean
 * is), where the appraised size of the act already carries the history and wariness does not discount it again.
 * The scripted vectors do not read the prompt, so the declared run is not realistic about sizes; it checks the
 * mechanics only: which discount is applied, never both.
 */
class S10bRelationshipHistoryOnceTest {

    static Recorder plain, aware;
    static double rate;
    static final int FIRST_REPAIR = ARC_APOLOGY + 1;
    /** The scripted repair act's conduciveness ({@code Situations.REPAIR}), the size trust is updated by. */
    static final double REPAIR_SIZE = 0.60;

    static Recorder run(boolean declared) {
        var p = pipeline(Profiles.NEUTRAL, null);
        // On the host path the default strategy is already declared relationship-aware (the factory's), so
        // the plain arm sets the undeclared one explicitly: the A/B is this scenario's, on both paths.
        if (declared || p.hostPath) {
            AppraisalTickParticipant participant = p.appraisal();
            var strategy = new LlmAppraisalStrategy(p.model.pipeline(), declared);
            if (p.hostPath) {strategy.setClock(p.clock);}
            set(participant, "appraisalStrategy", strategy);
        }
        rate = p.defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT).socialCognition().trustFormationRate();
        var rec = new Recorder(declared ? "s10b-aware" : "s10b-plain");
        var stream = arc();
        for (int i = 0; i < ARC_END; i++) {
            String o = stream.apply(i);
            p.step(AGENT, Duration.ofMinutes(2), o, o != null ? "sam" : null);
            rec.add(p.snapshot(AGENT, "sam"));
        }
        return rec;
    }

    @BeforeAll
    static void runBoth() {
        plain = run(false);
        aware = run(true);
        Report.println("S10b first repair: plain trust " + plain.d(FIRST_REPAIR - 1, "um_trust") + " -> "
                       + plain.d(FIRST_REPAIR, "um_trust") + "; declared " + aware.d(FIRST_REPAIR - 1, "um_trust")
                       + " -> " + aware.d(FIRST_REPAIR, "um_trust") + "; wariness " + aware.d(FIRST_REPAIR - 1, "um_wariness"));
    }

    @Test
    void notDeclaredDiscountsTheRepairByWarinessAsBefore() {
        double t0 = plain.d(FIRST_REPAIR - 1, "um_trust"), w0 = plain.d(FIRST_REPAIR - 1, "um_wariness");
        assertThat(w0).isGreaterThan(0.3);
        double expected = t0 + RelationalTrust.FORMATION_GAIN * rate * REPAIR_SIZE * (1 - w0) * (1 - t0);
        assertThat(plain.d(FIRST_REPAIR, "um_trust")).isCloseTo(expected, within(1e-9));
    }

    @Test
    void declaredGivesTheRepairItsUndiscountedGainOnTheAppraisedSize() {
        double t0 = aware.d(FIRST_REPAIR - 1, "um_trust"), w0 = aware.d(FIRST_REPAIR - 1, "um_wariness");
        assertThat(w0).isGreaterThan(0.3);
        double undiscounted = t0 + RelationalTrust.FORMATION_GAIN * rate * REPAIR_SIZE * (1 - t0);
        double discounted = t0 + RelationalTrust.FORMATION_GAIN * rate * REPAIR_SIZE * (1 - w0) * (1 - t0);
        assertThat(aware.d(FIRST_REPAIR, "um_trust")).isCloseTo(undiscounted, within(1e-9))
                                                    .isNotCloseTo(discounted, within(1e-6));
    }

    @Test
    void theBuildAndTheBetrayalAreTheSameEitherWay() {
        // While wariness is zero the declaration changes nothing; the loss side never changes.
        for (int i = 0; i <= ARC_BETRAYAL; i++) {
            assertThat(aware.d(i, "um_trust")).as("row %d", i).isEqualTo(plain.d(i, "um_trust"));
            assertThat(aware.d(i, "um_wariness")).as("row %d", i).isEqualTo(plain.d(i, "um_wariness"));
        }
        // the betrayal is still remembered: wariness heals the same way on both paths
        assertThat(aware.d(FIRST_REPAIR, "um_wariness")).isCloseTo(
                aware.d(FIRST_REPAIR - 1, "um_wariness") * (1 - RelationalTrust.WARINESS_HEALING * REPAIR_SIZE), within(1e-9));
    }

    @Test
    void repairIsStillSlowerThanTheOriginalBuildWhenDeclared() {
        // With one discount, repair still ends below the trust the build reached on these vectors: the repair act
        // and the friendly one are both 0.60 since the re-basing, so the scripted repair is not smaller per act.
        // With a real model that reads the relationship the appraised size is smaller (follow-up wording run).
        double buildGain = aware.d(1, "um_trust") - aware.d(0, "um_trust");
        double repairGain = aware.d(FIRST_REPAIR, "um_trust") - aware.d(FIRST_REPAIR - 1, "um_trust");
        assertThat(repairGain).isGreaterThan(0.0);
        assertThat(aware.d(ARC_END - 1, "um_trust")).isLessThan(aware.d(ARC_FRIENDLY_END - 1, "um_trust"));
        assertThat(buildGain).isGreaterThan(0.0);
    }

    static void set(Object target, String name, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
