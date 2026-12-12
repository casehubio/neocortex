package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * {@link S10bRelationshipHistoryOnceTest} with every pipeline assembled on the host path; reports go to {@code S10bRelationshipHistoryOnceTest-host.txt}.
 *
 * <p>Restated host-path expectations (fix batch B11). The base tests put the scripted repair size (0.60) into the
 * trust and wariness formulas. On the host path interaction dynamics changes the appraised size of the act (by
 * ablation: with {@code -Dlongitudinal.host.without=interaction-dynamics} the base assertions pass), so the
 * scripted size is not the size the update used. The documented rule is the same on both paths:
 * {@code Δtrust = FORMATION_GAIN · rate · size · (1 − t)}, times {@code (1 − w)} only when the strategy is not
 * declared relationship-aware, and {@code w' = w · (1 − WARINESS_HEALING · size)}. Here the size is the one the run
 * used, recovered from the declared arm's trust gain, and the rule is checked with it.
 */
@ExtendWith(HostPath.class)
class S10bRelationshipHistoryOnceHostPathTest extends S10bRelationshipHistoryOnceTest {

    /** The act size the declared arm's first repair was updated with (no wariness discount in that arm). */
    static double appraisedSize() {
        double t0 = aware.d(FIRST_REPAIR - 1, "um_trust");
        return (aware.d(FIRST_REPAIR, "um_trust") - t0) / (RelationalTrust.FORMATION_GAIN * rate * (1 - t0));
    }

    /** Not declared: the same act size, discounted once by wariness. */
    @Override
    @Test
    void notDeclaredDiscountsTheRepairByWarinessAsBefore() {
        double t0 = plain.d(FIRST_REPAIR - 1, "um_trust"), w0 = plain.d(FIRST_REPAIR - 1, "um_wariness");
        assertThat(w0).isGreaterThan(0.3);
        double size = appraisedSize();
        assertThat(size).isGreaterThan(0.0);
        double expected = t0 + RelationalTrust.FORMATION_GAIN * rate * size * (1 - w0) * (1 - t0);
        assertThat(plain.d(FIRST_REPAIR, "um_trust")).isCloseTo(expected, within(1e-9));
    }

    /** Declared: the plain arm's act size with its wariness discount taken out, never discounted again. */
    @Override
    @Test
    void declaredGivesTheRepairItsUndiscountedGainOnTheAppraisedSize() {
        double pt0 = plain.d(FIRST_REPAIR - 1, "um_trust"), pw0 = plain.d(FIRST_REPAIR - 1, "um_wariness");
        double plainSize = (plain.d(FIRST_REPAIR, "um_trust") - pt0)
                           / (RelationalTrust.FORMATION_GAIN * rate * (1 - pw0) * (1 - pt0));
        double t0 = aware.d(FIRST_REPAIR - 1, "um_trust"), w0 = aware.d(FIRST_REPAIR - 1, "um_wariness");
        assertThat(w0).isGreaterThan(0.3);
        double undiscounted = t0 + RelationalTrust.FORMATION_GAIN * rate * plainSize * (1 - t0);
        double discounted = t0 + RelationalTrust.FORMATION_GAIN * rate * plainSize * (1 - w0) * (1 - t0);
        assertThat(aware.d(FIRST_REPAIR, "um_trust")).isCloseTo(undiscounted, within(1e-9))
                                                    .isNotCloseTo(discounted, within(1e-6));
    }

    /** Identical through the betrayal; wariness heals by the rule on the act size the run used. */
    @Override
    @Test
    void theBuildAndTheBetrayalAreTheSameEitherWay() {
        for (int i = 0; i <= ARC_BETRAYAL; i++) {
            assertThat(aware.d(i, "um_trust")).as("row %d", i).isEqualTo(plain.d(i, "um_trust"));
            assertThat(aware.d(i, "um_wariness")).as("row %d", i).isEqualTo(plain.d(i, "um_wariness"));
        }
        assertThat(aware.d(FIRST_REPAIR, "um_wariness")).isCloseTo(
                aware.d(FIRST_REPAIR - 1, "um_wariness") * (1 - RelationalTrust.WARINESS_HEALING * appraisedSize()), within(1e-9));
    }
}
