package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S07bSustainedProvocationTest} with every pipeline assembled on the host path; reports go to {@code S07bSustainedProvocationTest-host.txt}. */
@ExtendWith(HostPath.class)
class S07bSustainedProvocationHostPathTest extends S07bSustainedProvocationTest {}
