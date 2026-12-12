package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S07PersonalityContrastTest} with every pipeline assembled on the host path; reports go to {@code S07PersonalityContrastTest-host.txt}. */
@ExtendWith(HostPath.class)
class S07PersonalityContrastHostPathTest extends S07PersonalityContrastTest {}
