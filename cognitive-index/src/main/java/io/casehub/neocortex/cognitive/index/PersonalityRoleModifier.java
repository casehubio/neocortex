package io.casehub.neocortex.cognitive.index;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PersonalityRoleModifier {

    private PersonalityRoleModifier() {}

    public static Map<String, Map<String, SignalCondition>> adjust(
            RoleHierarchy hierarchy,
            List<PersonalityFacet> facets) {
        if (facets == null || facets.isEmpty()) return Map.of();

        double manipulativeness = facetScore(facets, PersonalityFacet.MANIPULATIVENESS);
        double callousness = facetScore(facets, PersonalityFacet.CALLOUSNESS);

        var overrides = new HashMap<String, Map<String, SignalCondition>>();

        if (manipulativeness > 0.7) {
            adjustTrustFloor(hierarchy, overrides, "tool", -0.3);
            adjustTrustFloor(hierarchy, overrides, "prey", -0.3);
        } else if (manipulativeness > 0.5) {
            adjustTrustFloor(hierarchy, overrides, "tool", -0.15);
        }

        if (callousness > 0.7) {
            for (var roleName : List.of("beloved", "family", "romantic-interest")) {
                adjustIntimacyFloor(hierarchy, overrides, roleName, 0.2);
            }
        }

        return Map.copyOf(overrides);
    }

    private static void adjustTrustFloor(RoleHierarchy hierarchy,
                                          Map<String, Map<String, SignalCondition>> overrides,
                                          String roleName, double delta) {
        var def = hierarchy.resolve(roleName);
        if (def == null || !def.conditions().containsKey("trust")) return;
        var original = def.conditions().get("trust");
        Double newMin = original.min() != null ? original.min() + delta : delta;
        var adjusted = new HashMap<>(def.conditions());
        adjusted.put("trust", new SignalCondition(newMin, original.max()));
        overrides.put(roleName, Map.copyOf(adjusted));
    }

    private static void adjustIntimacyFloor(RoleHierarchy hierarchy,
                                             Map<String, Map<String, SignalCondition>> overrides,
                                             String roleName, double delta) {
        var def = hierarchy.resolve(roleName);
        if (def == null || !def.conditions().containsKey("intimacy")) return;
        var original = def.conditions().get("intimacy");
        Double newMin = original.min() != null ? original.min() + delta : delta;
        var adjusted = new HashMap<>(def.conditions());
        adjusted.put("intimacy", new SignalCondition(newMin, original.max()));
        overrides.put(roleName, Map.copyOf(adjusted));
    }

    private static double facetScore(List<PersonalityFacet> facets, String name) {
        return facets.stream()
            .filter(f -> name.equals(f.facet()))
            .findFirst()
            .map(PersonalityFacet::score)
            .orElse(0.0);
    }
}
