package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.DissonanceOff} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.DissonanceOff.class)
class CognitionBootSwitchedDissonanceOffTest extends CognitionBootTest {}
