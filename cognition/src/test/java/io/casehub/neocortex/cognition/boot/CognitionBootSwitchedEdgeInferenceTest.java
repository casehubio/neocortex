package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.EdgeInference} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.EdgeInference.class)
class CognitionBootSwitchedEdgeInferenceTest extends CognitionBootTest {}
