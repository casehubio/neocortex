package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.ModulationFactor;
import io.casehub.neocortex.cognitive.ModulationProfile;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GoalRelevanceModulationFactor implements ModulationFactor<Memory> {

    private static final int MAX_DEPTH = 4;

    private final MindMapStore store;
    private final String tenantId;
    private volatile List<MindMapNode> activeGoals;

    /**
     * Weights one agent's retrieval by the distance to that agent's active goals. Every read goes
     * through the agent's view of the graph: its own goals and nodes, those shared with it, and those
     * the host marked public. There is no form without an agent: over the whole tenant this factor
     * would let every agent's goals weight every other agent's retrieval.
     * Provenance: engineering choice — access control, not a claim about minds.
     */
    public GoalRelevanceModulationFactor(MindMapStore store, String tenantId, String agentId) {
        java.util.Objects.requireNonNull(agentId, "agentId: goal relevance is one agent's; there is no tenant-wide form");
        this.store = io.casehub.neocortex.mindmap.AgentScopedMindMapStore.forAgent(store, agentId);
        this.tenantId = tenantId;
    }

    @Override
    public double apply(Memory item, ModulationProfile<Memory> profile) {
        List<MindMapNode> goals = getActiveGoals();
        if (goals.isEmpty()) {return 1.0;}

        String      entityName = item.subject().id();
        MindMapNode entityNode = findEntityNode(entityName);
        if (entityNode == null) {return 1.0;}

        int minDistance = shortestPathToGoal(entityNode, goals);
        if (minDistance < 0) {return 0.0;}
        if (minDistance == 0) {return 1.0;}
        if (minDistance == 1) {return 1.0;}
        if (minDistance == 2) {return 0.7;}
        if (minDistance == 3) {return 0.4;}
        return 0.0;
    }

    public void refreshGoals() {
        this.activeGoals = null;
    }

    private List<MindMapNode> getActiveGoals() {
        List<MindMapNode> cached = this.activeGoals;
        if (cached != null) return cached;

        String goalSgId = findGoalSubgraph();
        if (goalSgId == null) {
            this.activeGoals = List.of();
            return List.of();
        }

        List<MindMapNode> goals = store.nodesIn(goalSgId, tenantId).stream()
                // A goal with no status is active: one rule for every reader (GoalStatus).
                .filter(io.casehub.neocortex.mindmap.GoalStatus::isActive)
                .toList();
        this.activeGoals = goals;
        return goals;
    }

    private MindMapNode findEntityNode(String entityName) {
        for (MindMapSubgraph sg : store.listSubgraphs(tenantId)) {
            if (SubgraphTypes.GOAL.equals(sg.type())) {continue;}
            MindMapNode resolved = store.resolveNode(entityName, sg.id(), tenantId);
            if (resolved != null) {return resolved;}
        }
        return null;
    }

    private int shortestPathToGoal(MindMapNode entityNode, List<MindMapNode> goals) {
        Set<String> goalIds = new HashSet<>();
        for (MindMapNode g : goals) goalIds.add(g.id());

        if (goalIds.contains(entityNode.id())) return 0;

        Set<String> visited = new HashSet<>();
        visited.add(entityNode.id());
        Set<String> currentLevel = Set.of(entityNode.id());

        for (int depth = 1; depth <= MAX_DEPTH; depth++) {
            Set<String> nextLevel = new HashSet<>();
            for (String nodeId : currentLevel) {
                List<MindMapEdge> edges = store.neighbors(nodeId, tenantId);
                for (MindMapEdge edge : edges) {
                    String neighbor = edge.sourceNodeId().equals(nodeId)
                            ? edge.targetNodeId() : edge.sourceNodeId();
                    if (goalIds.contains(neighbor)) return depth;
                    if (visited.add(neighbor)) nextLevel.add(neighbor);
                }
            }
            currentLevel = nextLevel;
            if (currentLevel.isEmpty()) break;
        }
        return -1;
    }

    private String findGoalSubgraph() {
        for (MindMapSubgraph sg : store.listSubgraphs(tenantId)) {
            if (SubgraphTypes.GOAL.equals(sg.type())) return sg.id();
        }
        return null;
    }
}
