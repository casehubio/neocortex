package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.HygieneAdaptation} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.HygieneAdaptation.class)
class CognitionBootSwitchedHygieneAdaptationTest extends CognitionBootTest {}
