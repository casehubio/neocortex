package io.casehub.neocortex.cognition.boot;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

/** {@link CognitionBootTest} with {@link CognitionBootTest.Habit} switched. */
@QuarkusTest
@TestProfile(CognitionBootTest.Habit.class)
class CognitionBootSwitchedHabitTest extends CognitionBootTest {}
