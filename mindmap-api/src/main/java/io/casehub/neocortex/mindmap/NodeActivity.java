package io.casehub.neocortex.mindmap;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Property conventions that record how a node has been used since it was created, and the
 * helpers that read them. Confidence decay reads these to model forgetting by disuse.
 *
 * <ul>
 *   <li>{@link #LAST_OBSERVED} / {@link #OBSERVATION_COUNT}: the node was re-observed (an
 *       extraction re-mentioned it, a goal made progress).</li>
 *   <li>{@link #LAST_ACCESSED} / {@link #STORAGE_STRENGTH}: the node was retrieved, flushed by
 *       the access-frequency consolidation phase.</li>
 *   <li>{@link #LAST_PROGRESS}: a goal's last recorded progress event.</li>
 * </ul>
 *
 * <p>Bjork &amp; Bjork's (1992) new theory of disuse separates retrieval strength (current
 * accessibility, which falls with time since last use) from storage strength (how well
 * learned, which only grows with use and slows the loss of retrieval strength). The latest
 * of these timestamps is the "last use"; the counts are the storage strength.
 */
public final class NodeActivity {

    public static final String LAST_OBSERVED     = "lastObserved";
    public static final String OBSERVATION_COUNT = "observationCount";
    public static final String LAST_ACCESSED     = "lastAccessed";
    public static final String STORAGE_STRENGTH  = "storageStrength";
    public static final String LAST_PROGRESS     = "last-progress-at";

    private NodeActivity() {}

    /**
     * Update that records a re-observation at {@code at}: sets {@link #LAST_OBSERVED} and
     * increments {@link #OBSERVATION_COUNT}.
     */
    public static NodeUpdate observed(MindMapNode node, Instant at) {
        int count = parseInt(node.properties().get(OBSERVATION_COUNT));
        return NodeUpdate.empty().withPropertiesToSet(Map.of(
                LAST_OBSERVED, at.toString(),
                OBSERVATION_COUNT, String.valueOf(count + 1)));
    }

    /** Latest of the activity timestamps, or {@code null} when the node has none. */
    public static Instant lastActivity(Map<String, String> properties) {
        Instant latest = null;
        for (String key : new String[]{LAST_OBSERVED, LAST_ACCESSED, LAST_PROGRESS}) {
            Instant t = parseInstant(properties.get(key));
            if (t != null && (latest == null || t.isAfter(latest))) {latest = t;}
        }
        return latest;
    }

    /** Storage strength: retrievals plus re-observations, never negative. */
    public static int storageStrength(Map<String, String> properties) {
        return Math.max(0, parseInt(properties.get(STORAGE_STRENGTH)))
               + Math.max(0, parseInt(properties.get(OBSERVATION_COUNT)));
    }

    private static int parseInt(String value) {
        if (value == null) {return 0;}
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {return null;}
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
