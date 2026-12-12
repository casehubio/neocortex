package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.LlmGoalsOff} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.LlmGoalsOff.class)
class CognitionBootSwitchedLlmGoalsOffTest extends CognitionBootTest {}
