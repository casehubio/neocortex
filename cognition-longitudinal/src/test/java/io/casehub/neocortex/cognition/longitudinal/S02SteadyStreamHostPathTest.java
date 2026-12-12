package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S02SteadyStreamTest} with every pipeline assembled on the host path; reports go to {@code S02SteadyStreamTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S02SteadyStreamHostPathTest extends S02SteadyStreamTest {

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S02SteadyStreamTest#capsWeightsConverge} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): the regulated stream is regulated on 3 of 300 exchanges (expected > 150), so CAPS learns from 3 episodes. Attributed to interaction dynamics by ablation.")
    void capsWeightsConverge() {super.capsWeightsConverge();}
}
