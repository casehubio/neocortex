package io.casehub.neocortex.cognition.ambivalence;

import io.casehub.neocortex.cognition.dissonance.TensionSnapshot;
import io.casehub.neocortex.cognition.prompt.BlockTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AmbivalencePromptSectionTest {

    private static final AmbivalenceRenderingConfig CONFIG =
        new AmbivalenceRenderingConfig(0.3, 3);

    @Test void rendersApproachVsAvoidance() {
        var snapshot = ambivalenceSnapshot(
            "Scientific ambition", "Fear of backlash",
            0.7, "publishing");
        var section = new AmbivalencePromptSection(List.of(snapshot), CONFIG);
        String result = section.render(null);
        assertNotNull(result);
        assertTrue(result.contains("torn"));
        assertTrue(result.contains("Scientific ambition"));
        assertTrue(result.contains("Fear of backlash"));
    }

    @Test void returnsNullWhenEmpty() {
        var section = new AmbivalencePromptSection(List.of(), CONFIG);
        assertNull(section.render(null));
    }

    @Test void filtersNonAmbivalenceTypes() {
        var snapshot = new TensionSnapshot(
            null, "belief-belief",
            "a", "b", "text-a", "text-b",
            0.8, "reasoning", Map.of(), Map.of());
        var section = new AmbivalencePromptSection(List.of(snapshot), CONFIG);
        assertNull(section.render(null));
    }

    @Test void respectsRenderingThreshold() {
        var weak = ambivalenceSnapshot("approach", "avoidance", 0.1, "entity");
        var section = new AmbivalencePromptSection(List.of(weak), CONFIG);
        assertNull(section.render(null));
    }

    @Test void limitsToMaxRendered() {
        var s1 = ambivalenceSnapshot("a1", "v1", 0.8, "e1");
        var s2 = ambivalenceSnapshot("a2", "v2", 0.7, "e2");
        var s3 = ambivalenceSnapshot("a3", "v3", 0.6, "e3");
        var s4 = ambivalenceSnapshot("a4", "v4", 0.5, "e4");
        var section = new AmbivalencePromptSection(List.of(s1, s2, s3, s4), CONFIG);
        String result = section.render(null);
        assertNotNull(result);
        assertFalse(result.contains("a4"), "Fourth item should be excluded by maxRendered=3");
    }

    @Test void strongAmbivalenceAddsUnresolvedSuffix() {
        var strong = ambivalenceSnapshot("approach", "avoidance", 0.75, "publishing");
        var section = new AmbivalencePromptSection(List.of(strong), CONFIG);
        String result = section.render(null);
        assertTrue(result.contains("deep and unresolved"));
    }

    @Test void blockTagIsAmbivalence() {
        var section = new AmbivalencePromptSection(List.of(), CONFIG);
        assertEquals(BlockTag.AMBIVALENCE, section.blockTag());
    }

    @Test void sortsStrongestFirst() {
        var weaker = ambivalenceSnapshot("weaker-a", "weaker-v", 0.4, "e1");
        var stronger = ambivalenceSnapshot("stronger-a", "stronger-v", 0.9, "e2");
        var section = new AmbivalencePromptSection(List.of(weaker, stronger), CONFIG);
        String result = section.render(null);
        int strongerPos = result.indexOf("stronger-a");
        int weakerPos = result.indexOf("weaker-a");
        assertTrue(strongerPos < weakerPos, "Stronger ambivalence should render first");
    }

    private static TensionSnapshot ambivalenceSnapshot(String approach, String avoidance,
                                                        double strength, String subject) {
        return new TensionSnapshot(
            null, "approach-avoidance",
            "stance-a", "stance-v",
            approach, avoidance,
            strength, "Approach/avoidance ambivalence toward " + subject,
            Map.of(), Map.of());
    }
}
