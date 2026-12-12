package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S01IdleTest} with every pipeline assembled on the host path; reports go to {@code S01IdleTest-host.txt}. */
@ExtendWith(HostPath.class)
class S01IdleHostPathTest extends S01IdleTest {}
