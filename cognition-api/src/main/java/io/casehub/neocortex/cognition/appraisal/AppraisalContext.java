package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognition.goal.HeldGoal;
import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.cognitive.index.RelationalSchema;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public record AppraisalContext(
        String agentId,
        PerceivedSituation situation,
        List<Drive> drives,
        AppraisalWeights weights,
        HabituationConfig habituationConfig,
        HabituationState habituation,
        MoodState currentMood,
        @Nullable DispositionAxes dispositionAxes,
        @Nullable RelationalSchema targetSchema,
        @Nullable List<PersonalityFacet> personalityFacets,
        @Nullable SituationalModeContext situationalMode,
        @Nullable String interactionContext,
        @Nullable String standingContext,
        @Nullable PartnerStanding partnerStanding,
        List<HeldGoal> heldGoals) {

    /** Without the goals the agent holds: coping has none to give up or put off. */
    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood,
            @Nullable DispositionAxes dispositionAxes,
            @Nullable RelationalSchema targetSchema,
            @Nullable List<PersonalityFacet> personalityFacets,
            @Nullable SituationalModeContext situationalMode,
            @Nullable String interactionContext,
            @Nullable String standingContext,
            @Nullable PartnerStanding partnerStanding) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             dispositionAxes, targetSchema, personalityFacets, situationalMode, interactionContext,
             standingContext, partnerStanding, List.of());
    }

    /** This context with the goals the agent holds, for a coping step that may give one up or put one off. */
    public AppraisalContext withHeldGoals(List<HeldGoal> goals) {
        return new AppraisalContext(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
                                    dispositionAxes, targetSchema, personalityFacets, situationalMode, interactionContext,
                                    standingContext, partnerStanding, goals);
    }

    /**
     * Without the partner's standing in the user model: the relationship, if any, is described from the
     * relational schema alone.
     */
    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood,
            @Nullable DispositionAxes dispositionAxes,
            @Nullable RelationalSchema targetSchema,
            @Nullable List<PersonalityFacet> personalityFacets,
            @Nullable SituationalModeContext situationalMode,
            @Nullable String interactionContext,
            @Nullable String standingContext) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             dispositionAxes, targetSchema, personalityFacets, situationalMode, interactionContext,
             standingContext, null);
    }

    /**
     * Without standing context: what the agent is already carrying into the moment (what it
     * is dreading or hoping for, where it stands with the people around it) is not described
     * to the appraisal.
     */
    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood,
            @Nullable DispositionAxes dispositionAxes,
            @Nullable RelationalSchema targetSchema,
            @Nullable List<PersonalityFacet> personalityFacets,
            @Nullable SituationalModeContext situationalMode,
            @Nullable String interactionContext) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             dispositionAxes, targetSchema, personalityFacets, situationalMode, interactionContext, null);
    }

    /**
     * Without interaction context: what has been building up with the interaction partner
     * (repeated asks, patience, irritation) is not described to the appraisal.
     */
    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood,
            @Nullable DispositionAxes dispositionAxes,
            @Nullable RelationalSchema targetSchema,
            @Nullable List<PersonalityFacet> personalityFacets,
            @Nullable SituationalModeContext situationalMode) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             dispositionAxes, targetSchema, personalityFacets, situationalMode, null);
    }

    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood,
            @Nullable DispositionAxes dispositionAxes,
            @Nullable RelationalSchema targetSchema,
            @Nullable List<PersonalityFacet> personalityFacets) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             dispositionAxes, targetSchema, personalityFacets, null);
    }

    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood,
            @Nullable DispositionAxes dispositionAxes) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             dispositionAxes, null, null, null);
    }

    public AppraisalContext(
            String agentId,
            PerceivedSituation situation,
            List<Drive> drives,
            AppraisalWeights weights,
            HabituationConfig habituationConfig,
            HabituationState habituation,
            MoodState currentMood) {
        this(agentId, situation, drives, weights, habituationConfig, habituation, currentMood,
             null, null, null, null);
    }

    public AppraisalContext {
        Objects.requireNonNull(agentId, "agentId");
        Objects.requireNonNull(situation, "situation");
        drives = drives != null ? List.copyOf(drives) : List.of();
        heldGoals = heldGoals != null ? List.copyOf(heldGoals) : List.of();
    }
}
