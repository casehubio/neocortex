package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S05RepetitionTest} with every pipeline assembled on the host path; reports go to {@code S05RepetitionTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S05RepetitionHostPathTest extends S05RepetitionTest {

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S05RepetitionTest#theRepeatedResponseHabituates} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): the 50th repeated insult is felt at 0.4976 (expected < 0.02; first 0.48). With interaction dynamics the repeated insult sensitises instead of habituating, as S05b documents for the wired case.")
    void theRepeatedResponseHabituates() {super.theRepeatedResponseHabituates();}

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S05RepetitionTest#theNeutralEventRaisesNothing} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): all 50 insults are regulated (expected fewer than 50), because none habituates below regulation's target.")
    void theNeutralEventRaisesNothing() {super.theNeutralEventRaisesNothing();}

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S05RepetitionTest#regulationEffortFollowsTheEmotion} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): regulation effort on the 50th insult is 0.1404 (expected < 0.0321, a quarter of the first), because the insult is still felt.")
    void regulationEffortFollowsTheEmotion() {super.regulationEffortFollowsTheEmotion();}
}
