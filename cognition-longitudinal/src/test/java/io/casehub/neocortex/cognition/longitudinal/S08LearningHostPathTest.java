package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.ExtendWith;

/** {@link S08LearningTest} with every pipeline assembled on the host path; reports go to {@code S08LearningTest-host.txt}. */
@ExtendWith(HostPath.class)
class S08LearningHostPathTest extends S08LearningTest {}
