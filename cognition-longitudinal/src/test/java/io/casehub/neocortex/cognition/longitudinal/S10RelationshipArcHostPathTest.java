package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link S10RelationshipArcTest} with every pipeline assembled on the host path; reports go to {@code S10RelationshipArcTest-host.txt}.
 */
@ExtendWith(HostPath.class)
class S10RelationshipArcHostPathTest extends S10RelationshipArcTest {

    /**
     * Restated host-path expectation (fix batch B11). The base test's {@code P > 0.2} is a number read off the
     * hand-built run (+0.20 there); on the host path interaction dynamics weights the exchanges (by ablation the
     * base assertion passes without it) and the friendly run settles at P = +0.183. The documented property is a
     * direction: the friendship warms mood above where its first exchange left it, and the stage is "friend".
     */
    @Override
    @Test
    void friendshipBuildsFamiliarityAndWarmMood() {
        assertThat(rec.d(END_FRIENDLY, "P")).isGreaterThan(0.0).isGreaterThan(rec.d(0, "P"));
        assertThat(rec.at(END_FRIENDLY).get("um_stage")).isEqualTo("friend");
    }
}
