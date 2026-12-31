package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodSignal;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.cognitive.index.RelationalSchema;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class AppraisalTickParticipant implements CognitionTickParticipant {

    private final SalienceStrategy salienceStrategy;
    private final AppraisalStrategy appraisalStrategy;
    private final DriveOrchestrator driveOrchestrator;
    private final MoodOrchestrator moodOrchestrator;
    private final @Nullable EffectiveCognitiveDefaults effectiveDefaults;
    private final CognitionConfig config;
    private final @Nullable MindMapStore mindMapStore;
    private final io.casehub.neocortex.cognition.relationship.@Nullable RelationalSchemaResolver schemaResolver;

    private static final String DRIVE_INTENSITY_KIND = "drive-intensity";
    private final AppraisalThresholds thresholds;

    private final ConcurrentHashMap<String, AppraisalResult> results = new ConcurrentHashMap<>();
    private final java.util.Set<String> freshThisTick = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, HabituationState> habituationStates = new ConcurrentHashMap<>();
    /** Supplies the fear and hope an agent has been holding about what an observation concerns. */
    @FunctionalInterface
    public interface StandingPriorSource {
        ProspectEmotions.Prior priorFor(String agentId, String tenantId, @org.jspecify.annotations.Nullable String observation);

        /**
         * The appraisal of this observation produced these outcome emotions from a held prior.
         * The source decides which of its prospects that settles.
         */
        default void outcome(String agentId, String tenantId, @org.jspecify.annotations.Nullable String observation,
                             java.util.Set<io.casehub.neocortex.cognitive.EmotionType> outcomeEmotions) {}
    }

    private volatile @org.jspecify.annotations.Nullable StandingPriorSource standingPriorSource;

    /**
     * Describes something the agent is already carrying into the moment: what it is dreading
     * or hoping for, where it stands with the people around it. Null or blank for nothing.
     */
    @FunctionalInterface
    public interface StandingContextSource {
        @org.jspecify.annotations.Nullable String describe(String agentId, String tenantId);
    }

    private final java.util.List<StandingContextSource> standingContextSources =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Adds a description the appraisal is given alongside each observation. */
    public void addStandingContextSource(StandingContextSource source) {
        standingContextSources.add(source);
    }

    private volatile io.casehub.neocortex.cognition.character.@org.jspecify.annotations.Nullable EmergentLintGate lintGate;

    /**
     * The pipeline's run-time lint. Standing context is written by the host and reaches the
     * appraisal sub-model as a description of the character, so it is linted as character text.
     */
    public void setLintGate(io.casehub.neocortex.cognition.character.@org.jspecify.annotations.Nullable EmergentLintGate gate) {
        this.lintGate = gate;
    }

    private @org.jspecify.annotations.Nullable String standingContext(String agentId, String tenantId) {
        var parts = new ArrayList<String>();
        var gate = this.lintGate;
        for (var source : standingContextSources) {
            String text = source.describe(agentId, tenantId);
            if (gate != null && !io.casehub.neocortex.cognition.character.ModuleCode.isOwn(source.getClass())) {gate.checkCharacterText("standing context " + source.getClass().getName(), text, null);}
            if (text != null && !text.isBlank()) {parts.add(text);}
        }
        return parts.isEmpty() ? null : String.join(" ", parts);
    }

    /**
     * What the agent holds about an interaction partner in the user model (trust, how well known, how
     * warmly held). Given to the appraisal so the relationship is described in graded terms.
     */
    @FunctionalInterface
    public interface PartnerStandingSource {
        @org.jspecify.annotations.Nullable PartnerStanding standing(String agentId, String partnerId, String tenantId);

        /** The id this agent holds the named person under; the name itself when it holds nobody of that name. */
        default String personNamed(String agentId, String name, String tenantId) {return name;}
    }

    /**
     * Adds what the agent feels about the fortune of somebody else, by what it holds for that person
     * ({@link FortunesOfOthers}). Trust is read as the appraisal prompt reads it: from the user model, else from the
     * relational schema, else none, which makes the person a stranger.
     */
    private AppraisalResult withFortuneOfOther(AppraisalResult result, @Nullable OtherFortune fortune,
                                               CognitionTickContext context,
                                               io.casehub.neocortex.mindmap.@Nullable AppraisalWeights weights) {
        if (fortune == null) {return result;}
        var source = this.partnerStandingSource;
        String partner = context.targetAgentId();
        String person = partner != null && partner.equalsIgnoreCase(fortune.person()) ? partner
                        : source != null ? source.personNamed(context.agentId(), fortune.person(), context.tenantId())
                        : fortune.person();
        if (person.equalsIgnoreCase(context.agentId())) {return result;}
        double signedTrust = 0.0;
        var standing = source != null ? source.standing(context.agentId(), person, context.tenantId()) : null;
        if (standing != null && standing.evidencedTrust() != null) {
            signedTrust = standing.evidencedTrust().signed();
        } else if (schemaResolver != null) {
            var schema = schemaResolver.resolve(context.agentId(), person, context.tenantId());
            if (schema != null) {signedTrust = schema.trust();}
        }
        var emotions = new ArrayList<>(result.emotions());
        emotions.addAll(FortunesOfOthers.feelings(fortune, person, signedTrust,
                                                  weights != null ? weights.relationshipWeight() : 1.0, clock.instant()));
        return new AppraisalResult(emotions, result.actionTendencies(), result.updatedHabituation(),
                                   result.narrative(), result.secDimensions());
    }

    private volatile @org.jspecify.annotations.Nullable PartnerStandingSource partnerStandingSource;

    public void setPartnerStandingSource(@org.jspecify.annotations.Nullable PartnerStandingSource source) {
        this.partnerStandingSource = source;
    }

    /**
     * Whether this tick's appraisal for the agent read the relationship with its partner, as the strategy
     * declares it ({@link AppraisalStrategy#readsRelationship}). False on a tick that appraised nothing.
     * When true, the exchange's appraised size already carries the relationship's history, and trust does
     * not discount a good exchange by wariness again (rationale §10.4).
     */
    public boolean freshAppraisalReadRelationship(String agentId, String tenantId) {
        var agentKey = agentId + ":" + tenantId;
        if (!freshThisTick.contains(agentKey)) {return false;}
        var ctx = contexts.get(agentKey);
        return ctx != null && appraisalStrategy.readsRelationship(ctx);
    }

    public void setStandingPriorSource(@org.jspecify.annotations.Nullable StandingPriorSource source) {
        this.standingPriorSource = source;
    }

    /** When each stimulus was last met, per agent, for spontaneous recovery. */
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, java.time.Instant>> lastSeen = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Map<String, Double>> concernSaliences = new ConcurrentHashMap<>();
    private final @Nullable SituationClassifier                  situationClassifier;
    private volatile java.util.function.@Nullable BiFunction<String, String, Optional<io.casehub.neocortex.cognition.search.SearchBudget>> searchBudgetAccessor;
    private volatile java.util.function.@Nullable BiFunction<String, String, @Nullable SituationalModeContext> situationalModeAccessor;

    private final ConcurrentHashMap<String, ChannelWeightProfile> channelWeights  = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> regulatedNarratives = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AppraisalContext> contexts  = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, io.casehub.neocortex.cognition.journal.EventRef> resultEventRefs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Map<String, Double>>                             inputActivations = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, java.time.Instant>                               lastTickTimes    = new ConcurrentHashMap<>();
    private volatile java.time.Clock clock = java.time.Clock.systemUTC();
    private volatile io.casehub.neocortex.cognition.interaction.@Nullable InteractionDynamics interactionDynamics;

    /** The clock used for habituation recovery and idle eviction. Defaults to the system clock. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    /**
     * Interaction dynamics: when set and the subsystem flag is on, a turn from an interaction
     * partner is assessed against the history with that partner, its appraisal is shifted and
     * amplified accordingly, and sensitisation weakens the habituation decrement for provoking acts.
     */
    public void setInteractionDynamics(io.casehub.neocortex.cognition.interaction.@Nullable InteractionDynamics dynamics) {
        this.interactionDynamics = dynamics;
    }


    public Map<String, Double> currentConcernSalience(String agentId, String tenantId) {
        return concernSaliences.getOrDefault(agentId + ":" + tenantId, Map.of());
    }

    public AppraisalThresholds thresholds() {
        return thresholds;
    }


    public AppraisalTickParticipant(
            SalienceStrategy salienceStrategy,
            AppraisalStrategy appraisalStrategy,
            DriveOrchestrator driveOrchestrator,
            MoodOrchestrator moodOrchestrator,
            @Nullable EffectiveCognitiveDefaults effectiveDefaults,
            CognitionConfig config) {
        this(salienceStrategy, appraisalStrategy, driveOrchestrator,
             moodOrchestrator, effectiveDefaults, config, null, AppraisalThresholds.defaults());
    }

    public AppraisalTickParticipant(
            SalienceStrategy salienceStrategy,
            AppraisalStrategy appraisalStrategy,
            DriveOrchestrator driveOrchestrator,
            MoodOrchestrator moodOrchestrator,
            @Nullable EffectiveCognitiveDefaults effectiveDefaults,
            CognitionConfig config,
            @Nullable MindMapStore mindMapStore) {
        this(salienceStrategy, appraisalStrategy, driveOrchestrator,
             moodOrchestrator, effectiveDefaults, config, mindMapStore, AppraisalThresholds.defaults());
    }

    public AppraisalTickParticipant(
            SalienceStrategy salienceStrategy,
            AppraisalStrategy appraisalStrategy,
            DriveOrchestrator driveOrchestrator,
            MoodOrchestrator moodOrchestrator,
            @Nullable EffectiveCognitiveDefaults effectiveDefaults,
            CognitionConfig config,
            @Nullable MindMapStore mindMapStore,
            AppraisalThresholds thresholds) {
        this(salienceStrategy, appraisalStrategy, driveOrchestrator,
             moodOrchestrator, effectiveDefaults, config, mindMapStore, thresholds, null);
    }

    public AppraisalTickParticipant(
            SalienceStrategy salienceStrategy,
            AppraisalStrategy appraisalStrategy,
            DriveOrchestrator driveOrchestrator,
            MoodOrchestrator moodOrchestrator,
            @Nullable EffectiveCognitiveDefaults effectiveDefaults,
            CognitionConfig config,
            @Nullable MindMapStore mindMapStore,
            AppraisalThresholds thresholds,
            @Nullable SituationClassifier situationClassifier) {
        this.salienceStrategy     = salienceStrategy;
        this.appraisalStrategy    = appraisalStrategy;
        this.driveOrchestrator    = driveOrchestrator;
        this.moodOrchestrator     = moodOrchestrator;
        this.effectiveDefaults     = effectiveDefaults;
        this.config               = config;
        this.mindMapStore         = mindMapStore;
        this.schemaResolver       = mindMapStore != null ? new io.casehub.neocortex.cognition.relationship.RelationalSchemaResolver(mindMapStore) : null;
        this.thresholds           = thresholds;
        this.situationClassifier  = situationClassifier;
    }


    @Override
    public void tick(CognitionTickContext context) {
        if (!config.appraisalEnabled()) {return;}

        var agentKey    = context.agentId() + ":" + context.tenantId();
        // Every tick counts as activity, as in the other participants: an agent that is still
        // ticking with nothing new to appraise keeps what it last felt through an eviction pass.
        lastTickTimes.put(agentKey, clock.instant());
        freshThisTick.remove(agentKey);
        var observation = context.observation();

        // An agent whose drives have not been evaluated yet still appraises what happens to it;
        // it simply has no drive-based concerns to appraise against.
        var profileOpt = driveOrchestrator != null
                         ? driveOrchestrator.currentDrives(context.agentId(), context.tenantId())
                         : java.util.Optional.<io.casehub.neocortex.cognition.drive.DriveProfile>empty();
        var drives = new ArrayList<Drive>(profileOpt.map(p -> p.allDrives()).orElse(List.of()));

        List<MindMapNode>                        driveNodes     = List.of();
        List<io.casehub.neocortex.memory.Memory> activeConcerns = List.of();
        if (mindMapStore != null) {
            driveNodes = loadDriveIntensityNodes(context.agentId(), context.tenantId());
            for (var node : driveNodes) {
                String driveType = node.properties().getOrDefault("drive-type", node.name());
                double intensity = parseDoubleSafe(node.properties().get("intensity"), 0.5);
                drives.add(new Drive(driveType, DriveCategory.CHARACTER, intensity, "adapted"));
            }
            activeConcerns = buildActiveConcerns(driveNodes, context.agentId(), context.tenantId());
        }

        var mood = moodOrchestrator.currentMood(context.agentId(), context.tenantId())
                                   .orElse(null);

        var defaults = effectiveDefaults != null
                       ? effectiveDefaults.forAgentOrDefaults(context.tenantId(), context.agentId()) : null;
        var weights   = defaults != null ? defaults.appraisalWeights() : null;
        var habConfig = defaults != null ? defaults.habituationConfig() : null;
        var disposition = defaults != null && defaults.descriptor() != null
                          ? defaults.descriptor().disposition() : null;
        var habituation = habituationStates.getOrDefault(agentKey, HabituationState.empty());

        PerceivedSituation situation;
        if (config.salienceEnabled() && observation != null) {
            situation = salienceStrategy.perceive(
                    new SalienceContext(observation, drives, mood, activeConcerns, List.of(), context.tenantId()));
        } else if (observation != null) {
            situation = PerceivedSituation.passThrough(observation);
        } else {
            return;
        }

        RelationalSchema targetSchema = null;
        List<PersonalityFacet> personalityFacets = null;
        if (context.targetAgentId() != null && schemaResolver != null) {
            targetSchema = schemaResolver.resolve(
                    context.agentId(), context.targetAgentId(), context.tenantId());
        }
        if (defaults != null && defaults.personalityProfile() != null) {
            personalityFacets = defaults.personalityProfile().facets();
        }

        SituationalModeContext sitMode = null;
        var sitAccessor = this.situationalModeAccessor;
        if (sitAccessor != null) {
            sitMode = sitAccessor.apply(context.agentId(), context.tenantId());
        }

        // Interaction dynamics: what this turn meets in the history with the partner who made it.
        var dynamics = this.interactionDynamics;
        io.casehub.neocortex.cognition.interaction.InteractionDynamics.Assessment assessment = null;
        String interactionContext = null;
        String partner = context.targetAgentId();
        if (dynamics != null && config.interactionDynamicsEnabled() && observation != null
            && partner != null && !partner.equals(context.agentId())) {
            var concernTexts = new ArrayList<String>();
            for (var concern : activeConcerns) {concernTexts.add(concern.text());}
            var previous = faded(agentKey);
            double priorUrgency = previous != null
                                  ? previous.secDimensions().getOrDefault(SecDimensions.URGENCY, 0.0) : 0.0;
            assessment = dynamics.assess(context.agentId(), context.tenantId(), partner, observation,
                                         targetSchema, concernTexts, situation.salience(), priorUrgency);
            var priorPattern = dynamics.pattern(context.agentId(), context.tenantId(), partner).orElse(null);
            if (priorPattern != null) {
                var described = io.casehub.neocortex.cognition.interaction.InteractionDynamicsPromptSection.describe(priorPattern);
                if (!described.isEmpty()) {interactionContext = String.join(" ", described);}
            }
        }

        PartnerStanding partnerStanding = null;
        var standingSource = this.partnerStandingSource;
        if (standingSource != null && partner != null && !partner.equals(context.agentId())) {
            partnerStanding = standingSource.standing(context.agentId(), partner, context.tenantId());
        }
        var appraisalContext = new AppraisalContext(context.agentId(), situation, drives, weights, habConfig, habituation, mood,
                        disposition, targetSchema, personalityFacets, sitMode, interactionContext,
                        observation != null ? standingContext(context.agentId(), context.tenantId()) : null,
                        partnerStanding);
        var result = appraisalStrategy.appraise(appraisalContext);
        var otherFortune = result.otherFortune();
        boolean tracing = io.casehub.neocortex.cognition.core.SignalTracer.tracing();
        if (tracing) {
            traceContext(context, appraisalContext);
            var dims = result.secDimensions();
            var raw = new java.util.TreeMap<String, Double>(io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()));
            dims.forEach((k, v) -> raw.put("sec." + k, v));
            var notes = new java.util.TreeMap<String, String>();
            notes.put("absent", io.casehub.neocortex.cognition.core.SignalTracer.absent(REQUESTED_CHECKS, dims::containsKey));
            if (partner != null) {notes.put("partner", partner);}
            trace(context, "appraisal.raw", raw, notes);
        }

        // Relief, fears-confirmed, satisfaction and disappointment depend on what the agent was
        // already fearing or hoping for, which only its previous appraisal knows.
        // What is left of it now: a fear from hours ago is not a prior for this moment.
        var prior = ProspectEmotions.Prior.from(faded(agentKey));
        var standing = this.standingPriorSource;
        if (standing != null) {
            // A fear or hope held for days about a dated event is the prior for news of that event.
            var heldPrior = standing.priorFor(context.agentId(), context.tenantId(), observation);
            prior = new ProspectEmotions.Prior(Math.max(prior.fear(), heldPrior.fear()),
                                               Math.max(prior.hope(), heldPrior.hope()));
        }
        result = ProspectEmotions.resolve(result, prior, clock.instant());
        if (tracing) {
            trace(context, "appraisal.prospect", io.casehub.neocortex.cognition.core.SignalTracer.with(
                    io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()),
                    Map.of("prior.fear", prior.fear(), "prior.hope", prior.hope())), Map.of());
        }
        if (standing != null) {
            var outcomes = java.util.EnumSet.noneOf(io.casehub.neocortex.cognitive.EmotionType.class);
            for (var e : result.emotions()) {
                switch (e.type()) {
                    case RELIEF, FEARS_CONFIRMED, SATISFACTION, DISAPPOINTMENT -> outcomes.add(e.type());
                    default -> { }
                }
            }
            if (!outcomes.isEmpty()) {standing.outcome(context.agentId(), context.tenantId(), observation, outcomes);}
        }
        // After the prospect rules, which take their subject from the emotions of the event itself.
        result = withFortuneOfOther(result, otherFortune, context, weights);
        if (tracing && otherFortune != null) {
            trace(context, "appraisal.other-fortune", io.casehub.neocortex.cognition.core.SignalTracer.with(
                    io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()),
                    Map.of("fortune", otherFortune.value())), Map.of("person", otherFortune.person()));
        }

        io.casehub.neocortex.cognition.interaction.InteractionDynamics.Provocation provocation = null;
        if (assessment != null) {
            // Provocation is read from the act as appraised, before impatience reshapes the
            // appraisal: impatience already raises provocation through its own boost, and
            // reading the reshaped appraisal counted it twice and made a neutral remark heard
            // by an impatient agent count as an aversive provocation.
            provocation = dynamics.provocation(assessment, result);
            result = io.casehub.neocortex.cognition.interaction.InteractionModulation.shiftAppraisal(
                    result, assessment, dynamics.config(), partner, clock.instant());
        }
        if (tracing) {
            var extra = assessment != null
                        ? Map.of("impatience", assessment.impatience(), "boredom", assessment.boredom())
                        : Map.<String, Double>of();
            trace(context, "appraisal.interaction-shift", io.casehub.neocortex.cognition.core.SignalTracer.with(
                    io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()), extra),
                  Map.of("applied", String.valueOf(assessment != null)));
        }

        // Habituation: the same stimulus met again draws a weaker response, unless enough time has
        // passed: each earlier occurrence that still counts takes a fixed share of each emotion, whatever
        // its intensity (HabituationResponse). The count is kept here so it works for every strategy.
        // A provoking act from another agent recruits sensitisation instead (Groves & Thompson
        // 1970): the decrement is weakened in proportion to how provoking the act is.
        String stimulusText = situation.narrative() != null ? situation.narrative() : observation;
        double tracedRepetitions = 0.0, tracedRate = 0.0;
        if (stimulusText != null && !stimulusText.isBlank()) {
            // With interaction dynamics live, who it came from is part of the stimulus: the same
            // words from a second person are not a repetition of the first person's act.
            String stimulus   = LlmAppraisalStrategy.normalizedHash(
                    assessment != null ? partner + "\u0000" + stimulusText : stimulusText);
            var    now        = clock.instant();
            int    priorCount = habituation.observationCounts().getOrDefault(stimulus, 0);
            var    seenByStimulus = lastSeen.computeIfAbsent(agentKey, k -> new ConcurrentHashMap<>());
            var    previously = seenByStimulus.put(stimulus, now);
            double repetitions = HabituationResponse.effectiveRepetitions(
                    priorCount, previously != null ? java.time.Duration.between(previously, now) : null);
            double rate = habConfig != null ? habConfig.habituationRate()
                                            : io.casehub.neocortex.cognitive.HabituationConfig.defaults().habituationRate();
            if (provocation != null) {
                repetitions *= 1.0 - provocation.sensitisingWeight();
            }
            result = HabituationResponse.apply(result, repetitions, rate);
            tracedRepetitions = repetitions;
            tracedRate = rate;
            if (result.updatedHabituation().observationCounts().getOrDefault(stimulus, 0) <= priorCount) {
                Double novelty = result.secDimensions().get(SecDimensions.NOVELTY);
                result = new AppraisalResult(result.emotions(), result.actionTendencies(),
                                             novelty != null ? habituation.withObservation(stimulus, novelty)
                                                             : habituation.withObservation(stimulus),
                                             result.narrative(), result.secDimensions());
            }
        }

        // Personality: how strongly this event is felt. Applied after habituation (whose decrement is a
        // share of the appraisal's own intensity, before this gain) and after provocation was read (whose irritation
        // increment carries the hostility / lability gain of interaction dynamics), so neither of those
        // quantities gets the trait a second time; the anger gain below is a function of irritation, not
        // of a facet. See ReactivityGain.
        if (tracing) {
            trace(context, "appraisal.habituation", io.casehub.neocortex.cognition.core.SignalTracer.with(
                    io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()),
                    Map.of("repetitions", tracedRepetitions, "rate", tracedRate)), Map.of());
        }
        result = ReactivityGain.apply(result, weights);
        if (tracing) {
            var values = new java.util.TreeMap<String, Double>(io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()));
            if (weights != null) {
                values.put("gain.negative", weights.negativeReactivity());
                values.put("gain.positive", weights.positiveReactivity());
                for (var k : io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()).keySet()) {
                    if (!k.startsWith("emotion.")) {continue;}
                    var type = io.casehub.neocortex.cognitive.EmotionType.valueOf(k.substring(8).replaceAll("#.*", ""));
                    values.put("gain." + k.substring(8),
                               ReactivityGain.gainFor(type, weights.negativeReactivity(), weights.positiveReactivity()));
                }
            }
            trace(context, "appraisal.reactivity", values, Map.of());
        }

        if (assessment != null) {
            result = io.casehub.neocortex.cognition.interaction.InteractionModulation.amplify(
                    result, assessment, provocation, dynamics.config(), partner, clock.instant());
            dynamics.commit(assessment, provocation, result, context.tickEventRef());
        }
        if (tracing) {
            var values = new java.util.TreeMap<String, Double>(io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()));
            if (assessment != null) {
                values.put("anger.gain", io.casehub.neocortex.cognition.interaction.InteractionModulation.angerGain(
                        assessment, provocation, dynamics.config()));
                values.put("irritation", assessment.effectiveIrritation());
                values.put("provocation", provocation.provocation());
                values.put("boredom", assessment.boredom());
                values.put("floor", io.casehub.neocortex.cognition.interaction.InteractionModulation.angerFloor(assessment, provocation));
            }
            trace(context, "appraisal.interaction-amplify", values, Map.of("applied", String.valueOf(assessment != null)));
            trace(context, "appraisal.felt", io.casehub.neocortex.cognition.core.SignalTracer.emotions(result.emotions()), Map.of());
        }

        results.put(agentKey, result);
        resultTimes.put(agentKey, clock.instant());
        // The regulated wording belongs to the appraisal it regulated; drop it only now that
        // there is a new appraisal, so an idle tick keeps showing the regulated state.
        regulatedNarratives.remove(agentKey);
        freshThisTick.add(agentKey);
        contexts.put(agentKey, appraisalContext);
        habituationStates.put(agentKey, result.updatedHabituation());
        boundHabituation(agentKey, clock.instant());
        if (context.tickEventRef() != null) {
            resultEventRefs.put(agentKey, context.tickEventRef());
        }

        if (!situation.salience().isEmpty()) {
            concernSaliences.put(agentKey, situation.salience());
        }

        if (situationClassifier != null && observation != null) {
            try {
                var classCtx = new io.casehub.neocortex.caps.ClassificationContext(context.tenantId(), context.agentId());
                var activations = situationClassifier.classify(observation, Map.of(), classCtx).activations();
                var rawMap = new java.util.HashMap<String, Double>();
                for (var act : activations) { rawMap.put(act.nodeId(), act.confidence()); }
                inputActivations.put(agentKey, Map.copyOf(rawMap));
                activations = RelationalBiasing.apply(targetSchema, activations);
                channelWeights.put(agentKey, TopologyChannelWeighter.weight(activations, result.actionTendencies()));
            } catch (Exception e) {
                channelWeights.put(agentKey, ChannelWeightProfile.DEFAULT);
            }
        }

        generateCapacityFrustration(context);
    }

    /**
     * A stimulus whose remaining repetitions have recovered below this carries no habituation:
     * the response to it is at least 99.7% of the unhabituated response at any intensity and at
     * any rate the derivation gives (at the largest, 1.0, a positive emotion loses a share of 0.2
     * per repetition, and 0.8^0.01 = 0.9978). Its entry is dropped. Design choice; the recovery
     * itself is {@link HabituationResponse#RECOVERY_HALF_LIFE}.
     */
    static final double RECOVERED_REPETITIONS = 0.01;
    /**
     * Most stimuli whose habituation is kept per agent; beyond it the least recently seen are
     * dropped. Design choice: far more distinct stimuli than recover within a few hours at the
     * rate one agent is appraised.
     */
    public static final int MAX_TRACKED_STIMULI = 512;

    /**
     * Keeps the agent's habituation bounded by what it is for. An entry whose repetitions have
     * recovered carries no information and is dropped; past {@link #MAX_TRACKED_STIMULI} the
     * least recently seen are dropped. A count with no time of its own (added by the strategy
     * under its own key) is timed from now.
     */
    void boundHabituation(String agentKey, java.time.Instant now) {
        var hab = habituationStates.get(agentKey);
        if (hab == null) {return;}
        var seen = lastSeen.computeIfAbsent(agentKey, k -> new ConcurrentHashMap<>());
        for (var hash : hab.observationCounts().keySet()) {seen.putIfAbsent(hash, now);}
        seen.entrySet().removeIf(e -> {
            int count = hab.observationCounts().getOrDefault(e.getKey(), 0);
            return HabituationResponse.effectiveRepetitions(count, java.time.Duration.between(e.getValue(), now))
                   < RECOVERED_REPETITIONS;
        });
        if (seen.size() > MAX_TRACKED_STIMULI) {
            var oldest = new ArrayList<>(seen.entrySet());
            oldest.sort(Map.Entry.comparingByValue());
            for (int i = 0; i < oldest.size() - MAX_TRACKED_STIMULI; i++) {seen.remove(oldest.get(i).getKey());}
        }
        if (seen.size() == hab.observationCounts().size() && seen.keySet().containsAll(hab.observationCounts().keySet())) {return;}
        var counts = new java.util.HashMap<String, Integer>();
        var novelty = new java.util.HashMap<String, Double>();
        for (var hash : seen.keySet()) {
            Integer c = hab.observationCounts().get(hash);
            if (c != null) {counts.put(hash, c);}
            Double n = hab.noveltyScores().get(hash);
            if (n != null) {novelty.put(hash, n);}
        }
        seen.keySet().retainAll(counts.keySet());
        habituationStates.put(agentKey, new HabituationState(counts, novelty));
    }

    /** Stimuli whose habituation is currently kept for the agent. */
    public int trackedStimuli(String agentId, String tenantId) {
        var seen = lastSeen.get(agentId + ":" + tenantId);
        return seen == null ? 0 : seen.size();
    }

    public Optional<ChannelWeightProfile> currentChannelWeights(String agentId, String tenantId) {
        return Optional.ofNullable(channelWeights.get(agentId + ":" + tenantId));
    }

    public Optional<AppraisalResult> currentResult(String agentId, String tenantId) {
        return Optional.ofNullable(faded(agentId + ":" + tenantId));
    }

    /**
     * Default half-life of a felt emotion once nothing renews it. Ten minutes. That an
     * emotion is the short-lived state and mood the longer one is the ALMA layering (Gebhard
     * 2005); the figure itself is a design choice, set below the time mood takes to recover.
     */
    public static final java.time.Duration DEFAULT_EMOTION_HALF_LIFE = java.time.Duration.ofMinutes(10);
    /** An emotion fainter than this is no longer felt. Design choice. */
    static final double FELT_FLOOR = 0.05;

    private volatile java.time.Duration emotionHalfLife = DEFAULT_EMOTION_HALF_LIFE;
    private final ConcurrentHashMap<String, java.time.Instant> resultTimes = new ConcurrentHashMap<>();

    /** How long a felt emotion takes to halve once nothing renews it. */
    public void setEmotionHalfLife(java.time.Duration halfLife) {
        if (halfLife == null || halfLife.isZero() || halfLife.isNegative()) {
            throw new IllegalArgumentException("emotion half-life must be positive");
        }
        this.emotionHalfLife = halfLife;
    }

    /** How much of the last appraisal's emotion is left now: 1 when just made, toward 0 with time. */
    private double remaining(String agentKey) {
        var at = resultTimes.get(agentKey);
        if (at == null) {return 1.0;}
        long elapsed = java.time.Duration.between(at, clock.instant()).toMillis();
        if (elapsed <= 0) {return 1.0;}
        return Math.pow(0.5, (double) elapsed / emotionHalfLife.toMillis());
    }

    /**
     * The last appraisal as it is felt now. An appraisal is of a moment; what it left behind
     * fades. Each emotion is scaled by what remains and dropped below the floor; once less
     * than half remains the wording written for the moment no longer describes the state and
     * is left out; when nothing is felt any more there is no current appraisal.
     */
    private @org.jspecify.annotations.Nullable AppraisalResult faded(String agentKey) {
        var result = results.get(agentKey);
        if (result == null) {return null;}
        double left = remaining(agentKey);
        if (left >= 0.999) {return result;}
        var emotions = new ArrayList<io.casehub.neocortex.cognitive.CognitiveEmotion>();
        for (var e : result.emotions()) {
            double intensity = e.intensity() * left;
            if (intensity < FELT_FLOOR) {continue;}
            var pad = e.pad() == null ? null : new io.casehub.neocortex.cognitive.PadProjection(
                    e.pad().pleasure() * left, e.pad().arousal() * left, e.pad().dominance() * left);
            emotions.add(new io.casehub.neocortex.cognitive.CognitiveEmotion(
                    e.type(), intensity, e.subjectId(), e.onset(), e.source(), pad));
        }
        if (emotions.isEmpty()) {return null;}
        return new AppraisalResult(emotions, result.actionTendencies(), result.updatedHabituation(),
                                   left >= 0.5 ? result.narrative() : null, result.secDimensions());
    }

    /**
     * The appraisal produced by this tick, if this tick appraised anything. Empty on a tick
     * with nothing to appraise, even though {@link #currentResult} still returns the last
     * appraisal for display. Anything that acts on an appraisal (regulation, learning) must
     * use this, or one event is acted on again every idle tick.
     */
    public Optional<AppraisalResult> freshResult(String agentId, String tenantId) {
        var agentKey = agentId + ":" + tenantId;
        return freshThisTick.contains(agentKey) ? Optional.ofNullable(results.get(agentKey)) : Optional.empty();
    }

    public Optional<AppraisalResult> currentResultAt(String agentId, String tenantId, io.casehub.neocortex.cognition.journal.EventRef tickEventRef) {
        var agentKey  = agentId + ":" + tenantId;
        var storedRef = resultEventRefs.get(agentKey);
        if (storedRef == null || !storedRef.equals(tickEventRef)) {
            return Optional.empty();
        }
        return Optional.ofNullable(results.get(agentKey));
    }

    public Map<String, Double> currentInputActivations(String agentId, String tenantId) {
        var agentKey = agentId + ":" + tenantId;
        var raw = inputActivations.getOrDefault(agentKey, Map.of());
        double left = remaining(agentKey);
        if (left >= 0.999 || raw.isEmpty()) {return raw;}
        // The situation the agent was in fades with the appraisal of it.
        var now = new java.util.HashMap<String, Double>();
        raw.forEach((node, value) -> {if (value * left >= FELT_FLOOR) {now.put(node, value * left);}});
        return Map.copyOf(now);
    }

    public Optional<Map<String, Double>> freshInputActivations(String agentId, String tenantId) {
        var agentKey = agentId + ":" + tenantId;
        if (!freshThisTick.contains(agentKey)) {return Optional.empty();}
        var raw = inputActivations.get(agentKey);
        return raw == null || raw.isEmpty() ? Optional.empty() : Optional.of(Map.copyOf(raw));
    }


    public Optional<AppraisalContext> currentContext(String agentId, String tenantId) {
        return Optional.ofNullable(contexts.get(agentId + ":" + tenantId));
    }


    public Optional<String> currentRegulatedNarrative(String agentId, String tenantId) {
        var agentKey = agentId + ":" + tenantId;
        return remaining(agentKey) >= 0.5 ? Optional.ofNullable(regulatedNarratives.get(agentKey)) : Optional.empty();
    }

    public void setRegulatedNarrative(String agentId, String tenantId, String narrative) {
        regulatedNarratives.put(agentId + ":" + tenantId, narrative);
    }

    public @Nullable HabituationState currentHabituation(String agentId, String tenantId) {
        var state = habituationStates.get(agentId + ":" + tenantId);
        return state != null && !state.observationCounts().isEmpty() ? state : null;
    }

    public void setSearchBudgetAccessor(java.util.function.BiFunction<String, String, Optional<io.casehub.neocortex.cognition.search.SearchBudget>> accessor) {
        this.searchBudgetAccessor = accessor;
    }

    public void setSituationalModeAccessor(java.util.function.BiFunction<String, String, @Nullable SituationalModeContext> accessor) {
        this.situationalModeAccessor = accessor;
    }

    public void evictIdle(java.time.Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        lastTickTimes.entrySet().removeIf(e -> {
            if (e.getValue().isBefore(cutoff)) {
                var key = e.getKey();
                results.remove(key);
                resultTimes.remove(key);
                freshThisTick.remove(key);
                contexts.remove(key);
                habituationStates.remove(key);
                lastSeen.remove(key);
                concernSaliences.remove(key);
                channelWeights.remove(key);
                regulatedNarratives.remove(key);
                resultEventRefs.remove(key);
                inputActivations.remove(key);
                return true;
            }
            return false;
        });
    }


    /**
     * The agent's appraisal state as plain values, or null when it has none. The appraisal
     * context handed to coping is not included: it is replaced by the same tick's appraisal
     * before anything reads it.
     */
    public io.casehub.neocortex.cognition.snapshot.@Nullable AppraisalSnapshot snapshot(String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        var result = results.get(key);
        var habituation = habituationStates.get(key);
        var seen = lastSeen.get(key);
        var salience = concernSaliences.get(key);
        var weights = channelWeights.get(key);
        var narrative = regulatedNarratives.get(key);
        var ref = resultEventRefs.get(key);
        var activations = inputActivations.get(key);
        var lastTick = lastTickTimes.get(key);
        if (result == null && habituation == null && seen == null && salience == null && weights == null
            && narrative == null && ref == null && activations == null && lastTick == null) {
            return null;
        }
        return new io.casehub.neocortex.cognition.snapshot.AppraisalSnapshot(
                result, resultTimes.get(key), freshThisTick.contains(key), habituation,
                seen != null ? new java.util.TreeMap<>(seen) : Map.of(), salience,
                weights != null ? new io.casehub.neocortex.cognition.snapshot.AppraisalSnapshot.ChannelWeights(
                        weights.somatic(), weights.attentional(), weights.temporal(), weights.actionTendency()) : null,
                narrative, ref != null ? ref.toString() : null, activations, lastTick);
    }

    /** Replaces the agent's appraisal state with a saved one; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable AppraisalSnapshot snapshot) {
        var key = agentId + ":" + tenantId;
        results.remove(key);
        resultTimes.remove(key);
        freshThisTick.remove(key);
        contexts.remove(key);
        habituationStates.remove(key);
        lastSeen.remove(key);
        concernSaliences.remove(key);
        channelWeights.remove(key);
        regulatedNarratives.remove(key);
        resultEventRefs.remove(key);
        inputActivations.remove(key);
        lastTickTimes.remove(key);
        if (snapshot == null) {return;}
        if (snapshot.result() != null) {results.put(key, snapshot.result());}
        if (snapshot.resultAt() != null) {resultTimes.put(key, snapshot.resultAt());}
        if (snapshot.fresh()) {freshThisTick.add(key);}
        if (snapshot.habituation() != null) {habituationStates.put(key, snapshot.habituation());}
        if (!snapshot.lastSeen().isEmpty()) {lastSeen.put(key, new ConcurrentHashMap<>(snapshot.lastSeen()));}
        if (snapshot.concernSalience() != null) {concernSaliences.put(key, snapshot.concernSalience());}
        var w = snapshot.channelWeights();
        if (w != null) {
            channelWeights.put(key, new ChannelWeightProfile(w.somatic(), w.attentional(), w.temporal(), w.actionTendency()));
        }
        if (snapshot.regulatedNarrative() != null) {regulatedNarratives.put(key, snapshot.regulatedNarrative());}
        if (snapshot.resultEventRef() != null) {
            resultEventRefs.put(key, io.casehub.neocortex.cognition.journal.EventRef.parse(snapshot.resultEventRef()));
        }
        if (snapshot.inputActivations() != null) {inputActivations.put(key, snapshot.inputActivations());}
        if (snapshot.lastTick() != null) {lastTickTimes.put(key, snapshot.lastTick());}
    }

    private static final io.casehub.neocortex.memory.MemoryDomain CONCERN_DOMAIN =
            new io.casehub.neocortex.memory.MemoryDomain("concern");

    private List<MindMapNode> loadDriveIntensityNodes(String agentId, String tenantId) {
        return mindMapStore.search(MindMapQuery.of(tenantId, 2000).withType(SubgraphTypes.COGNITIVE)
                .withPropertyFilter("cognitiveKind", DRIVE_INTENSITY_KIND)
                .withPropertyFilter("agent-id", agentId));
    }

    private List<io.casehub.neocortex.memory.Memory> buildActiveConcerns(
            List<MindMapNode> driveNodes, String agentId, String tenantId) {
        var concerns = new ArrayList<io.casehub.neocortex.memory.Memory>();
        var now = clock.instant();
        var conf = new io.casehub.neocortex.cognitive.Confidence(
                io.casehub.neocortex.cognitive.ConfidenceOrigin.STATED, 0.8, now);

        for (var node : driveNodes) {
            String desc = node.properties().get("description");
            if (desc == null || desc.isBlank()) continue;
            String driveType = node.properties().getOrDefault("drive-type", node.name());
            concerns.add(new io.casehub.neocortex.memory.Memory(
                    driveType, io.casehub.neocortex.memory.Subject.of("drive", driveType),
                    CONCERN_DOMAIN, tenantId, "", desc, Map.of(), now, conf,
                    null, null, null, null, null));
        }

        // A goal with no status is active (GoalStatus): a goal the character was seeded with is a concern.
        // The store query cannot ask for "absent or active", so status is tested here.
        var goalNodes = mindMapStore.search(MindMapQuery.of(tenantId, 2000).withType(SubgraphTypes.GOAL)
                .withPropertyFilter("agent-id", agentId));
        for (var node : goalNodes) {
            if (!io.casehub.neocortex.mindmap.GoalStatus.isActive(node)) {continue;}
            concerns.add(new io.casehub.neocortex.memory.Memory(
                    node.name(), io.casehub.neocortex.memory.Subject.of("goal", node.name()),
                    CONCERN_DOMAIN, tenantId, "", node.name(), Map.of(), now, conf,
                    null, null, null, null, null));
        }

        return concerns;
    }

    private static double parseDoubleSafe(String value, double fallback) {
        if (value == null) return fallback;
        try { return Double.parseDouble(value); }
        catch (NumberFormatException e) { return fallback; }
    }


    private void generateCapacityFrustration(CognitionTickContext context) {
        var accessor = this.searchBudgetAccessor;
        if (accessor == null) {return;}
        var budgetOpt = accessor.apply(context.agentId(), context.tenantId());
        if (budgetOpt.isEmpty() || !budgetOpt.get().capacityConstrained()) {return;}

        var budget       = budgetOpt.get();
        var frustrations = new ArrayList<CognitiveEmotion>();
        var now          = clock.instant();

        if (budget.depthGap() > 0.05) {
            double intensity = Math.min(1.0, budget.depthGap());
            frustrations.add(new CognitiveEmotion(
                    io.casehub.neocortex.cognitive.EmotionType.DISAPPOINTMENT,
                    intensity, "capacity-depth", now,
                    io.casehub.neocortex.cognitive.EmotionSource.INTRINSIC,
                    io.casehub.neocortex.cognitive.AlmaPadTable.project(
                            io.casehub.neocortex.cognitive.EmotionType.DISAPPOINTMENT, intensity)));
        }
        if (budget.breadthGap() > 0.05) {
            double intensity = Math.min(1.0, budget.breadthGap());
            frustrations.add(new CognitiveEmotion(
                    io.casehub.neocortex.cognitive.EmotionType.DISAPPOINTMENT,
                    intensity, "capacity-breadth", now,
                    io.casehub.neocortex.cognitive.EmotionSource.INTRINSIC,
                    io.casehub.neocortex.cognitive.AlmaPadTable.project(
                            io.casehub.neocortex.cognitive.EmotionType.DISAPPOINTMENT, intensity)));
        }
        if (budget.lateralityGap() > 0.05) {
            double intensity = Math.min(1.0, budget.lateralityGap());
            frustrations.add(new CognitiveEmotion(
                    io.casehub.neocortex.cognitive.EmotionType.ANGER,
                    intensity, "capacity-laterality", now,
                    io.casehub.neocortex.cognitive.EmotionSource.INTRINSIC,
                    io.casehub.neocortex.cognitive.AlmaPadTable.project(
                            io.casehub.neocortex.cognitive.EmotionType.ANGER, intensity)));
        }

        if (!frustrations.isEmpty()) {
            var combined = new AppraisalResult(
                    frustrations, List.of(), HabituationState.empty(), null);
            bridgeToMood(combined, context);
        }
    }

    private void bridgeToMood(AppraisalResult result, CognitionTickContext context) {
        var centre = io.casehub.neocortex.cognition.mood.EmotionCentre.signal(result.emotions());
        if (centre == null) return;
        double p = centre[0], a = centre[1], d = centre[2];

        moodOrchestrator.record(
                new MoodSignal.DirectShift(clamp(p), clamp(a), clamp(d), "appraisal-emotions"),
                context.agentId(), context.tenantId());
    }

    /** The stimulus checks the appraisal asks the sub-model for; one it leaves out is traced as absent. */
    static final List<String> REQUESTED_CHECKS = List.of(
            SecDimensions.RELEVANCE, SecDimensions.CONDUCIVENESS, SecDimensions.CONTROLLABILITY, SecDimensions.NOVELTY,
            SecDimensions.URGENCY, SecDimensions.INTERNAL_STANDARDS, SecDimensions.EXTERNAL_STANDARDS,
            SecDimensions.SELF_AGENCY, SecDimensions.OTHER_AGENCY);

    private static void trace(CognitionTickContext context, String hop, Map<String, Double> values, Map<String, String> notes) {
        io.casehub.neocortex.cognition.core.SignalTracer.hop(context.tenantId(), context.agentId(), hop, values, notes);
    }

    /** What the appraisal is given about mood and the partner, for the signal trace. */
    private static void traceContext(CognitionTickContext context, AppraisalContext ac) {
        var values = new java.util.TreeMap<String, Double>();
        var m = ac.currentMood();
        if (m != null) {
            values.put("mood.p", m.pleasure());
            values.put("mood.a", m.arousal());
            values.put("mood.d", m.dominance());
        }
        if (ac.targetSchema() != null) {values.put("schema.trust", ac.targetSchema().trust());}
        var standing = ac.partnerStanding() != null ? ac.partnerStanding().evidencedTrust() : null;
        if (standing != null) {
            values.put("standing.trust", standing.value());
            values.put("standing.signed", standing.signed());
        }
        var situation = ac.situation() != null ? ac.situation().narrative() : null;
        trace(context, "appraisal.context", values, situation != null ? Map.of("situation", situation) : Map.of());
    }

    private static double clamp(double value) {
        return Math.max(-2.0, Math.min(2.0, value));
    }
}
