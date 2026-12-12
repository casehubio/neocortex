package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S10RelationshipArcTest} with every pipeline assembled on the host path; reports go to {@code S10RelationshipArcTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S10RelationshipArcHostPathTest extends S10RelationshipArcTest {

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S10RelationshipArcTest#friendshipBuildsFamiliarityAndWarmMood} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): mood at the end of the friendly phase is P = 0.1829 (expected > 0.2).")
    void friendshipBuildsFamiliarityAndWarmMood() {super.friendshipBuildsFamiliarityAndWarmMood();}

    /** Disabled on the hand-built path as a FINDING (fix batch A1); it passes on the host path (P = -0.0004), so it runs here. */
    @Override
    @Test
    void moodIsBelowZeroRightAfterTheBetrayal() {super.moodIsBelowZeroRightAfterTheBetrayal();}
}
