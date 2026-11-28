package io.casehub.neocortex.cognition.longitudinal;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Counts the elements held in every map and collection field of the pipeline's components, so a scenario
 * can tell whether any per-agent, per-stimulus or per-event state grows without bound. Nested maps one
 * level down are counted too (a per-agent map of per-stimulus maps grows in the inner map).
 */
public final class StateCensus {

    private StateCensus() {}

    public static Map<String, Integer> take(LongRunPipeline p) {
        var roots = new ArrayList<Object>(List.of(p.core, p.pool, p.caps, p.mood, p.drives, p.userModel,
                p.mentalModel, p.strategy, p.narrative, p.goals, p.curiosity, p.personalityState,
                p.memory, p.mindMap, p.cbr));
        addIfPresent(roots, p.core.appraisalParticipant());
        addIfPresent(roots, p.core.regulationParticipant());
        addIfPresent(roots, p.core.searchBudgetParticipant());
        addIfPresent(roots, p.situational());
        addIfPresent(roots, p.gut());
        Object custom = LongRunPipeline.tryField(p.core, "customParticipants");
        if (custom instanceof Map<?, ?> m) {
            for (Object list : m.values()) {
                if (list instanceof Collection<?> c) {roots.addAll(c);}
            }
        }
        var out = new TreeMap<String, Integer>();
        var seen = new IdentityHashMap<Object, Boolean>();
        for (Object root : roots) {
            if (root == null || seen.put(root, Boolean.TRUE) != null) {continue;}
            count(root, out);
        }
        return out;
    }

    private static void addIfPresent(List<Object> roots, Object o) {
        if (o != null) {roots.add(o);}
    }

    private static void count(Object root, Map<String, Integer> out) {
        Class<?> c = root.getClass();
        while (c != null && c != Object.class) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) {continue;}
                if (!Map.class.isAssignableFrom(f.getType()) && !Collection.class.isAssignableFrom(f.getType())) {
                    continue;
                }
                try {
                    f.setAccessible(true);
                    Object v = f.get(root);
                    int n = size(v);
                    if (v instanceof Map<?, ?> m) {
                        for (Object inner : m.values()) {
                            if (inner instanceof Map<?, ?> || inner instanceof Collection<?>) {n += size(inner);}
                        }
                    }
                    out.merge(root.getClass().getSimpleName() + "." + f.getName(), n, Integer::sum);
                } catch (RuntimeException | IllegalAccessException e) {
                    // inaccessible: skip
                }
            }
            c = c.getSuperclass();
        }
    }

    private static int size(Object v) {
        if (v instanceof Map<?, ?> m) {return m.size();}
        if (v instanceof Collection<?> c) {return c.size();}
        return 0;
    }

    /** Entries whose count differs between the two censuses, as "name: before -> after". */
    public static List<String> grown(Map<String, Integer> before, Map<String, Integer> after) {
        var out = new ArrayList<String>();
        for (var e : after.entrySet()) {
            int b = before.getOrDefault(e.getKey(), 0);
            if (e.getValue() > b) {out.add(e.getKey() + ": " + b + " -> " + e.getValue());}
        }
        return out;
    }
}
