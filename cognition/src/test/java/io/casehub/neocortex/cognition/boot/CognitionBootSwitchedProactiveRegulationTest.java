package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.ProactiveRegulation} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.ProactiveRegulation.class)
class CognitionBootSwitchedProactiveRegulationTest extends CognitionBootTest {}
