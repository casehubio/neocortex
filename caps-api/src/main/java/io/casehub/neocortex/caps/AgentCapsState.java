package io.casehub.neocortex.caps;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * One agent's learned CAPS state: connection weight overlays, node states and the generation the
 * compare-and-set in {@link CapsEngine#saveState} works on.
 *
 * <p>Both maps are held sorted by key. Anything that iterates them (a weight sum, a summary, a
 * save point) then visits the entries in the same order in every run and every JVM; with the
 * {@code Map.copyOf} maps used before, iteration order changed from one JVM to the next, and a sum
 * over the weights differed in its last bits between two runs of the same build.
 */
public record AgentCapsState(
    String agentId,
    String tenantId,
    long generation,
    Map<String, ConnectionWeight> weights,
    Map<String, NodeState> nodeStates
) {
    public AgentCapsState {
        weights = sorted(weights);
        nodeStates = sorted(nodeStates);
    }

    private static <V> Map<String, V> sorted(Map<String, V> map) {
        if (map == null) {return null;}
        if (map instanceof SortedView<?>) {return map;}
        return new SortedView<>(new TreeMap<>(Map.copyOf(map)));
    }

    /** An unmodifiable sorted map; marked so that re-wrapping an already sorted map is free. */
    private static final class SortedView<V> extends java.util.AbstractMap<String, V> {
        private final Map<String, V> delegate;

        SortedView(TreeMap<String, V> map) {
            this.delegate = Collections.unmodifiableMap(map);
        }

        @Override public java.util.Set<Entry<String, V>> entrySet() {return delegate.entrySet();}

        @Override public V get(Object key) {return delegate.get(key);}

        @Override public boolean containsKey(Object key) {return delegate.containsKey(key);}

        @Override public int size() {return delegate.size();}
    }
}
