package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.core.ResourcePoolSnapshot;
import io.casehub.neocortex.cognition.interaction.InteractionSnapshot;
import io.casehub.neocortex.cognition.social.SocialBeliefs;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * One save point for everything the cognitive pipeline holds in memory for one agent.
 *
 * <p>Take it with {@code CognitionCore.snapshot(agentId, tenantId)} and hand it back with
 * {@code CognitionCore.restore(snapshot)}, in the same pipeline or another one. Each component
 * is the state of one subsystem as plain values (records, strings, numbers, instants, enums and
 * collections of those); a component is null when that subsystem is not wired in the pipeline
 * the snapshot was taken from. The whole record round-trips through Jackson JSON with the
 * {@code JavaTimeModule} registered.
 *
 * <p><b>What is not in it.</b> The contents of the stores (the case memory store, the MindMap
 * store, the CBR record store) and the CAPS engine's per-agent state belong to the host and are
 * saved by the host. A full save of an agent is those stores plus this snapshot, taken at the
 * same moment; saved state refers to store content by id. State that the pipeline recomputes from those stores on the next tick, or that is
 * replaced by every tick from its arguments, is not saved: the last tick's descriptor, attention
 * briefing (what still waits for the next one is saved) and consolidation artifacts, the narrative and temporal-focus caches, the reflections
 * retrieved, and the last readings of the affiliation, autonomy and competence drive sources. Until the restored agent's next tick these
 * read as empty; after it they are the same as in the original.
 *
 * <p><b>Time.</b> Every level is saved with the instant it was set at and nothing is re-based on
 * restore. Decay, recovery and fading are applied on read from the pipeline's clock, so an agent
 * restored an hour after the snapshot was taken shows an hour of decay, and one restored into a
 * pipeline whose clock reads the snapshot instant carries on exactly as the original did.
 *
 * <p><b>Format.</b> {@link #formatVersion} is {@link #FORMAT_VERSION} for snapshots taken by
 * this code. Restoring a snapshot with a newer version is refused.
 */
public record AgentSnapshot(int formatVersion, String agentId, String tenantId, Instant takenAt,
                            @Nullable CoreSnapshot core,
                            @Nullable MoodSnapshot mood,
                            @Nullable DriveSnapshot drives,
                            @Nullable CuriositySnapshot curiosity,
                            @Nullable AppraisalSnapshot appraisal,
                            @Nullable RegulationSnapshot regulation,
                            @Nullable ResourcePoolSnapshot pool,
                            @Nullable MentalModelsSnapshot mentalModel,
                            @Nullable UserModelSnapshot userModel,
                            @Nullable StrategySnapshot strategy,
                            @Nullable GoalProposalSnapshot goals,
                            @Nullable GoalBridgeSnapshot goalBridge,
                            @Nullable CognitiveGoalSnapshot cognitiveGoals,
                            @Nullable GutFeelingSnapshot gutFeeling,
                            @Nullable SearchBudgetSnapshot searchBudget,
                            @Nullable SituationalSnapshot situational,
                            @Nullable SubThoughtSnapshot subThoughts,
                            @Nullable DissonanceSnapshot dissonance,
                            @Nullable AnticipationSnapshot anticipation,
                            @Nullable InteractionSnapshot interaction,
                            SocialBeliefs.@Nullable Saved social,
                            @Nullable DomainActivationStateSnapshot domainActivation) {

    /** The format this code writes and the newest it can restore. */
    public static final int FORMAT_VERSION = 1;

    public AgentSnapshot {
        Objects.requireNonNull(agentId, "agentId");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(takenAt, "takenAt");
        if (formatVersion < 1) {
            throw new IllegalArgumentException("formatVersion must be at least 1, got " + formatVersion);
        }
    }
}
