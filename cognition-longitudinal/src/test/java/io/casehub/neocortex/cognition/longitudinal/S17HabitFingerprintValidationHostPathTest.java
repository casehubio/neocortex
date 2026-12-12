package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S17HabitFingerprintValidationTest} with every pipeline assembled on the host path; reports go to {@code S17HabitFingerprintValidationTest-host.txt}. */
@ExtendWith(HostPath.class)
class S17HabitFingerprintValidationHostPathTest extends S17HabitFingerprintValidationTest {}
