package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S04ShockRecoveryTest} with every pipeline assembled on the host path; reports go to {@code S04ShockRecoveryTest-host.txt}. */
@ExtendWith(HostPath.class)
class S04ShockRecoveryHostPathTest extends S04ShockRecoveryTest {}
