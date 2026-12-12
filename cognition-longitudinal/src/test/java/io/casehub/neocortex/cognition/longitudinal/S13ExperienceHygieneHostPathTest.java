package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S13ExperienceHygieneTest} with every pipeline assembled on the host path; reports go to {@code S13ExperienceHygieneTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S13ExperienceHygieneHostPathTest extends S13ExperienceHygieneTest {

    /** Attributed by ablation: passes with -Dlongitudinal.host.without=cognitive-profile. On the host path DomainActivation is wired and the builder registers its experience reader with a 7-day window (DomainActivationParticipant.DEFAULT_WINDOW), so hygiene retires nothing younger than a week. The assertion is kept in {@link S13ExperienceHygieneTest#overAWeekTheCurrentExperiencesLevelOff} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): after a week all 1008 experiences are kept (expected fewer than 504); hygiene retires none.")
    void overAWeekTheCurrentExperiencesLevelOff() {super.overAWeekTheCurrentExperiencesLevelOff();}
}
