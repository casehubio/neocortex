package io.casehub.neocortex.cognitive.index;

public record RewardProfile(
        FeedbackSpeed feedbackSpeed,
        NoveltyDemand noveltyDemand,
        MasterySatisfaction masterySatisfaction
) {}
