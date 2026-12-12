package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S15HabitDynamicsTest} with every pipeline assembled on the host path; reports go to {@code S15HabitDynamicsTest-host.txt}. */
@ExtendWith(HostPath.class)
class S15HabitDynamicsHostPathTest extends S15HabitDynamicsTest {}
