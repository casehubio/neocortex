package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.SocialRegulationOff} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.SocialRegulationOff.class)
class CognitionBootSwitchedSocialRegulationOffTest extends CognitionBootTest {}
