package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S13ExperienceHygieneTest} with every pipeline assembled on the host path; reports go to {@code S13ExperienceHygieneTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S13ExperienceHygieneHostPathTest extends S13ExperienceHygieneTest {

    /**
     * A13, restated for the host path from the documented rule (cognitive-model rationale §9.6, reader table):
     * on the host path DomainActivation is wired, and its participant reads the agent's experiences of the last
     * seven days (DomainActivationParticipant.DEFAULT_WINDOW, the query's since); the builder registers that
     * window as a reader, and hygiene retires nothing a reader can still read. The run spans exactly one week,
     * so every experience is inside the window and none may be retired. The window equals what the reader
     * queries (it does not over-claim), so this is the expected host-path outcome, not a defect. The
     * hand-built expectation (fewer than half kept) still runs in {@link S13ExperienceHygieneTest}.
     */
    @Override
    @Test
    void overAWeekTheCurrentExperiencesLevelOff() {
        int week = 7 * 24 * 6;
        org.assertj.core.api.Assertions.assertThat(longOff.finalCount()).isEqualTo(week);
        org.assertj.core.api.Assertions.assertThat(longOn.retired()).as("inside the domain-activation window").isZero();
        org.assertj.core.api.Assertions.assertThat(longOn.finalCount()).isEqualTo(week);
    }
}
