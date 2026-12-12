package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S18OutcomeFeedbackTest} with every pipeline assembled on the host path; reports go to {@code S18OutcomeFeedbackTest-host.txt}. */
@ExtendWith(HostPath.class)
class S18OutcomeFeedbackHostPathTest extends S18OutcomeFeedbackTest {}
