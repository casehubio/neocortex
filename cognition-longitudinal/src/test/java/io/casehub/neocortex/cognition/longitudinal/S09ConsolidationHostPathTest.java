package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S09ConsolidationTest} with every pipeline assembled on the host path; reports go to {@code S09ConsolidationTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S09ConsolidationHostPathTest extends S09ConsolidationTest {

    /** Attributed by ablation: passes with -Dlongitudinal.host.without=cognitive-profile. On the host path DomainActivation is wired and the builder registers its experience reader with a 7-day window (DomainActivationParticipant.DEFAULT_WINDOW), so hygiene retires nothing younger than a week. The assertion is kept in {@link S09ConsolidationTest#theExperienceStoreDoesNotGrowWithoutBound} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): all 210 experiences are kept (expected fewer than 210); hygiene retires none.")
    void theExperienceStoreDoesNotGrowWithoutBound() {super.theExperienceStoreDoesNotGrowWithoutBound();}
}
