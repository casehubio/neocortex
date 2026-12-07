package io.casehub.neocortex.memory.seeding.synthetic;

import java.util.List;

public record GenerationResult(
        String agentId,
        String tenantId,
        int memoriesCreated,
        int cognitiveNodesCreated,
        int behaviouralNodesCreated,
        int affectPointsCreated,
        int driveSeedsCreated,
        int affinityGoalsCreated,
        List<String> situationsSettled,
        boolean llmTextGenerated
) {
    public GenerationResult {
        situationsSettled = List.copyOf(situationsSettled);
    }
}
