package io.casehub.neocortex.cognitive.index;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.*;
import java.util.logging.Logger;

public final class RoleHierarchy {

    private static final Logger LOG = Logger.getLogger(RoleHierarchy.class.getName());
    private static final String DEFAULT_RESOURCE = "role-hierarchy.yaml";
    private static volatile RoleHierarchy INSTANCE;

    private final Map<String, RoleDefinition> roles;
    private final Map<String, Set<String>> childrenMap;

    public RoleHierarchy(InputStream yamlSource) {
        var mapper = new ObjectMapper(new YAMLFactory());
        try {
            var root = mapper.readTree(yamlSource);
            var rolesNode = root.get("roles");
            var parsed = new LinkedHashMap<String, RoleDefinition>();
            var children = new HashMap<String, Set<String>>();

            if (rolesNode != null) {
                var it = rolesNode.fields();
                while (it.hasNext()) {
                    var entry = it.next();
                    String name = entry.getKey();
                    var node = entry.getValue();

                    String parent = node.has("parent") ? node.get("parent").asText() : null;
                    Set<String> tags = parseTags(node.get("tags"));
                    Map<String, SignalCondition> conditions = parseConditions(node.get("conditions"));
                    double hysteresis = node.has("hysteresis") ? node.get("hysteresis").asDouble() : 0.1;

                    parsed.put(name, new RoleDefinition(name, parent, tags, conditions, hysteresis));
                    if (parent != null) {
                        children.computeIfAbsent(parent, k -> new LinkedHashSet<>()).add(name);
                    }
                }
            }

            parsed.putIfAbsent("person",
                new RoleDefinition("person", null, Set.of(), Map.of(), 0.1));

            this.roles = Map.copyOf(parsed);
            this.childrenMap = Map.copyOf(children);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to parse role hierarchy YAML", e);
        }
    }

    public static RoleHierarchy instance() {
        var h = INSTANCE;
        if (h == null) {
            synchronized (RoleHierarchy.class) {
                h = INSTANCE;
                if (h == null) {
                    try (var is = RoleHierarchy.class.getClassLoader()
                             .getResourceAsStream(DEFAULT_RESOURCE)) {
                        if (is == null) {
                            throw new IllegalStateException(
                                DEFAULT_RESOURCE + " not found on classpath");
                        }
                        h = new RoleHierarchy(is);
                        INSTANCE = h;
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            }
        }
        return h;
    }

    public RoleDefinition resolve(String role) {
        var def = roles.get(role);
        if (def == null && role != null) {
            LOG.fine(() -> "Unknown role: " + role);
        }
        return def;
    }

    public boolean isA(String role, String ancestor) {
        if (role == null || ancestor == null) return false;
        String current = role;
        while (current != null) {
            if (current.equals(ancestor)) return true;
            var def = roles.get(current);
            current = def != null ? def.parent() : null;
        }
        return false;
    }

    public boolean hasTag(String role, String tag) {
        if (role == null || tag == null) return false;
        var def = roles.get(role);
        return def != null && def.tags().contains(tag);
    }

    public Set<String> withTag(String tag) {
        var result = new LinkedHashSet<String>();
        for (var entry : roles.entrySet()) {
            if (entry.getValue().tags().contains(tag)) {
                result.add(entry.getKey());
            }
        }
        return Set.copyOf(result);
    }

    public double tagOverlap(String roleA, String roleB) {
        var defA = roles.get(roleA);
        var defB = roles.get(roleB);
        if (defA == null || defB == null) return 0.0;
        var tagsA = defA.tags();
        var tagsB = defB.tags();
        if (tagsA.isEmpty() && tagsB.isEmpty()) return 0.0;

        var union = new HashSet<>(tagsA);
        union.addAll(tagsB);
        if (union.isEmpty()) return 0.0;

        var intersection = new HashSet<>(tagsA);
        intersection.retainAll(tagsB);
        return (double) intersection.size() / union.size();
    }

    public String parent(String role) {
        var def = roles.get(role);
        return def != null ? def.parent() : null;
    }

    public Set<String> children(String parent) {
        var c = childrenMap.get(parent);
        return c != null ? Set.copyOf(c) : Set.of();
    }

    public int depth(String role) {
        int d = 0;
        String current = role;
        while (current != null) {
            var def = roles.get(current);
            current = def != null ? def.parent() : null;
            if (current != null) d++;
        }
        return d;
    }

    public Collection<RoleDefinition> allRoles() {
        return roles.values();
    }

    private static Set<String> parseTags(JsonNode node) {
        if (node == null || !node.isArray()) return Set.of();
        var result = new LinkedHashSet<String>();
        for (var item : node) { result.add(item.asText()); }
        return result;
    }

    private static Map<String, SignalCondition> parseConditions(JsonNode node) {
        if (node == null || !node.isObject()) return Map.of();
        var result = new LinkedHashMap<String, SignalCondition>();
        var it = node.fields();
        while (it.hasNext()) {
            var entry = it.next();
            var cNode = entry.getValue();
            Double min = cNode.has("min") ? cNode.get("min").asDouble() : null;
            Double max = cNode.has("max") ? cNode.get("max").asDouble() : null;
            result.put(entry.getKey(), new SignalCondition(min, max));
        }
        return result;
    }
}
