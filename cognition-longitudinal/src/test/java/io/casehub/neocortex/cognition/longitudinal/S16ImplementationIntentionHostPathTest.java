package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S16ImplementationIntentionTest} with every pipeline assembled on the host path; reports go to {@code S16ImplementationIntentionTest-host.txt}. */
@ExtendWith(HostPath.class)
class S16ImplementationIntentionHostPathTest extends S16ImplementationIntentionTest {}
