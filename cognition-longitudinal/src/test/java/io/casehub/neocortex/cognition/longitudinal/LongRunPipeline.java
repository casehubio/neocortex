package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitiveAttentionMediator;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.core.ConsolidationMediator;
import io.casehub.neocortex.cognition.core.DefaultCognitiveResourcePool;
import io.casehub.neocortex.cognition.dissonance.DissonanceDetectionConfig;
import io.casehub.neocortex.cognition.dissonance.LongitudinalDissonanceAccess;
import io.casehub.neocortex.cognition.drive.AffiliationDrive;
import io.casehub.neocortex.cognition.drive.AutonomyDrive;
import io.casehub.neocortex.cognition.drive.CompetenceDrive;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.goal.GoalEscalationConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import io.casehub.neocortex.cognition.gut.GutFeelingParticipant;
import io.casehub.neocortex.cognition.innerlife.InnerLifeConfig;
import io.casehub.neocortex.cognition.innerlife.InnerLifeOrchestrator;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelMemory;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeConfig;
import io.casehub.neocortex.cognition.narrative.NarrativeMemory;
import io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.regulation.RegulationContext;
import io.casehub.neocortex.cognition.salience.ConcernBasedSalienceStrategy;
import io.casehub.neocortex.cognition.salience.EntityAwareSalienceStrategy;
import io.casehub.neocortex.cognition.situational.PersonalityStateIntegrator;
import io.casehub.neocortex.cognition.situational.PersonalityStateService;
import io.casehub.neocortex.cognition.situational.SituationalDetector;
import io.casehub.neocortex.cognition.situational.SituationalPersonalityConfig;
import io.casehub.neocortex.cognition.situational.SituationalPersonalityConfigLoader;
import io.casehub.neocortex.cognition.strategy.StrategyLearningConfig;
import io.casehub.neocortex.cognition.strategy.StrategyLearningOrchestrator;
import io.casehub.neocortex.cognition.strategy.StrategyMemory;
import io.casehub.neocortex.cognition.temporal.DefaultReflectionRetrievalOrchestrator;
import io.casehub.neocortex.cognition.temporal.DefaultTemporalFocusOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfileMemory;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer;
import io.casehub.neocortex.mindmap.intelligence.InformationGapDetector;
import io.casehub.platform.api.identity.CurrentPrincipal;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The full cognitive pipeline assembled by hand, the way {@code CognitionCoreFactory} assembles it from the
 * default beans, over in-memory stores and a {@link ScriptedModel}.
 *
 * <p>Clock control. Every component is built on the {@link SimClock}, through its clock constructor or
 * setter, and the builder's {@code clock(clock)} puts everything the core constructs on it. What still
 * reads the wall clock is outside the cognition modules: the in-memory MindMap and CBR stores
 * ({@code InMemoryMindMapStore}, {@code InMemoryCbrRecordStore}) stamp their own times, and memory ids
 * ({@code MonotonicId}) carry wall-clock milliseconds.
 */
public final class LongRunPipeline {

    public static final String TENANT = "tenant-long";
    public static final Instant START = Instant.parse("2026-01-05T08:00:00Z");

    public final SimClock clock = new SimClock(START);
    public final ScriptedModel model;
    public final InMemoryMindMapStore mindMap = new InMemoryMindMapStore();
    public final InMemoryMemoryStore memory = new InMemoryMemoryStore(principal(), clock);
    public final CountingCbrRecordStore cbr = new CountingCbrRecordStore();
    public final InMemoryCapsEngine caps = new InMemoryCapsEngine();
    public final EffectiveCognitiveDefaults defaults = EffectiveCognitiveDefaults.forTesting(clock);
    public final DefaultCognitiveResourcePool pool = new DefaultCognitiveResourcePool(defaults, clock);
    public final MoodOrchestrator mood;
    public final DriveOrchestrator drives;
    public final CuriosityDrive curiosity;
    public final UserModelOrchestrator userModel;
    public final MentalModelOrchestrator mentalModel;
    public final StrategyLearningOrchestrator strategy;
    public final NarrativeOrchestrator narrative;
    public final GoalProposalOrchestrator goals;
    public final PersonalityStateService personalityState;
    public final CognitionCore core;

    private final Map<String, AgentDescriptor> descriptors = new LinkedHashMap<>();
    private final Map<String, Profiles> profiles = new LinkedHashMap<>();
    private int tick;
    public final boolean deterministicIds;
    /** True when this pipeline was assembled on the host path ({@link HostPath}). */
    public final boolean hostPath;
    /** The host path's journal totals; null on the hand-built path. */
    final @org.jspecify.annotations.Nullable HostJournal journal;

    public LongRunPipeline(ScriptedModel model) {
        this(model, CognitionConfig.all());
    }

    public LongRunPipeline(ScriptedModel model, CognitionConfig config) {
        this(model, config, new Options(null, true, null, null, null));
    }

    /** With {@code interactionDynamics} the subsystem added in 05a4529 is wired, on the simulated clock. */
    public LongRunPipeline(ScriptedModel model, CognitionConfig config, boolean interactionDynamics) {
        this(model, config, new Options(interactionDynamics, true, null, null, null));
    }

    /**
     * With {@code experienceHygiene} the core gets the experience-memory hygiene the builder wires
     * for the {@code memoryHygiene} flag; without it a no-op hygiene (as before the hygiene wiring).
     */
    public LongRunPipeline(ScriptedModel model, CognitionConfig config, boolean interactionDynamics,
                           boolean experienceHygiene) {
        this(model, config, new Options(interactionDynamics, experienceHygiene, null, null, null));
    }

    /**
     * Which optional subsystems the pipeline wires. A null switch means the scenario did not choose: the
     * hand-built assembly leaves the subsystem out (as it always has), the host path wires it as
     * {@code CognitionCoreFactory} does when the config enables it. A switch set by the scenario (an A/B arm)
     * is honoured on both paths.
     *
     * @param anticipation    standing prospects over the MindMap store, on the simulated clock
     * @param socialInference hidden-role inference ({@code InMemorySocialInference})
     * @param habitConfig     habit rendering config (null = defaults)
     */
    public record Options(@org.jspecify.annotations.Nullable Boolean interactionDynamics,
                          @org.jspecify.annotations.Nullable Boolean experienceHygiene,
                          @org.jspecify.annotations.Nullable Boolean anticipation,
                          @org.jspecify.annotations.Nullable Boolean socialInference,
                          io.casehub.neocortex.cognition.habit.@org.jspecify.annotations.Nullable HabitConfig habitConfig) {
        /**
         * Every optional subsystem on.
         */
        public static Options all() {return new Options(true, true, true, true, null);}
    }

    public LongRunPipeline(ScriptedModel model, CognitionConfig config, Options options) {
        this(model, config, options, false);
    }

    /**
     * With {@code deterministicIds} every store and id source of the pipeline counts ids from one.
     *
     * <p>Two assemblies. <b>Hand-built</b> (the default; every existing report): the collaborators listed
     * in the builder call below and nothing else. <b>Host path</b> (while {@link HostPath} is on): the same
     * collaborators plus what a host gets from {@code CognitionCoreFactory} over the production default
     * beans and does not get here otherwise: interaction dynamics, anticipation and social inference (each
     * as its config flag says, unless the scenario chose), cognitive goals with the goal-emotion mood
     * bridge, sub-thoughts, the cognitive profile and domain activation (both {@code @ApplicationScoped}
     * beans of cognitive-index), idle-state cache eviction on the pipeline clock, the relationship-aware
     * appraisal strategy and the curiosity section reading the drive's own deprivation bias (the factory's
     * {@code appraisalStrategy} and {@code curiosity} defaults), a cognitive journal ({@link HostJournal})
     * and counted ids with every store on the simulated clock (as a replayable host, e.g. cognition's
     * {@code FlowHost}). The CAPS engine is the same class on both paths ({@code InMemoryCapsEngine} is
     * {@code VolatileCapsEngine}, the factory default), initialised up front by the harness exactly as the
     * core would initialise it lazily on the first tick.
     */
    public LongRunPipeline(ScriptedModel model, CognitionConfig config, Options options, boolean deterministicIds) {
        boolean host = HostPath.active();
        this.hostPath = host;
        this.journal = host ? new HostJournal() : null;
        if (journal != null) {HostPath.register(journal);}
        deterministicIds = deterministicIds || uses(host, "ids");
        this.deterministicIds = deterministicIds;
        if (deterministicIds) {
            // Every store on the simulated clock and counting its ids: the run replays exactly.
            mindMap.setClock(clock);
            mindMap.setIdSource(io.casehub.neocortex.cognitive.world.IdSource.sequence("node"));
            memory.setIdSource(io.casehub.neocortex.cognitive.world.IdSource.sequence("mem"));
            cbr.setClock(clock);
            cbr.setIdSource(io.casehub.neocortex.cognitive.world.IdSource.sequence("case"));
        }
        boolean interactionDynamics = chosen(options.interactionDynamics(),
                                             uses(host, "interaction-dynamics") && config.interactionDynamicsEnabled());
        boolean experienceHygiene = chosen(options.experienceHygiene(), true);
        boolean anticipation = chosen(options.anticipation(), uses(host, "anticipation") && config.anticipationEnabled());
        boolean socialInference = chosen(options.socialInference(), uses(host, "social-inference") && config.socialInferenceEnabled());
        this.model = model;
        var pipeline = model.pipeline();
        ReflectionOrchestrator noReflections = (agentId, tenantId, since, max) -> List.of();

        mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
        narrative = new NarrativeOrchestrator(new NarrativeMemory(cbr, NarrativeConfig.defaults()), clock);
        var userMemory = new UserProfileMemory(cbr, UserModelConfig.defaults());
        userMemory.setClock(clock);
        userModel = new UserModelOrchestrator(userMemory, UserModelConfig.defaults(), pipeline, null, clock);
        var mentalMemory = new MentalModelMemory(cbr, MentalModelConfig.defaults());
        mentalMemory.setClock(clock);
        mentalModel = new MentalModelOrchestrator(mentalMemory, MentalModelConfig.defaults(), clock, pipeline);
        var strategyMemory = new StrategyMemory(cbr, StrategyLearningConfig.defaults());
        strategyMemory.setClock(clock);
        strategy = new StrategyLearningOrchestrator(strategyMemory,
                                                    noReflections, StrategyLearningConfig.defaults(), clock,
                                                    pipeline, null, defaults);
        var channelComputer = new CuriosityChannelComputer();
        curiosity = new CuriosityDrive(new InformationGapDetector(mindMap), channelComputer, 0.5);
        var driveConfig = DriveConfig.defaults();
        drives = new DriveOrchestrator(curiosity, new CompetenceDrive(strategy),
                                       new AffiliationDrive(userModel, driveConfig.affiliationDecayThreshold(),
                                                            driveConfig.affiliationStaleDuration(), clock),
                                       new AutonomyDrive(mentalModel, driveConfig.autonomyConfidenceFloor()),
                                       mood, new DriveComposer(), driveConfig, clock, narrative);
        goals = new GoalProposalOrchestrator(drives, List.of(), null, null, Optional.empty(), narrative,
                                             null, null, GoalProposalConfig.defaults(),
                                             GoalEscalationConfig.defaults(), clock, null, mood, memory);
        var innerLife = new InnerLifeOrchestrator(noReflections, List.of(), InnerLifeConfig.defaults(),
                                                  drives, pipeline, clock);
        var consolidationMediator = new ConsolidationMediator();
        consolidationMediator.setClock(clock);
        MemoryHygieneOrchestrator noHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String agentId, String tenantId) {}

            @Override public KnowledgeGapSummary knowledgeGaps(String agentId, String tenantId) {
                return KnowledgeGapSummary.empty();
            }
        };

        SituationalPersonalityConfig sitConfig = new SituationalPersonalityConfigLoader()
                .loadFromClasspath("situational-personality.yaml");
        personalityState = new PersonalityStateService(mindMap, Set.of(
                "Anxiousness", "Emotional Lability", "Withdrawal", "Impulsivity", "Risk Taking",
                "Suspiciousness", "Intimacy Avoidance", "Callousness", "Manipulativeness", "Grandiosity",
                "Deceitfulness", "Attention Seeking", "Hostility"));
        var d = DissonanceDetectionConfig.defaults();
        var dissonanceConfig = new DissonanceDetectionConfig(true, d.decayRate(), d.resolutionThreshold(),
                d.renderingThreshold(), d.maxRendered(), d.arousalWeight(), d.arousalCap(), d.pleasureWeight(),
                d.pleasureCap(), d.dominanceWeight(), d.dominanceCap(), d.copingTriggerThreshold());

        var builder = CognitivePipelineBuilder.create(mood, drives)
                .userModel(userModel).mentalModel(mentalModel).strategy(strategy).narrative(narrative)
                .goals(goals).memoryHygiene(experienceHygiene ? null : noHygiene).innerLife(innerLife).config(config)
                // As CognitionCoreFactory does: hygiene of experience memories, on the pipeline clock.
                .experienceHygiene(memory, null)
                .mindMapStore(mindMap)
                .attentionMediator(new CognitiveAttentionMediator())
                .temporalFocus(new DefaultTemporalFocusOrchestrator(q -> List.of(), defaults, clock))
                .reflectionOrchestrator(new DefaultReflectionRetrievalOrchestrator(memory))
                .consolidationMediator(consolidationMediator)
                .sessionPipeline(pipeline)
                .effectiveDefaults(defaults)
                .appraisal(uses(host, "appraisal") ? hostAppraisal(pipeline, clock) : new LlmAppraisalStrategy(pipeline),
                           new EntityAwareSalienceStrategy(new ConcernBasedSalienceStrategy()))
                .situationClassifier(new RuleBasedSituationClassifier(caps.topology()))
                .gutFeeling(memory)
                .situationalPersonality(personalityState, new SituationalDetector(sitConfig),
                                        new PersonalityStateIntegrator(sitConfig.dynamics()), sitConfig)
                .dissonance(LongitudinalDissonanceAccess.create(mindMap, dissonanceConfig), dissonanceConfig)
                .cognitiveResourcePool(pool)
                .capsEngine(caps)
                .searchBudget(curiosity, pool)
                // The factory passes no deprivation bias (the section reads the drive's own); the hand-built
                // assembly has always passed 0.0.
                .curiosity(curiosity, channelComputer, uses(host, "curiosity") ? Double.NaN : 0.0, 0.4)
                .interactionDynamics(interactionDynamics
                        ? new io.casehub.neocortex.cognition.interaction.InteractionDynamics(
                                io.casehub.neocortex.cognition.interaction.InteractionDynamicsConfig.defaults(), clock)
                        : null)
                .clock(clock);
        if (anticipation) {
            builder.anticipation(new io.casehub.neocortex.cognitive.index.prospect.StandingProspects(
                    mindMap, memory, clock, io.casehub.neocortex.cognitive.index.prospect.AnticipationConfig.defaults()), clock);
        }
        if (deterministicIds) {
            builder.idSource(io.casehub.neocortex.cognitive.world.IdSource.sequence("core"));
        }
        if (socialInference) {
            builder.socialInference(new io.casehub.neocortex.social.inference.InMemorySocialInference());
        }
        if (options.habitConfig() != null) {
            builder.habitConfig(options.habitConfig());
        }
        if (host) {
            // What CognitionCoreFactory adds over the production default beans (see the constructor's javadoc).
            builder.cognitiveJournal(journal);
            if (uses(host, "cache-eviction")) {
                builder.cacheEviction(new io.casehub.neocortex.cognition.core.CacheEvictionScheduler(clock));
            }
        }
        if (uses(host, "sub-thoughts")) {
            var subThoughts = new io.casehub.neocortex.cognition.subthought.SubThoughtTickParticipant(
                    new io.casehub.neocortex.cognition.subthought.RuleBasedSubThoughtExtractor(), mentalModel,
                    (a, t) -> Set.of());
            subThoughts.setClock(clock);
            builder.subThoughts(subThoughts);
        }
        if (uses(host, "cognitive-profile")) {
            builder.cognitiveProfile(new io.casehub.neocortex.cognitive.index.CognitiveProfile(mindMap, memory))
                   .domainActivation(new io.casehub.neocortex.cognitive.index.DomainActivation(mindMap, memory));
        }
        if (uses(host, "cognitive-goals")) {
            var goalConfig = io.casehub.neocortex.cognition.goal.CognitiveGoalConfig.defaults();
            // As CognitionOrchestratorDefaults.cognitiveGoalOrchestrator: resting mood from the agent's derived baseline.
            var cognitiveGoals = new io.casehub.neocortex.cognition.goal.CognitiveGoalOrchestrator(
                    mindMap, new io.casehub.neocortex.mindmap.intelligence.HeuristicGoalAppraisal(clock), memory,
                    goalConfig, this::restingMood, clock);
            builder.cognitiveGoalOrchestrator(cognitiveGoals)
                   .cognitiveGoalConfig(goalConfig)
                   .goalEmotionMoodBridge(new io.casehub.neocortex.cognition.mood.GoalEmotionMoodBridge(cognitiveGoals, mood));
        }
        core = builder.build();

        // As CognitionCoreFactory does: mood history is what affect correlation and the gut-feeling
        // fallback read.
        core.setMoodPersister(state -> memory.store(io.casehub.neocortex.memory.mood.MoodEvents.toMemoryInput(state)));
    }

    /**
     * Whether a host-path addition is wired: on the host path, unless named in the system property
     * {@code longitudinal.host.without} (comma-separated: interaction-dynamics, anticipation, social-inference,
     * ids, appraisal, curiosity, cache-eviction, sub-thoughts, cognitive-profile, cognitive-goals). The property
     * is for attributing a host-path difference to one addition by removing it; the module's runs leave it unset.
     */
    static boolean uses(boolean host, String addition) {
        if (!host) {return false;}
        var without = System.getProperty("longitudinal.host.without", "");
        return !java.util.Arrays.asList(without.split(",")).contains(addition);
    }

    /** The scenario's choice when it made one, otherwise the assembly's default. */
    private static boolean chosen(@org.jspecify.annotations.Nullable Boolean choice, boolean otherwise) {
        return choice != null ? choice : otherwise;
    }

    /** CognitionDefaultBeans.appraisalStrategy: relationship-aware, on the pipeline clock. */
    private static LlmAppraisalStrategy hostAppraisal(io.casehub.platform.agent.session.SessionPipeline pipeline,
                                                      java.time.Clock clock) {
        var strategy = new LlmAppraisalStrategy(pipeline, true);
        strategy.setClock(clock);
        return strategy;
    }

    private io.casehub.neocortex.cognitive.PadProjection restingMood(String agentId, String tenantId) {
        var b = defaults.forAgentOrDefaults(tenantId, agentId).moodBaseline();
        return b != null ? new io.casehub.neocortex.cognitive.PadProjection(b.pleasure(), b.arousal(), b.dominance())
                         : new io.casehub.neocortex.cognitive.PadProjection(0, 0, 0);
    }

    // ------------------------------------------------------------------ world

    /**
     * The world save point over this pipeline: the stores the builder registered (MindMap, memory,
     * CAPS, defaults, hygiene) plus the CBR store, the agents added, and the simulated clock. Hosts
     * add the consolidation phases and trackers they run with {@code with(name, component)}.
     */
    public io.casehub.neocortex.cognition.world.CognitiveWorld world() {
        return io.casehub.neocortex.cognition.world.CognitiveWorld.of(core, TENANT)
                .with("cbr", cbr).agents(descriptors.keySet()).clock(clock);
    }

    // ------------------------------------------------------------------ agents

    /** An agent from a descriptor built by the test (no {@link Profiles} entry). */
    public AgentDescriptor addAgent(String agentId, AgentDescriptor descriptor) {
        descriptors.put(agentId, descriptor);
        return descriptor;
    }

    public AgentDescriptor addAgent(String agentId, Profiles profile) {
        var descriptor = profile.descriptor(agentId, TENANT);
        descriptors.put(agentId, descriptor);
        profiles.put(agentId, profile);
        return descriptor;
    }

    /** CAPS state is created by consolidation in production; the harness creates it up front. */
    public void initialiseCaps(String agentId) {
        var view = io.casehub.neocortex.cognitive.eidos.EidosCognitiveProfileBridge.toDescriptorView(descriptors.get(agentId));
        defaults.updateBase(TENANT, view, "harness-init");
        CognitiveDefaults cd = defaults.forAgentOrDefaults(TENANT, agentId);
        DispositionAxes axes = view.disposition();
        if (cd.copingDefaults() != null) {
            caps.initializeAgent(TENANT, agentId, axes, cd.copingDefaults());
        } else {
            caps.initializeAgent(TENANT, agentId, axes);
        }
    }

    public CapsEngine capsEngine() {return caps;}

    public io.casehub.neocortex.cognition.situational.SituationalPersonalityParticipant situational() {
        return (io.casehub.neocortex.cognition.situational.SituationalPersonalityParticipant)
                getField(core, "situationalPersonalityParticipant");
    }

    // ------------------------------------------------------------------ ticking

    /** One host step: advance the clock, tick, and (when the event is an exchange) record the interaction. */
    public void step(String agentId, Duration advance, String observation, String partner) {
        clock.advance(advance);
        tick++;
        Set<String> subjects = partner != null ? Set.of(partner) : Set.of();
        RegulationContext regCtx = partner != null ? new RegulationContext(null, List.of(partner), null) : null;
        core.tick(agentId, TENANT, descriptors.get(agentId), (a, t) -> subjects, observation, partner, regCtx);
        if (observation != null && partner != null) {
            core.recordInteraction(agentId, TENANT, partner, observation, "I hear you.");
        }
    }

    public int tickCount() {return tick;}

    // ------------------------------------------------------------------ observation

    public AppraisalTickParticipant appraisal() {return core.appraisalParticipant();}

    public GutFeelingParticipant gut() {return (GutFeelingParticipant) getField(core, "gutFeelingParticipant");}

    public String renderPrompt(String agentId, String partner) {
        var ctx = new CognitionRenderContext(agentId, TENANT, partner, core.activatedDriveCategories(agentId, TENANT));
        var parts = new ArrayList<String>();
        for (CognitionPromptRenderer s : core.promptSections(agentId, TENANT)) {
            try {
                var text = s.render(ctx);
                if (text != null && !text.isBlank()) {parts.add(text);}
            } catch (RuntimeException e) {
                parts.add("[render failed: " + s.getClass().getSimpleName() + ": " + e + "]");
            }
        }
        return String.join("\n\n", parts);
    }

    public Map<String, String> renderSections(String agentId, String partner) {
        var ctx = new CognitionRenderContext(agentId, TENANT, partner, core.activatedDriveCategories(agentId, TENANT));
        var out = new LinkedHashMap<String, String>();
        int i = 0;
        for (CognitionPromptRenderer s : core.promptSections(agentId, TENANT)) {
            String name = sectionName(s) + "#" + (i++);
            try {
                var text = s.render(ctx);
                if (text != null && !text.isBlank()) {out.put(name, text);}
            } catch (RuntimeException e) {
                out.put(name, "[render failed: " + e + "]");
            }
        }
        return out;
    }

    static String sectionName(CognitionPromptRenderer s) {
        Object inner = s;
        for (int depth = 0; depth < 5; depth++) {
            Object v = tryField(inner, "delegate");
            if (v instanceof CognitionPromptRenderer r) {inner = r;} else {break;}
        }
        var tag = s.blockTag();
        return inner.getClass().getSimpleName() + (tag != null ? "[" + tag.name() + "]" : "");
    }

    /** A flat record of the main state variables after the last tick. */
    public Map<String, Object> snapshot(String agentId, String partner) {
        var row = new LinkedHashMap<String, Object>();
        row.put("tick", tick);
        row.put("minutes", Duration.between(START, clock.instant()).toMinutes());
        var m = mood.currentMood(agentId, TENANT);
        row.put("P", m.map(x -> x.pleasure()).orElse(Double.NaN));
        row.put("A", m.map(x -> x.arousal()).orElse(Double.NaN));
        row.put("D", m.map(x -> x.dominance()).orElse(Double.NaN));
        var dp = drives.currentDrives(agentId, TENANT);
        for (var axis : DriveAxis.values()) {
            row.put("drive_" + axis.name().toLowerCase(),
                    dp.map(p -> p.drives().get(axis)).map(i -> i.intensity()).orElse(Double.NaN));
        }
        row.put("drive_composite", dp.map(p -> p.compositeMotivation()).orElse(Double.NaN));
        row.put("drive_dominant", dp.map(p -> p.dominantDrive().name()).orElse(""));
        var budget = core.searchBudgetParticipant() != null
                     ? core.searchBudgetParticipant().currentBudget(agentId, TENANT) : Optional.<io.casehub.neocortex.cognition.search.SearchBudget>empty();
        row.put("sb_breadth", budget.map(b -> b.breadth()).orElse(Double.NaN));
        row.put("sb_laterality", budget.map(b -> b.laterality()).orElse(Double.NaN));
        row.put("sb_depth", budget.map(b -> b.depth()).orElse(Double.NaN));
        row.put("sb_convergence", budget.map(b -> b.convergence()).orElse(Double.NaN));
        row.put("pool", pool.currentDepletion(agentId, TENANT));
        var app = appraisal();
        var fresh = app.freshResult(agentId, TENANT);
        row.put("fresh", fresh.isPresent());
        var cur = app.currentResult(agentId, TENANT);
        var peak = cur.flatMap(r -> r.emotions().stream().max(java.util.Comparator.comparingDouble(e -> e.intensity())));
        row.put("peak_emotion", peak.map(e -> e.type().name()).orElse(""));
        row.put("peak_intensity", peak.map(e -> e.intensity()).orElse(0.0));
        row.put("n_emotions", cur.map(r -> r.emotions().size()).orElse(0));
        var hab = app.currentHabituation(agentId, TENANT);
        row.put("hab_stimuli", hab != null ? hab.observationCounts().size() : 0);
        row.put("hab_max_count", hab != null ? hab.observationCounts().values().stream().mapToInt(Integer::intValue).max().orElse(0) : 0);
        var reg = core.regulationParticipant() != null ? core.regulationParticipant().currentResult(agentId, TENANT) : Optional.<io.casehub.neocortex.cognition.regulation.EmotionRegulationResult>empty();
        row.put("reg_strategy", reg.map(r -> r.strategy().name()).orElse(""));
        row.put("reg_after", reg.map(r -> r.regulatedIntensity()).orElse(Double.NaN));
        var sit = situational();
        var snap = sit != null ? sit.currentSnapshot(agentId, TENANT) : Optional.<io.casehub.neocortex.cognition.trace.PipelineTrace.SituationalPersonalitySnapshot>empty();
        row.put("sit_stress", snap.map(s -> s.modeIntensities().getOrDefault("STRESS", 0.0)).orElse(0.0));
        row.put("sit_flow", snap.map(s -> s.modeIntensities().getOrDefault("FLOW", 0.0)).orElse(0.0));
        row.put("sit_aff_winner", snap.map(s -> Objects.toString(s.affectiveWinner(), "")).orElse(""));
        row.put("sit_anx_shift", snap.map(s -> s.facetDisplacements().getOrDefault("Anxiousness", 0.0)).orElse(0.0));
        row.put("sit_hostility_shift", snap.map(s -> s.facetDisplacements().getOrDefault("Hostility", 0.0)).orElse(0.0));
        if (partner != null) {
            var tom = mentalModel.tomPosterior(agentId, partner, TENANT);
            row.put("tom_valence", tom.map(t -> t.dominantValence()).orElse(""));
            row.put("tom_distressed", tom.map(t -> t.distressed()).orElse(Double.NaN));
            row.put("tom_positive", tom.map(t -> t.positive()).orElse(Double.NaN));
            var profile = userModel.currentProfile(agentId, partner, TENANT);
            row.put("um_familiarity", profile != null ? profile.familiarityScore() : Double.NaN);
            row.put("um_acquaintance", profile != null ? profile.acquaintance() : Double.NaN);
            row.put("um_stage", profile != null ? profile.relationshipStage() : "");
            row.put("um_pos", profile != null ? profile.positiveSignals() : 0);
            row.put("um_neg", profile != null ? profile.negativeSignals() : 0);
            var trust = userModel.relationalTrust(agentId, partner, TENANT);
            row.put("um_trust", trust != null ? trust.value() : Double.NaN);
            row.put("um_wariness", trust != null ? trust.wariness() : Double.NaN);
        }
        var g = gut() != null ? gut().currentResult(agentId, TENANT) : Optional.<io.casehub.neocortex.cognition.gut.GutFeeling>empty();
        row.put("gut", g.map(x -> x.valence().name() + String.format(java.util.Locale.ROOT, "%.2f", x.intensity())).orElse(""));
        row.put("model_calls", model.totalCalls());
        row.put("memories", memoryCount());
        return row;
    }

    public int memoryCount() {
        Object m = tryField(memory, "store");
        if (m instanceof Map<?, ?> map) {
            return map.values().stream().mapToInt(v -> v instanceof java.util.Collection<?> c ? c.size() : 0).sum();
        }
        return -1;
    }

    public int mindMapNodeCount() {
        return mindMap.search(MindMapQuery.of(TENANT, 1_000_000).withIncludeSuperseded(true)).size();
    }

    // ------------------------------------------------------------------ reflection helpers

    static Object tryField(Object target, String name) {
        try {
            return getField(target, name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static Object getField(Object target, String name) {
        Class<?> c = target.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalArgumentException("no field " + name + " on " + target.getClass());
    }

    static void setField(Object target, String name, Object value) {
        Class<?> c = target.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalArgumentException("no field " + name + " on " + target.getClass());
    }

    private static CurrentPrincipal principal() {
        return new CurrentPrincipal() {
            @Override public String actorId() {return "longitudinal";}
            @Override public Set<String> groups() {return Set.of();}
            @Override public String tenancyId() {return TENANT;}
            @Override public boolean isCrossTenantAdmin() {return true;}
        };
    }

    static final Map<String, Object> NONE = new ConcurrentHashMap<>();
}
