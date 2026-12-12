package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.BeliefRevisionOff} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.BeliefRevisionOff.class)
class CognitionBootSwitchedBeliefRevisionOffTest extends CognitionBootTest {}
