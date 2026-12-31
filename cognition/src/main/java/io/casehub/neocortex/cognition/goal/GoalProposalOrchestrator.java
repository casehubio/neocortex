package io.casehub.neocortex.cognition.goal;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentGoal;
import io.casehub.eidos.api.GoalOutcomeCounts;
import io.casehub.eidos.api.GoalPriority;
import io.casehub.eidos.api.GoalSignalStore;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeState;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.neocortex.mindmap.GoalStatus;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeOwnership;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class GoalProposalOrchestrator {

    private final DriveOrchestrator driveOrchestrator;
    private final List<DriveGoalMapper> mappers;
    private final @Nullable DriveGoalFormationStrategy formationStrategy;
    private final @Nullable DeductiveGoalFormationStrategy deductiveStrategy;
    private final Optional<GoalSignalStore> goalSignalStore;
    private final GoalProposalConfig config;
    private final Clock clock;
    private final @Nullable NarrativeOrchestrator narrativeOrchestrator;
    private final @Nullable GoalEscalationPolicy escalationPolicy;
    private final @Nullable CrossAxisGoalEnricher crossAxisEnricher;
    private final GoalEscalationConfig escalationConfig;
    private final @Nullable CognitiveDefaultsRegistry cognitiveDefaultsRegistry;
    private final @Nullable MoodOrchestrator moodOrchestratorRef;
    private final @Nullable CaseMemoryStore memoryStoreRef;
    private final io.casehub.neocortex.mindmap.@Nullable MindMapStore mindMapStoreRef;


    private final ConcurrentHashMap<String, GoalProposalState> states = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReentrantLock> tickLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, java.time.Instant> lastTickTimes = new ConcurrentHashMap<>();

    public GoalProposalOrchestrator(
            DriveOrchestrator driveOrchestrator,
            List<DriveGoalMapper> mappers,
            @Nullable DriveGoalFormationStrategy formationStrategy,
            @Nullable DeductiveGoalFormationStrategy deductiveStrategy,
            Optional<GoalSignalStore> goalSignalStore,
            @Nullable NarrativeOrchestrator narrativeOrchestrator,
            @Nullable GoalEscalationPolicy escalationPolicy,
            @Nullable CrossAxisGoalEnricher crossAxisEnricher,
            GoalProposalConfig config,
            GoalEscalationConfig escalationConfig,
            Clock clock,
            @Nullable CognitiveDefaultsRegistry cognitiveDefaultsRegistry,
            @Nullable MoodOrchestrator moodOrchestrator,
            @Nullable CaseMemoryStore memoryStore) {
        this(driveOrchestrator, mappers, formationStrategy, deductiveStrategy, goalSignalStore, narrativeOrchestrator,
             escalationPolicy, crossAxisEnricher, config, escalationConfig, clock, cognitiveDefaultsRegistry,
             moodOrchestrator, memoryStore, null);
    }

    /**
     * As the constructor above, with the MindMap the agent's beliefs live in (Belieflike nodes in its cognitive
     * subgraph); null leaves deductive goal formation without beliefs.
     */
    public GoalProposalOrchestrator(
            DriveOrchestrator driveOrchestrator,
            List<DriveGoalMapper> mappers,
            @Nullable DriveGoalFormationStrategy formationStrategy,
            @Nullable DeductiveGoalFormationStrategy deductiveStrategy,
            Optional<GoalSignalStore> goalSignalStore,
            @Nullable NarrativeOrchestrator narrativeOrchestrator,
            @Nullable GoalEscalationPolicy escalationPolicy,
            @Nullable CrossAxisGoalEnricher crossAxisEnricher,
            GoalProposalConfig config,
            GoalEscalationConfig escalationConfig,
            Clock clock,
            @Nullable CognitiveDefaultsRegistry cognitiveDefaultsRegistry,
            @Nullable MoodOrchestrator moodOrchestrator,
            @Nullable CaseMemoryStore memoryStore,
            io.casehub.neocortex.mindmap.@Nullable MindMapStore mindMapStore) {
        this.mindMapStoreRef           = mindMapStore;
        this.driveOrchestrator         = driveOrchestrator;
        this.mappers                   = List.copyOf(mappers);
        this.formationStrategy         = formationStrategy;
        this.deductiveStrategy         = deductiveStrategy;
        this.goalSignalStore           = goalSignalStore;
        this.narrativeOrchestrator     = narrativeOrchestrator;
        this.escalationPolicy          = escalationPolicy;
        this.crossAxisEnricher         = crossAxisEnricher;
        this.config                    = config;
        this.escalationConfig          = escalationConfig;
        this.clock                     = clock;
        this.cognitiveDefaultsRegistry = cognitiveDefaultsRegistry;
        this.moodOrchestratorRef       = moodOrchestrator;
        this.memoryStoreRef            = memoryStore;
    }

    public GoalProposalOrchestrator(
            DriveOrchestrator driveOrchestrator,
            List<DriveGoalMapper> mappers,
            @Nullable DriveGoalFormationStrategy formationStrategy,
            @Nullable DeductiveGoalFormationStrategy deductiveStrategy,
            Optional<GoalSignalStore> goalSignalStore,
            @Nullable NarrativeOrchestrator narrativeOrchestrator,
            @Nullable GoalEscalationPolicy escalationPolicy,
            @Nullable CrossAxisGoalEnricher crossAxisEnricher,
            GoalProposalConfig config,
            GoalEscalationConfig escalationConfig,
            Clock clock) {
        this(driveOrchestrator, mappers, formationStrategy, deductiveStrategy,
             goalSignalStore, narrativeOrchestrator, escalationPolicy,
             crossAxisEnricher, config, escalationConfig, clock,
             null, null, null);
    }


    public GoalProposalOrchestrator(
            DriveOrchestrator driveOrchestrator,
            List<DriveGoalMapper> mappers,
            @Nullable DriveGoalFormationStrategy formationStrategy,
            Optional<GoalSignalStore> goalSignalStore,
            @Nullable NarrativeOrchestrator narrativeOrchestrator,
            @Nullable GoalEscalationPolicy escalationPolicy,
            @Nullable CrossAxisGoalEnricher crossAxisEnricher,
            GoalProposalConfig config,
            GoalEscalationConfig escalationConfig,
            Clock clock) {
        this(driveOrchestrator, mappers, formationStrategy, null, goalSignalStore,
             narrativeOrchestrator, escalationPolicy, crossAxisEnricher,
             config, escalationConfig, clock, null, null, null);
    }

    GoalProposalOrchestrator(
            DriveOrchestrator driveOrchestrator,
            List<DriveGoalMapper> mappers,
            Optional<GoalSignalStore> goalSignalStore,
            GoalProposalConfig config,
            Clock clock) {
        this(driveOrchestrator, mappers, null, null, goalSignalStore,
             null, null, null, config, GoalEscalationConfig.defaults(), clock,
             null, null, null);
    }

    GoalProposalOrchestrator(
            DriveOrchestrator driveOrchestrator,
            List<DriveGoalMapper> mappers,
            DriveGoalFormationStrategy formationStrategy,
            Optional<GoalSignalStore> goalSignalStore,
            GoalProposalConfig config,
            Clock clock) {
        this(driveOrchestrator, mappers, formationStrategy, null, goalSignalStore,
             null, null, null, config, GoalEscalationConfig.defaults(), clock,
             null, null, null);
    }

    public GoalProposalTick tick(String agentId, String tenantId, AgentDescriptor descriptor) {
        String key = agentId + ":" + tenantId;
        lastTickTimes.put(key, clock.instant());
        return withLock(key, () -> doTick(agentId, tenantId, descriptor, key));
    }

    public void registerGoals(String agentId, String tenantId,
                               List<DriveGoalProposal> goals) {
        String key = agentId + ":" + tenantId;
        GoalProposalState state = states.computeIfAbsent(key, k -> new GoalProposalState());
        lastTickTimes.put(key, clock.instant());
        state.registeredGoals = List.copyOf(goals);
    }

    public void appendGoals(String agentId, String tenantId,
                            List<DriveGoalProposal> goals) {
        String            key    = agentId + ":" + tenantId;
        GoalProposalState state  = states.computeIfAbsent(key, k -> new GoalProposalState());
        lastTickTimes.put(key, clock.instant());
        var               merged = new java.util.ArrayList<>(state.registeredGoals);
        merged.addAll(goals);
        state.registeredGoals = List.copyOf(merged);
    }

    /** The attribute, and the goal node property, that marks a goal its agent has put off. */
    public static final String PUT_OFF = "put-off";

    /**
     * The goals the agent holds as its own and can give up or put off: its registered list, then the active and
     * blocked goal nodes it owns. A public goal is the host's (never written here), and a proposal nobody
     * registered is not held yet; neither is listed.
     */
    public List<HeldGoal> heldGoals(String agentId, String tenantId) {
        var held = new java.util.LinkedHashMap<String, HeldGoal>();
        for (var goal : registeredGoals(agentId, tenantId)) {
            held.putIfAbsent(nameKey(goal.goalName()), new HeldGoal(goal.goalName(), goal.goalDescription(), isPutOff(goal)));
        }
        for (var node : ownGoalNodes(agentId, tenantId)) {
            String status = GoalStatus.of(node);
            if (!GoalStatus.ACTIVE.equals(status) && !"blocked".equals(status)) {continue;}
            held.putIfAbsent(nameKey(node.name()), new HeldGoal(node.name(), node.properties().get("description"),
                    "true".equals(node.properties().get(PUT_OFF))));
        }
        return List.copyOf(held.values());
    }

    /**
     * The agent sets out on this goal now. One it already held under the same name gives way to it, so a goal it
     * had put off, or given up, is taken up again and not listed twice.
     */
    public void takeUpGoal(String agentId, String tenantId, DriveGoalProposal goal) {
        replaceRegistered(agentId, tenantId, goal.goalName(), held -> null);
        appendGoals(agentId, tenantId, List.of(goal));
        for (var node : ownGoalNodes(agentId, tenantId)) {
            if (!nameKey(node.name()).equals(nameKey(goal.goalName()))) {continue;}
            var changes = new HashMap<String, String>();
            if (node.properties().containsKey(PUT_OFF)) {changes.put(PUT_OFF, "false");}
            if ("abandoned".equals(GoalStatus.of(node))) {changes.put(GoalStatus.PROPERTY, GoalStatus.ACTIVE);}
            if (!changes.isEmpty()) {write(node, changes, tenantId);}
        }
    }

    /**
     * The agent gives the goal up. It leaves the registered list at once, and a goal node the agent owns is marked
     * abandoned; the next goal tick reports the name to the host, which holds the descriptor's own goals.
     */
    public void requestAbandonment(String agentId, String tenantId, String goalName, String reason) {
        String            key   = agentId + ":" + tenantId;
        GoalProposalState state = states.computeIfAbsent(key, k -> new GoalProposalState());
        lastTickTimes.put(key, clock.instant());
        state.requestedAbandonments.add(new RequestedAbandonment(goalName, reason));
        replaceRegistered(agentId, tenantId, goalName, held -> null);
        for (var node : ownGoalNodes(agentId, tenantId)) {
            if (nameKey(node.name()).equals(nameKey(goalName))) {
                write(node, Map.of(GoalStatus.PROPERTY, "abandoned", "abandonment-reason", reason), tenantId);
            }
        }
    }

    /**
     * The agent puts the goal off: it is still held, and is described as put off until it is taken up again
     * ({@link #takeUpGoal}) or registered anew. No number is changed. The next goal tick reports it to the host.
     */
    public void requestDemotion(String agentId, String tenantId, String goalName,
                                GoalPriority priority, String reason) {
        String            key   = agentId + ":" + tenantId;
        GoalProposalState state = states.computeIfAbsent(key, k -> new GoalProposalState());
        lastTickTimes.put(key, clock.instant());
        state.requestedDemotions.add(new PriorityAdjustment(goalName, priority, reason));
        replaceRegistered(agentId, tenantId, goalName, held -> {
            var attributes = new HashMap<String, String>();
            if (held.proposalAttributes() != null) {attributes.putAll(held.proposalAttributes());}
            attributes.put(PUT_OFF, "true");
            return new DriveGoalProposal(held.axis(), held.goalName(), held.goalDescription(), held.formationReason(),
                                         held.driveIntensity(), priority, attributes);
        });
        for (var node : ownGoalNodes(agentId, tenantId)) {
            if (nameKey(node.name()).equals(nameKey(goalName))) {write(node, Map.of(PUT_OFF, "true"), tenantId);}
        }
    }

    /** Whether the agent has put this goal off. */
    public static boolean isPutOff(DriveGoalProposal goal) {
        return goal.proposalAttributes() != null && "true".equals(goal.proposalAttributes().get(PUT_OFF));
    }

    /** Changes the registered goals of this name; a null result takes the goal off the list. */
    private void replaceRegistered(String agentId, String tenantId, String goalName,
                                   java.util.function.UnaryOperator<DriveGoalProposal> change) {
        GoalProposalState state = states.get(agentId + ":" + tenantId);
        if (state == null) {return;}
        state.registeredGoals = state.registeredGoals.stream()
                .map(goal -> nameKey(goal.goalName()).equals(nameKey(goalName)) ? change.apply(goal) : goal)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** The goal nodes the agent owns. Public and shared nodes are not among them: no agent writes those. */
    private List<MindMapNode> ownGoalNodes(String agentId, String tenantId) {
        if (mindMapStoreRef == null) {return List.of();}
        var own = new ArrayList<MindMapNode>();
        for (var subgraph : mindMapStoreRef.listSubgraphs(tenantId)) {
            if (!SubgraphTypes.GOAL.equals(subgraph.type())) {continue;}
            for (var node : mindMapStoreRef.nodesIn(subgraph.id(), tenantId)) {
                if (NodeOwnership.ownedBy(node, agentId)) {own.add(node);}
            }
        }
        return own;
    }

    private void write(MindMapNode node, Map<String, String> properties, String tenantId) {
        mindMapStoreRef.updateNode(node.id(), NodeUpdate.empty().withPropertiesToSet(properties), tenantId);
    }

    private static String nameKey(String goalName) {
        return goalName.strip().toLowerCase(java.util.Locale.ROOT);
    }


    public void registerParticipantGoals(String participantId, String agentId,
                                         String tenantId, List<DriveGoalProposal> goals) {
        String            key   = agentId + ":" + tenantId;
        GoalProposalState state = states.computeIfAbsent(key, k -> new GoalProposalState());
        lastTickTimes.put(key, clock.instant());
        state.namespacedGoals.put(participantId, List.copyOf(goals));
    }

    /** Removes the goals a participant registered, when what they depended on has ended. */
    public void clearParticipantGoals(String participantId, String agentId, String tenantId) {
        GoalProposalState state = states.get(agentId + ":" + tenantId);
        if (state != null) {lastTickTimes.put(agentId + ":" + tenantId, clock.instant());}
        if (state != null) {state.namespacedGoals.remove(participantId);}
    }


    public List<DriveGoalProposal> registeredGoals(String agentId, String tenantId) {
        GoalProposalState state = states.get(agentId + ":" + tenantId);
        return state == null ? List.of() : List.copyOf(state.registeredGoals);
    }

    /** The agent's current level on one drive axis, if its drives have been evaluated. Read-only. */
    public java.util.OptionalDouble driveLevel(String agentId, String tenantId, DriveAxis axis) {
        return driveOrchestrator.currentDrives(agentId, tenantId)
                                .map(profile -> profile.drives().get(axis))
                                .map(intensity -> java.util.OptionalDouble.of(intensity.intensity()))
                                .orElse(java.util.OptionalDouble.empty());
    }

    public Optional<List<DriveGoalProposal>> currentProposals(String agentId, String tenantId) {
        GoalProposalState state = states.get(agentId + ":" + tenantId);
        if (state == null) {return Optional.empty();}
        var merged = new ArrayList<DriveGoalProposal>();
        merged.addAll(state.registeredGoals);
        for (var nsGoals : state.namespacedGoals.values()) {
            merged.addAll(nsGoals);
        }
        merged.addAll(state.cachedProposals);
        if (merged.isEmpty()) {return Optional.empty();}
        return Optional.of(List.copyOf(merged));
    }

    private GoalProposalTick doTick(String agentId, String tenantId,
                                    AgentDescriptor descriptor, String key) {
        Optional<DriveProfile> profileOpt = driveOrchestrator.currentDrives(agentId, tenantId);
        if (profileOpt.isEmpty()) {
            GoalProposalState existing = states.get(key);
            if (existing != null) {
                existing.cachedProposals    = List.of();
                existing.cachedAbandonments = List.of();
            }
            return new GoalProposalTick.NoChange("no drive profile");
        }

        GoalProposalState state = states.computeIfAbsent(key, k -> new GoalProposalState());
        lastTickTimes.put(key, clock.instant());

        if (isCooldownActive(state)) {
            state.cachedProposals = List.of();
            state.cachedAbandonments = List.of();
            return new GoalProposalTick.NoChange("cooldown active");
        }

        DriveProfile profile = profileOpt.get();

        List<String> abandonments = evaluateRelevance(descriptor, profile, state, agentId, tenantId);
        if (!state.requestedAbandonments.isEmpty()) {
            var merged = new ArrayList<>(abandonments);
            for (var req : state.requestedAbandonments) {
                if (!merged.contains(req.goalName())) {
                    merged.add(req.goalName());
                }
            }
            abandonments = merged;
            state.requestedAbandonments.clear();
        }

        int existingDriveGoals = countDriveGoals(descriptor);
        int remainingCapacity  = config.maxDriveGoals() - existingDriveGoals + abandonments.size();

        NarrativeState narrative = narrativeOrchestrator != null
                                   ? narrativeOrchestrator.currentNarrative(agentId, tenantId).orElse(null)
                                   : null;
        boolean newSynthesis = false;
        if (narrative != null) {
            newSynthesis              = state.lastSeenSynthesisAt == null
                                        || !narrative.synthesisedAt().equals(state.lastSeenSynthesisAt);
            state.lastSeenSynthesisAt = narrative.synthesisedAt();
        }

        List<DriveGoalProposal> proposals     = new ArrayList<>();
        int                     totalCapacity = remainingCapacity;
        if (remainingCapacity > 0) {
            var deductiveProposals = evaluateDeductive(agentId, tenantId, profile, descriptor, remainingCapacity);
            proposals.addAll(deductiveProposals);
            remainingCapacity -= deductiveProposals.size();
        }
        if (remainingCapacity > 0) {
            proposals.addAll(evaluateMappers(agentId, tenantId, profile, state,
                                             descriptor, remainingCapacity));

            if (narrative != null) {
                proposals.addAll(evaluateCrossAxis(agentId, tenantId, profile, narrative));
                proposals = evaluateEscalation(proposals, narrative, profile,
                                               descriptor, state, newSynthesis);
            }
        }
        if (!proposals.isEmpty()) {
            proposals.sort(Comparator.comparingDouble(DriveGoalProposal::driveIntensity).reversed()
                                     .thenComparing(p -> p.axis().ordinal()));
            if (proposals.size() > totalCapacity) {
                proposals = new ArrayList<>(proposals.subList(0, totalCapacity));
            }
        }

        List<PriorityAdjustment>        adjustments = List.of();
        List<GovernanceAttributeUpdate> govUpdates  = List.of();
        if (narrative != null) {
            var demotionSignals = evaluateDemotions(descriptor, narrative,
                                                    state, newSynthesis);
            adjustments = demotionSignals.adjustments();
            govUpdates  = demotionSignals.updates();
        }

        if (!state.requestedDemotions.isEmpty()) {
            var mergedAdj = new ArrayList<>(adjustments);
            mergedAdj.addAll(state.requestedDemotions);
            adjustments = mergedAdj;
            state.requestedDemotions.clear();
        }

        if (proposals.isEmpty() && abandonments.isEmpty()
            && adjustments.isEmpty() && govUpdates.isEmpty()) {
            state.cachedProposals    = List.of();
            state.cachedAbandonments = List.of();
            return new GoalProposalTick.NoChange("no proposals, abandonments, or adjustments");
        }

        state.lastProposalTimestamp = Instant.now(clock);
        state.cachedProposals       = List.copyOf(proposals);
        state.cachedAbandonments    = List.copyOf(abandonments);

        return new GoalProposalTick.Changes(proposals, abandonments, adjustments, govUpdates);
    }

    private boolean isCooldownActive(GoalProposalState state) {
        if (state.lastProposalTimestamp == null) {
            return false;
        }
        return Duration.between(state.lastProposalTimestamp, Instant.now(clock))
                .compareTo(config.cooldown()) < 0;
    }

    private int countDriveGoals(AgentDescriptor descriptor) {
        int count = 0;
        for (AgentGoal goal : descriptor.goals()) {
            if (goal.attributes() != null && "drive".equals(goal.attributes().get("source"))) {
                count++;
            }
        }
        return count;
    }

    private List<DriveGoalProposal> evaluateDeductive(String agentId, String tenantId,
                                                      DriveProfile profile,
                                                      AgentDescriptor descriptor,
                                                      int remainingCapacity) {
        if (deductiveStrategy == null) {return List.of();}

        DispositionAxes disposition = null;
        if (cognitiveDefaultsRegistry != null) {
            var defaults = cognitiveDefaultsRegistry.forAgentOrDefaults(agentId);
            var desc = defaults.descriptor();
            if (desc != null) disposition = desc.disposition();
        }

        MoodState mood = null;
        if (moodOrchestratorRef != null) {
            mood = moodOrchestratorRef.currentMood(agentId, tenantId).orElse(null);
        }

        List<String> beliefs        = beliefs(agentId, tenantId);
        List<String> recentMemories = List.of();
        if (memoryStoreRef != null) {
            try {
                var experienceQuery = MemoryQuery.forSubject(
                                                         Subject.of("agent", agentId),
                                                         new MemoryDomain("experience"), tenantId)
                                                 .withLimit(10);
                recentMemories = memoryStoreRef.query(experienceQuery).stream()
                                               .map(Memory::text).toList();
            } catch (Exception e) {
                // graceful degradation — proceed with empty lists
                java.util.logging.Logger.getLogger(GoalProposalOrchestrator.class.getName())
                    .log(java.util.logging.Level.FINE, "Failed to query memories for deductive context", e);
            }
        }

        var context = new DeductiveFormationContext(
                agentId, tenantId, profile, disposition,
                beliefs, recentMemories, mood,
                descriptor.goals(), remainingCapacity);

        try {
            var proposals = deductiveStrategy.propose(context);
            return proposals.stream()
                            .map(DeductiveGoalProposal::toDriveGoalProposal)
                            .toList();
        } catch (Exception e) {
            return List.of();
        }
    }


    static final int MAX_BELIEFS = 10;

    /**
     * The agent's beliefs as they live in the pipeline: Belieflike nodes in a cognitive subgraph whose
     * {@code agent-id} property (graduation, DissonanceDetectionPhase) or principal (BeliefRevisionPhase) is
     * the agent. Most confident first, then by name, at most {@value #MAX_BELIEFS} (the earlier limit). The
     * earlier code queried a "belief" memory domain that nothing writes, so the list was always empty
     * (plain defect).
     */
    private List<String> beliefs(String agentId, String tenantId) {
        if (mindMapStoreRef == null) {return List.of();}
        try {
            var out = new java.util.ArrayList<io.casehub.neocortex.mindmap.MindMapNode>();
            for (var sg : mindMapStoreRef.listSubgraphs(tenantId)) {
                if (!io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE.equals(sg.type())) {continue;}
                for (var node : mindMapStoreRef.nodesIn(sg.id(), tenantId)) {
                    if (!node.traits().contains("Belieflike")) {continue;}
                    String owner = node.properties().get("agent-id");
                    if (owner == null && node.principalId() != null) {owner = node.principalId().id();}
                    if (agentId.equals(owner)) {out.add(node);}
                }
            }
            return out.stream()
                      .sorted(java.util.Comparator.comparingDouble(
                                      (io.casehub.neocortex.mindmap.MindMapNode n) -> n.confidence() != null ? -n.confidence().value() : 0.0)
                              .thenComparing(io.casehub.neocortex.mindmap.MindMapNode::name))
                      .limit(MAX_BELIEFS)
                      .map(io.casehub.neocortex.mindmap.MindMapNode::name)
                      .toList();
        } catch (RuntimeException e) {
            java.util.logging.Logger.getLogger(GoalProposalOrchestrator.class.getName())
                .log(java.util.logging.Level.FINE, "Failed to read beliefs for deductive context", e);
            return List.of();
        }
    }

    private List<DriveGoalProposal> evaluateMappers(String agentId, String tenantId,
                                                    DriveProfile profile,
                                                    GoalProposalState state,
                                                    AgentDescriptor descriptor,
                                                    int remainingCapacity) {
        List<DriveGoalProposal> proposals = new ArrayList<>();
        for (Map.Entry<DriveAxis, DriveIntensity> entry : profile.drives().entrySet()) {
            DriveIntensity intensity = entry.getValue();
            if (intensity.intensity() < config.proposalThreshold()) {
                continue;
            }

            DriveGoalProposal proposal = null;

            if (formationStrategy != null) {
                try {
                    var context = new DriveGoalFormationContext(
                            agentId, tenantId, intensity.axis(), intensity.intensity(),
                            intensity.trigger(), descriptor.goals(), remainingCapacity);
                    proposal = formationStrategy.propose(context);
                } catch (Exception e) {
                    proposal = null;
                }
            }

            if (proposal == null) {
                for (DriveGoalMapper mapper : mappers) {
                    proposal = mapper.evaluate(agentId, tenantId, intensity);
                    if (proposal != null) {break;}
                }
            }

            if (proposal != null && !state.failureSuppressedGoalNames.contains(proposal.goalName())) {
                proposals.add(proposal);
            }
        }
        return proposals;
    }

    private List<String> evaluateRelevance(AgentDescriptor descriptor, DriveProfile profile,
                                           GoalProposalState state,
                                           String agentId, String tenantId) {
        List<String> abandonments = new ArrayList<>();
        Map<String, GoalOutcomeCounts> counts = loadOutcomeCounts(agentId, tenantId);

        for (AgentGoal goal : descriptor.goals()) {
            if (goal.attributes() == null || !"drive".equals(goal.attributes().get("source"))) {
                continue;
            }

            if (isFailureAbandoned(goal, counts, state)) {
                abandonments.add(goal.name());
                continue;
            }

            if (isDriveStale(goal, profile, state)) {
                abandonments.add(goal.name());
            }
        }

        return abandonments;
    }

    private boolean isFailureAbandoned(AgentGoal goal, Map<String, GoalOutcomeCounts> counts,
                                        GoalProposalState state) {
        GoalOutcomeCounts goalCounts = counts.get(goal.name());
        if (goalCounts != null && goalCounts.failureCount() >= config.failureAbandonmentThreshold()) {
            state.failureSuppressedGoalNames.add(goal.name());
            return true;
        }
        return false;
    }

    private boolean isDriveStale(AgentGoal goal, DriveProfile profile, GoalProposalState state) {
        String axisName = goal.attributes().get("driveAxis");
        if (axisName == null) {
            return false;
        }

        DriveAxis axis;
        try {
            axis = DriveAxis.valueOf(axisName);
        } catch (IllegalArgumentException e) {
            return false;
        }

        DriveIntensity intensity = profile.drives().get(axis);
        double currentIntensity = intensity != null ? intensity.intensity() : 0.0;

        if (currentIntensity < config.relevanceThreshold()) {
            Instant belowSince = state.driveGoalBelowThresholdSince
                    .computeIfAbsent(goal.name(), k -> Instant.now(clock));
            return Duration.between(belowSince, Instant.now(clock))
                    .compareTo(config.staleAfter()) >= 0;
        } else {
            state.driveGoalBelowThresholdSince.remove(goal.name());
            return false;
        }
    }

    private Map<String, GoalOutcomeCounts> loadOutcomeCounts(String agentId, String tenantId) {
        if (goalSignalStore.isEmpty()) {
            return Map.of();
        }
        try {
            return goalSignalStore.get().outcomeCounts(agentId, tenantId);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private List<DriveGoalProposal> evaluateEscalation(List<DriveGoalProposal> proposals,
                                                       NarrativeState narrative,
                                                       DriveProfile profile,
                                                       AgentDescriptor descriptor,
                                                       GoalProposalState state,
                                                       boolean newSynthesis) {
        if (escalationPolicy == null) return proposals;

        var context = new GoalEscalationContext(narrative, profile, descriptor);
        List<DriveGoalProposal> result = new ArrayList<>();

        for (var proposal : proposals) {
            EscalationResult escalation = escalationPolicy.evaluate(proposal, context);
            EscalationTracker tracker = state.escalationTrackers
                    .computeIfAbsent(proposal.goalName(), k -> new EscalationTracker());

            if (escalation != null && newSynthesis) {
                if (tracker.firstAlignedSynthesisAt == null) {
                    tracker.firstAlignedSynthesisAt = narrative.synthesisedAt();
                }
                tracker.alignedCycleCount++;

                if (tracker.alignedCycleCount >= escalationConfig.escalationCycles()) {
                    Instant now = Instant.now(clock);
                    var attrs = new HashMap<String, String>();
                    attrs.put("escalatedBy", "narrative");
                    attrs.put("escalation.theme", escalation.themeLabel());
                    attrs.put("escalation.escalatedAt", now.toString());
                    attrs.put("escalation.firstAlignedSynthesisAt",
                            tracker.firstAlignedSynthesisAt.toString());
                    attrs.put("escalation.lastAlignedSynthesisAt",
                            narrative.synthesisedAt().toString());
                    if (proposal.proposalAttributes() != null) {
                        attrs.putAll(proposal.proposalAttributes());
                    }
                    result.add(new DriveGoalProposal(proposal.axis(), proposal.goalName(),
                            proposal.goalDescription(), proposal.formationReason(),
                            proposal.driveIntensity(), escalation.priority(),
                            Map.copyOf(attrs)));
                    continue;
                }
            } else if (escalation == null && newSynthesis) {
                state.escalationTrackers.remove(proposal.goalName());
            }
            result.add(proposal);
        }

        return enforcePrimaryCap(result);
    }

    private List<DriveGoalProposal> enforcePrimaryCap(List<DriveGoalProposal> proposals) {
        List<DriveGoalProposal> escalated = proposals.stream()
                .filter(p -> p.suggestedPriority() == GoalPriority.PRIMARY)
                .sorted(Comparator.comparingDouble(DriveGoalProposal::driveIntensity).reversed())
                .toList();
        if (escalated.size() <= escalationConfig.maxPrimaryDriveGoals()) return proposals;

        Set<String> keepPrimary = new HashSet<>();
        for (int i = 0; i < escalationConfig.maxPrimaryDriveGoals(); i++) {
            keepPrimary.add(escalated.get(i).goalName());
        }
        return proposals.stream().map(p -> {
            if (p.suggestedPriority() == GoalPriority.PRIMARY
                    && !keepPrimary.contains(p.goalName())) {
                return new DriveGoalProposal(p.axis(), p.goalName(), p.goalDescription(),
                        p.formationReason(), p.driveIntensity(), null, null);
            }
            return p;
        }).toList();
    }

    private record DemotionSignals(List<PriorityAdjustment> adjustments,
                                    List<GovernanceAttributeUpdate> updates) {}

    private DemotionSignals evaluateDemotions(AgentDescriptor descriptor,
                                               NarrativeState narrative,
                                               GoalProposalState state,
                                               boolean newSynthesis) {
        List<PriorityAdjustment> adjustments = new ArrayList<>();
        List<GovernanceAttributeUpdate> updates = new ArrayList<>();

        for (AgentGoal goal : descriptor.goals()) {
            if (goal.priority() != GoalPriority.PRIMARY) continue;
            if (goal.attributes() == null || !"drive".equals(goal.attributes().get("source"))) continue;
            if (!"narrative".equals(goal.attributes().get("escalatedBy"))) continue;

            String themeLabel = goal.attributes().get("escalation.theme");
            if (themeLabel == null) continue;

            boolean aligned = false;
            for (var theme : narrative.themes()) {
                if (!theme.label().equalsIgnoreCase(themeLabel)) continue;
                String axisName = goal.attributes().get("driveAxis");
                if (axisName == null) break;
                try {
                    DriveAxis axis = DriveAxis.valueOf(axisName);
                    Double weight = theme.axisModulationWeights().get(axis);
                    if (weight != null && weight > escalationConfig.minAxisAlignmentWeight()
                            && theme.salience() > escalationConfig.escalationSalienceThreshold()) {
                        aligned = true;
                    }
                } catch (IllegalArgumentException ignored) {}
                break;
            }

            if (newSynthesis) {
                if (aligned) {
                    state.demotionMisalignedCycles.remove(goal.name());
                    updates.add(new GovernanceAttributeUpdate(goal.name(),
                            Map.of("escalation.lastAlignedSynthesisAt",
                                    narrative.synthesisedAt().toString())));
                } else {
                    int cycles = state.demotionMisalignedCycles
                            .merge(goal.name(), 1, Integer::sum);
                    if (cycles >= escalationConfig.demotionCycles()) {
                        adjustments.add(new PriorityAdjustment(goal.name(),
                                GoalPriority.SECONDARY,
                                "narrative alignment lost for " + cycles
                                + " synthesis cycles (theme: " + themeLabel + ")"));
                        state.demotionMisalignedCycles.remove(goal.name());
                    } else {
                        updates.add(new GovernanceAttributeUpdate(goal.name(),
                                Map.of("escalation.misalignedCycleCount",
                                        String.valueOf(cycles))));
                    }
                }
            }
        }
        return new DemotionSignals(adjustments, updates);
    }

    private List<DriveGoalProposal> evaluateCrossAxis(String agentId, String tenantId,
                                                       DriveProfile profile,
                                                       NarrativeState narrative) {
        List<DriveGoalProposal> compounds = new ArrayList<>();
        for (var theme : narrative.themes()) {
            var positiveAxes = theme.axisModulationWeights().entrySet().stream()
                    .filter(e -> e.getValue() > escalationConfig.crossAxisMinWeight())
                    .sorted(Map.Entry.<DriveAxis, Double>comparingByValue().reversed())
                    .toList();

            if (positiveAxes.size() < escalationConfig.minCrossAxisCount()) continue;

            DriveAxis dominant = positiveAxes.get(0).getKey();
            DriveAxis secondary = positiveAxes.get(1).getKey();

            var dominantIntensity = profile.drives().get(dominant);
            if (dominantIntensity == null) continue;

            String goalName = "compound-" + dominant.name().toLowerCase()
                    + "-" + secondary.name().toLowerCase()
                    + "-" + theme.label().replaceAll("[^a-zA-Z0-9-]", "").toLowerCase();

            var weightsStr = positiveAxes.stream()
                    .map(e -> e.getKey().name() + ":" + String.format("%.2f", e.getValue()))
                    .collect(Collectors.joining(","));

            var attrs = Map.of("crossAxisWeights", weightsStr);

            var proposal = new DriveGoalProposal(dominant, goalName,
                    "Compound goal: " + theme.label() + " across " + dominant + " and " + secondary,
                    "cross-axis theme '" + theme.label() + "' with weights: " + weightsStr,
                    dominantIntensity.intensity(), null, attrs);

            if (crossAxisEnricher != null) {
                var enriched = crossAxisEnricher.enrich(agentId, proposal, narrative, theme);
                if (enriched != null) proposal = enriched;
            }

            compounds.add(proposal);
        }
        return compounds;
    }


    record RequestedAbandonment(String goalName, String reason) {}

    static final class GoalProposalState {
        Instant                              lastProposalTimestamp;
        List<DriveGoalProposal>              cachedProposals = List.of();
        List<DriveGoalProposal>              registeredGoals = List.of();
        Map<String, List<DriveGoalProposal>> namespacedGoals = new HashMap<>();

        List<String>                   cachedAbandonments           = List.of();
        Map<String, Instant>           driveGoalBelowThresholdSince = new HashMap<>();
        Set<String>                    failureSuppressedGoalNames   = new HashSet<>();
        Instant                        lastSeenSynthesisAt;
        Map<String, EscalationTracker> escalationTrackers           = new HashMap<>();
        Map<String, Integer>           demotionMisalignedCycles     = new HashMap<>();
        List<RequestedAbandonment>     requestedAbandonments        = new java.util.concurrent.CopyOnWriteArrayList<>();
        List<PriorityAdjustment>       requestedDemotions           = new java.util.concurrent.CopyOnWriteArrayList<>();
    }

    static final class EscalationTracker {
        Instant firstAlignedSynthesisAt;
        int alignedCycleCount;
    }

    /** The agent's goal proposal state as plain values, or null when it has none. */
    public io.casehub.neocortex.cognition.snapshot.@Nullable GoalProposalSnapshot snapshot(String agentId, String tenantId) {
        String key = agentId + ":" + tenantId;
        var lastTickCall = lastTickTimes.get(key);
        var state = states.get(key);
        if (state == null && lastTickCall == null) {return null;}
        if (state == null) {
            return new io.casehub.neocortex.cognition.snapshot.GoalProposalSnapshot(null, List.of(), List.of(), Map.of(),
                    List.of(), Map.of(), Set.of(), null, Map.of(), Map.of(), List.of(), List.of(), lastTickCall);
        }
        return withLock(key, () -> {
            var namespaced = new java.util.TreeMap<String, List<DriveGoalProposal>>(state.namespacedGoals);
            var escalations = new java.util.TreeMap<String, io.casehub.neocortex.cognition.snapshot.GoalProposalSnapshot.Escalation>();
            state.escalationTrackers.forEach((name, t) -> escalations.put(name,
                    new io.casehub.neocortex.cognition.snapshot.GoalProposalSnapshot.Escalation(
                            t.firstAlignedSynthesisAt, t.alignedCycleCount)));
            var abandonments = state.requestedAbandonments.stream()
                    .map(r -> new io.casehub.neocortex.cognition.snapshot.GoalProposalSnapshot.Abandonment(r.goalName(), r.reason()))
                    .toList();
            return new io.casehub.neocortex.cognition.snapshot.GoalProposalSnapshot(
                    state.lastProposalTimestamp, state.cachedProposals, state.registeredGoals, namespaced,
                    state.cachedAbandonments, new java.util.TreeMap<>(state.driveGoalBelowThresholdSince),
                    new java.util.TreeSet<>(state.failureSuppressedGoalNames), state.lastSeenSynthesisAt, escalations,
                    new java.util.TreeMap<>(state.demotionMisalignedCycles), abandonments,
                    List.copyOf(state.requestedDemotions), lastTickCall);
        });
    }

    /** Replaces the agent's goal proposal state with a saved one; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable GoalProposalSnapshot snapshot) {
        String key = agentId + ":" + tenantId;
        withLock(key, () -> {
            states.remove(key);
            lastTickTimes.remove(key);
            if (snapshot == null) {return null;}
            if (snapshot.lastTickCall() != null) {lastTickTimes.put(key, snapshot.lastTickCall());}
            var state = new GoalProposalState();
            state.lastProposalTimestamp = snapshot.lastProposal();
            state.cachedProposals = List.copyOf(snapshot.cachedProposals());
            state.registeredGoals = List.copyOf(snapshot.registeredGoals());
            state.namespacedGoals.putAll(snapshot.namespacedGoals());
            state.cachedAbandonments = List.copyOf(snapshot.cachedAbandonments());
            state.driveGoalBelowThresholdSince.putAll(snapshot.belowThresholdSince());
            state.failureSuppressedGoalNames.addAll(snapshot.failureSuppressedGoalNames());
            state.lastSeenSynthesisAt = snapshot.lastSeenSynthesis();
            snapshot.escalations().forEach((name, e) -> {
                var t = new EscalationTracker();
                t.firstAlignedSynthesisAt = e.firstAlignedSynthesisAt();
                t.alignedCycleCount = e.alignedCycleCount();
                state.escalationTrackers.put(name, t);
            });
            state.demotionMisalignedCycles.putAll(snapshot.demotionMisalignedCycles());
            for (var a : snapshot.requestedAbandonments()) {
                state.requestedAbandonments.add(new RequestedAbandonment(a.goalName(), a.reason()));
            }
            state.requestedDemotions.addAll(snapshot.requestedDemotions());
            if (snapshot.lastProposal() != null || !snapshot.cachedProposals().isEmpty()
                || !snapshot.registeredGoals().isEmpty() || !snapshot.namespacedGoals().isEmpty()
                || !snapshot.cachedAbandonments().isEmpty() || !snapshot.belowThresholdSince().isEmpty()
                || !snapshot.failureSuppressedGoalNames().isEmpty() || snapshot.lastSeenSynthesis() != null
                || !snapshot.escalations().isEmpty() || !snapshot.demotionMisalignedCycles().isEmpty()
                || !snapshot.requestedAbandonments().isEmpty() || !snapshot.requestedDemotions().isEmpty()) {
                states.put(key, state);
            }
            return null;
        });
    }

    /**
     * The agent is active: its core ticked, or one of this orchestrator's writers was called. Idle eviction
     * is measured from the last activity, not only from the last call to {@code tick}: state written through
     * another entry point, or held for an agent whose core keeps ticking while this orchestrator's own tick is
     * not called (it is gated, or host-called), is not evicted because another agent's ticks triggered an
     * eviction pass (A15, the same defect class as the appraisal and interaction-ledger eviction).
     */
    public void noteActivity(String agentId, String tenantId) {
        lastTickTimes.put(agentId + ":" + tenantId, clock.instant());
    }

    public void evictIdle(java.time.Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        lastTickTimes.entrySet().removeIf(e -> {
            if (e.getValue().isBefore(cutoff)) {
                var key = e.getKey();
                states.remove(key);
                tickLocks.remove(key);
                return true;
            }
            return false;
        });
    }

    private <T> T withLock(String key, Supplier<T> action) {
        var lock = tickLocks.computeIfAbsent(key, k -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
