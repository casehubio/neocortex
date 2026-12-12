package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link S03AlternatingTest} with every pipeline assembled on the host path; reports go to {@code S03AlternatingTest-host.txt}.
 */
@ExtendWith(HostPath.class)
class S03AlternatingHostPathTest extends S03AlternatingTest {

    /**
     * Restated host-path expectation (fix batch B11). On the host path interaction dynamics is wired (by ablation
     * the base assertion passes without it). Its documented rule: irritation accrues only from provoking acts
     * ({@code I += g·p·(1 − I)^k}, InteractionDynamics), praise carries no provocation and does not lower it (it
     * decays with time), and persisting irritation sets a standing mood bias with pleasure down. So equal and
     * opposite events no longer balance: the dismissals leave a residue the praise does not undo, and mean
     * pleasure over the alternating stream is below zero (-0.166 on this run). The mood still comes back once the
     * stream ends ({@link #moodAndDrivesComeBackWhenTheStreamEnds}, unchanged).
     */
    @Override
    @Test
    void equalAndOppositeEventsBalance() {
        assertThat(rec.mean("P", 0, STREAM)).as("mean pleasure over the stream").isLessThan(0.0);
    }
}
