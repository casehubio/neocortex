package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S09ConsolidationTest} with every pipeline assembled on the host path; reports go to {@code S09ConsolidationTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S09ConsolidationHostPathTest extends S09ConsolidationTest {

    /**
     * A13, restated for the host path from the documented rule (cognitive-model rationale §9.6, reader table):
     * domain activation, wired on the host path, reads the agent's experiences of the last seven days, and the
     * builder registers that window as a reader; hygiene retires nothing a reader can still read. The 210
     * experiences span the seven simulated days, so none may be retired. The hand-built expectation still runs
     * in {@link S09ConsolidationTest}.
     */
    @Override
    @Test
    void theExperienceStoreDoesNotGrowWithoutBound() {
        org.assertj.core.api.Assertions.assertThat(withoutHygiene.lastD("experiences")).isEqualTo(DAYS * PER_DAY);
        org.assertj.core.api.Assertions.assertThat(rec.lastD("retired")).as("inside the domain-activation window").isZero();
        org.assertj.core.api.Assertions.assertThat(rec.lastD("experiences")).isEqualTo(DAYS * PER_DAY);
    }
}
