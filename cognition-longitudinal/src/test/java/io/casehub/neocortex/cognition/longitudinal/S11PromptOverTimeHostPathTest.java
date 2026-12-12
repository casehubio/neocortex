package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S11PromptOverTimeTest} with every pipeline assembled on the host path; reports go to {@code S11PromptOverTimeTest-host.txt}. */
@ExtendWith(HostPath.class)
class S11PromptOverTimeHostPathTest extends S11PromptOverTimeTest {}
