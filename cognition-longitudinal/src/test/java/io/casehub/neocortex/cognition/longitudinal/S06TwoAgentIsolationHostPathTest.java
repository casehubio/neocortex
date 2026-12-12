package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S06TwoAgentIsolationTest} with every pipeline assembled on the host path; reports go to {@code S06TwoAgentIsolationTest-host.txt}. */
@ExtendWith(HostPath.class)
class S06TwoAgentIsolationHostPathTest extends S06TwoAgentIsolationTest {}
