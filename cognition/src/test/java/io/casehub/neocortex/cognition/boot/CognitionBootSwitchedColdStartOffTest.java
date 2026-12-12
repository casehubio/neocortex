package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.ColdStartOff} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.ColdStartOff.class)
class CognitionBootSwitchedColdStartOffTest extends CognitionBootTest {}
