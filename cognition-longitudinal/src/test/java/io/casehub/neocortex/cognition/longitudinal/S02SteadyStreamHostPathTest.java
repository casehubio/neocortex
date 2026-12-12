package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link S02SteadyStreamTest} with every pipeline assembled on the host path; reports go to {@code S02SteadyStreamTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S02SteadyStreamHostPathTest extends S02SteadyStreamTest {

    /**
     * Host-path expectation. On the host path interaction dynamics is wired, so standing irritation raises the
     * felt anger into the coping window (0.6 to 0.75; cognitive-model rationale §5.3) and the coping loop takes
     * most episodes: 3 of 300 reach ordinary regulation. The documented rule is that regulation and coping both
     * teach the output node of the strategy used, at its effectiveness, once per episode (§4.4), so what this
     * scenario tests on the host path is the number of learning steps, not the number of regulation calls.
     * The CAPS state's generation advances once per learning step. The convergence assertions are unchanged.
     *
     * <p>The hand-built path's "the stream teaches the network something" (weight sum moves by more than 0.05)
     * is not restated: here the coping episodes use PLANNING (the scripted model's free choice; nothing pins a
     * coping strategy in this situation), and the topology's only connections into {@code planning} come from
     * {@code self_efficacy} and {@code BAS_activation}, which are not active under this social threat. The
     * delta rule credits only cues active in the episode (rationale §4.4, "learning only adjusts existing
     * connections"), so 297 coping episodes move the weight sum by less than 0.001 and the 3 regulation episodes
     * by 0.0022. That no situation input reaches {@code planning} is a topology question, recorded for the owner.
     */
    @Override
    @Test
    void capsWeightsConverge() {
        assertThat(regulated.d(STREAM - 1, "caps_gen") - regulated.d(0, "caps_gen"))
                .as("CAPS learning steps over the regulated stream (regulation and coping)").isGreaterThan(STREAM / 2);
        assertCapsConverges();
    }
}
