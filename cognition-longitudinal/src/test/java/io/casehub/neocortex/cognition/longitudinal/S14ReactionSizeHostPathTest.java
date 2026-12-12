package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S14ReactionSizeTest} with every pipeline assembled on the host path; reports go to {@code S14ReactionSizeTest-host.txt}. */
@ExtendWith(HostPath.class)
class S14ReactionSizeHostPathTest extends S14ReactionSizeTest {}
