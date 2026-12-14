package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.CapsNode;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.NodeType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class SituationDeriver {

    // PROVENANCE(seed.situation.categoryToDomain): unsourced — category to seed domain; the domain is the second template lookup key; register.
    private static final Map<String, String> CATEGORY_TO_DOMAIN = Map.of(
            "relationship", "relationship",
            "threat", "experience",
            "achievement", "experience",
            "social", "experience",
            "resource", "experience",
            "autonomy", "experience",
            "consequence", "experience",
            "social_context", "experience"
    );

    private SituationDeriver() {}

    // PROVENANCE(seed.situation.selection): unsourced — which situations are seeded: first and last input node by id in each category; register.
    public static List<ArchetypalSituation> derive(CapsTopology topology) {
        var byCategory = new TreeMap<String, List<CapsNode>>();
        topology.nodes().forEach((id, node) -> {
            if (node.type() == NodeType.INPUT) {
                byCategory.computeIfAbsent(node.category(), k -> new ArrayList<>()).add(node);
            }
        });

        var result = new ArrayList<ArchetypalSituation>();
        byCategory.forEach((category, nodes) -> {
            nodes.sort(Comparator.comparing(CapsNode::id));
            if (nodes.size() >= 2) {
                result.add(toSituation(nodes.getFirst(), category));
                result.add(toSituation(nodes.getLast(), category));
            } else if (!nodes.isEmpty()) {
                result.add(toSituation(nodes.getFirst(), category));
            }
        });

        result.sort(Comparator.comparing(ArchetypalSituation::inputNodeId));
        return List.copyOf(result);
    }

    // PROVENANCE(seed.situation.activationLevel): unsourced — each situation is presented at activation 0.7; design value; register.
    private static ArchetypalSituation toSituation(CapsNode node, String category) {
        return new ArchetypalSituation(
                node.id(),
                node.description(),
                category,
                0.7,
                CATEGORY_TO_DOMAIN.getOrDefault(category, "experience")
        );
    }
}
