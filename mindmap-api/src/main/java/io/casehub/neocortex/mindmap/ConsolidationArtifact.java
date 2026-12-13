package io.casehub.neocortex.mindmap;

import java.time.Instant;

public sealed interface ConsolidationArtifact {
    String tenantId();
    Instant timestamp();

    record GraduatedExperience(String tenantId, String nodeId, String name,
            String cognitiveKind, double graduationScore, String agentId,
            String eventType, Instant timestamp) implements ConsolidationArtifact {}

    record MergePerformed(String tenantId, String keepNodeId,
            String removedNodeId, double score, String reason,
            Instant timestamp) implements ConsolidationArtifact {}

    record MergeFlagged(String tenantId, String nodeId1, String nodeId2,
            double score, String reason,
            Instant timestamp) implements ConsolidationArtifact {}

    record CuriosityQuestion(String tenantId, String targetNodeId,
            String targetSubgraphId, String question, String description,
            double score, Instant timestamp) implements ConsolidationArtifact {}

    record CommunitySummaryCreated(String tenantId, String summaryNodeId,
            String subgraphId, String title, int memberCount,
            Instant timestamp) implements ConsolidationArtifact {}

    record RecurringThoughtDetected(String tenantId, String agentId,
                                    RecurringThoughtAssessment assessment,
                                    Instant timestamp) implements ConsolidationArtifact {}

    record GoalOutcomeDetected(String tenantId, String agentId,
                               String goalNodeId, String goalName,
                               io.casehub.neocortex.cognitive.EmotionType outcomeEmotion,
                               double emotionIntensity, String goalStatus,
                               Instant timestamp) implements ConsolidationArtifact {}

    record InspectionCompleted(String tenantId, int findingCount,
                               int categoryCount, Instant timestamp) implements ConsolidationArtifact {}

    record RemediationCompleted(String tenantId, int resolved, int unresolvable,
                                int removalRecommended, Instant timestamp) implements ConsolidationArtifact {}

    record ConcernRaised(String tenantId, int newConcerns, int updatedConcerns,
                         int skippedConcerns, Instant timestamp)
            implements ConsolidationArtifact {}

    record ConcernApplied(String tenantId, int applied, int skipped,
                          Instant timestamp)
            implements ConsolidationArtifact {}


}
