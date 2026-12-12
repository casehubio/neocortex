package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S12AnticipationTest} with every pipeline assembled on the host path; reports go to {@code S12AnticipationTest-host.txt}. */
@ExtendWith(HostPath.class)
class S12AnticipationHostPathTest extends S12AnticipationTest {}
