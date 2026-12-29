package io.casehub.neocortex.cognition.ambivalence;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AmbivalenceComputationTest {

    @Test void intensityOfTypicalPad() {
        double result = AmbivalenceComputation.intensity(0.7, 0.8, 0.5);
        assertEquals(1.175, result, 0.001);
    }

    @Test void intensityOfAllNulls() {
        assertEquals(0.0, AmbivalenceComputation.intensity(null, null, null));
    }

    @Test void intensityOfSingleDimension() {
        assertEquals(0.5, AmbivalenceComputation.intensity(0.5, null, null), 0.001);
    }

    @Test void griffinBalancedStrong() {
        assertEquals(1.0, AmbivalenceComputation.griffinAmbivalence(1.0, 1.0), 0.001);
    }

    @Test void griffinOnePoleZero() {
        double result = AmbivalenceComputation.griffinAmbivalence(0.8, 0.0);
        assertEquals(-0.4, result, 0.001);
    }

    @Test void griffinImbalanced() {
        double result = AmbivalenceComputation.griffinAmbivalence(1.0, 0.3);
        assertEquals(-0.05, result, 0.001);
    }

    @Test void griffinBothZero() {
        assertEquals(0.0, AmbivalenceComputation.griffinAmbivalence(0.0, 0.0), 0.001);
    }

    @Test void darwinPublishingAmbivalence() {
        double approach = AmbivalenceComputation.intensity(0.7, 0.8, 0.5);
        double avoidance = AmbivalenceComputation.intensity(-0.4, 0.7, -0.3);
        double ambivalence = AmbivalenceComputation.griffinAmbivalence(approach, avoidance);
        assertTrue(ambivalence > 0.6, "Publishing ambivalence should be strong");
    }

    @Test void darwinEmmaAmbivalence() {
        double approach = AmbivalenceComputation.intensity(0.8, 0.4, 0.3);
        double avoidance = AmbivalenceComputation.intensity(-0.5, 0.5, -0.4);
        double ambivalence = AmbivalenceComputation.griffinAmbivalence(approach, avoidance);
        assertTrue(ambivalence > 0.6, "Emma ambivalence should be strong");
    }
}
