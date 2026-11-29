package io.casehub.neocortex.memory.cbr;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Unmodifiable, null-hostile copies sorted by key. CBR values hold their feature, weight and filter
 * maps this way so that anything iterating them (the similarity scorer's weighted sum, a save
 * point) visits the entries in the same order in every run and every JVM; {@code Map.copyOf} iterates
 * in an order salted per JVM.
 */
final class StableMaps {

    private StableMaps() {}

    static <V> Map<String, V> sorted(Map<String, V> map) {
        return Collections.unmodifiableMap(new TreeMap<>(Map.copyOf(map)));
    }
}
