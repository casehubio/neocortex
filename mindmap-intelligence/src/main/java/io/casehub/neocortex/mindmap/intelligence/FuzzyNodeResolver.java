package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import io.casehub.neocortex.mindmap.JaroWinkler;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class FuzzyNodeResolver {

    private static final java.util.regex.Pattern LEADING_ARTICLE =
            java.util.regex.Pattern.compile("^(?:the|a|an|on the|on)\\s+", java.util.regex.Pattern.CASE_INSENSITIVE);

    public Optional<MindMapNode> resolve(MindMapStore store, String name,
            double threshold, String subgraphId, String tenantId) {
        if (name == null || name.isBlank()) return Optional.empty();

        List<MindMapNode> candidates;
        if (subgraphId != null) {
            candidates = store.nodesIn(subgraphId, tenantId);
        } else {
            candidates = new ArrayList<>();
            for (MindMapSubgraph sg : store.listSubgraphs(tenantId)) {
                candidates.addAll(store.nodesIn(sg.id(), tenantId));
            }
        }

        String normQuery = normalise(name);
        MindMapNode best = null;
        double bestScore = threshold;

        for (MindMapNode node : candidates) {
            double rawScore  = JaroWinkler.similarity(name, node.name());
            double normScore = JaroWinkler.similarity(normQuery, normalise(node.name()));
            double score     = Math.max(rawScore, normScore);
            if (score > bestScore) {
                bestScore = score;
                best = node;
            }
        }

        return Optional.ofNullable(best);
    }

    static String normalise(String name) {
        String lower = name.toLowerCase().trim();
        return LEADING_ARTICLE.matcher(lower).replaceFirst("");
    }
}
