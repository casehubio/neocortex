package io.casehub.neocortex.cognition.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
import io.casehub.neocortex.cognition.core.PipelineDeterminismTest.StepClock;
import io.casehub.neocortex.cognition.drive.AffiliationDrive;
import io.casehub.neocortex.cognition.drive.AutonomyDrive;
import io.casehub.neocortex.cognition.drive.CompetenceDrive;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.goal.GoalEscalationConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import io.casehub.neocortex.cognition.innerlife.InnerLifeConfig;
import io.casehub.neocortex.cognition.innerlife.InnerLifeOrchestrator;
import io.casehub.neocortex.cognition.interaction.InteractionDynamics;
import io.casehub.neocortex.cognition.interaction.InteractionDynamicsConfig;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelMemory;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.TheoryOfMindPosterior;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeConfig;
import io.casehub.neocortex.cognition.narrative.NarrativeMemory;
import io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.salience.ConcernBasedSalienceStrategy;
import io.casehub.neocortex.cognition.salience.EntityAwareSalienceStrategy;
import io.casehub.neocortex.cognition.snapshot.AgentSnapshot;
import io.casehub.neocortex.cognition.strategy.StrategyLearningConfig;
import io.casehub.neocortex.cognition.strategy.StrategyLearningOrchestrator;
import io.casehub.neocortex.cognition.strategy.StrategyMemory;
import io.casehub.neocortex.cognition.temporal.DefaultReflectionRetrievalOrchestrator;
import io.casehub.neocortex.cognition.temporal.DefaultTemporalFocusOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfileMemory;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.prospect.AnticipationConfig;
import io.casehub.neocortex.cognitive.index.prospect.StandingProspects;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer;
import io.casehub.neocortex.mindmap.intelligence.InformationGapDetector;
import io.casehub.neocortex.social.inference.GameSetup;
import io.casehub.neocortex.social.inference.InMemorySocialInference;
import io.casehub.neocortex.social.inference.InferenceParameters;
import io.casehub.neocortex.social.inference.ObserverKnowledge;
import io.casehub.neocortex.social.inference.SocialEvent;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static io.casehub.neocortex.cognition.core.PipelineDeterminismTest.START;
import static io.casehub.neocortex.cognition.core.PipelineDeterminismTest.TENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * One save point for a whole agent: what a pipeline holds in memory for an agent, taken as an
 * {@link AgentSnapshot} and handed back to the same or another pipeline, plays on exactly as the
 * original. Built on the determinism harness: scripted model answers only, and every part of the
 * pipeline on one hand-moved clock.
 */
class AgentSnapshotTest {

    static final String AGENT = "ada";
    static final String OTHER = "cy";
    static final String PARTNER = "ben";
    static final List<String> PLAYERS = List.of(AGENT, PARTNER, "cal", "dee", "eve");

    /** A clock that reads another clock, so stores built for one pipeline can follow a second one. */
    static final class FollowingClock extends Clock {
        volatile Clock target;

        FollowingClock(Clock target) {this.target = target;}

        @Override public ZoneId getZone() {return ZoneOffset.UTC;}

        @Override public Clock withZone(ZoneId zone) {return this;}

        @Override public Instant instant() {return target.instant();}
    }

    /** The host-owned stores. A full save of an agent is these plus its snapshot. */
    static final class Stores {
        final FollowingClock clock;
        final InMemoryMemoryStore memory;
        final InMemoryMindMapStore mindMap;
        final InMemoryCbrRecordStore cbr;
        /** Whether the stores (and the core built over them) count their ids and read the pipeline clock. */
        final boolean deterministic;

        Stores(Clock owner) {
            this(owner, false);
        }

        Stores(Clock owner, boolean deterministic) {
            this.clock = new FollowingClock(owner);
            this.deterministic = deterministic;
            if (deterministic) {
                mindMap = new InMemoryMindMapStore(clock, io.casehub.neocortex.cognitive.world.IdSource.sequence("node"));
                cbr = new InMemoryCbrRecordStore(clock, io.casehub.neocortex.cognitive.world.IdSource.sequence("case"));
            } else {
                mindMap = new InMemoryMindMapStore();
                cbr = new InMemoryCbrRecordStore();
            }
            var principal = new CurrentPrincipal() {
                @Override public String actorId() {return "snapshot-test";}
                @Override public Set<String> groups() {return Set.of();}
                @Override public String tenancyId() {return TENANT;}
                @Override public boolean isCrossTenantAdmin() {return true;}
            };
            this.memory = deterministic
                          ? new InMemoryMemoryStore(principal, clock, io.casehub.neocortex.cognitive.world.IdSource.sequence("mem"))
                          : new InMemoryMemoryStore(principal, clock);
            // A dated event two days ahead of the start, for anticipation.
            var sg = mindMap.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), TENANT);
            mindMap.addNode(NodeInput.of("project review", sg).withProperties(java.util.Map.of("visibility", "public")).withValidFrom(START.plus(Duration.ofDays(2)))
                                     .withPleasure(-0.7).withConfidence(Confidence.stated(1.0, START)), TENANT);
        }
    }

    /** The pipeline as CognitionCoreFactory assembles it (as in the determinism test), over given stores. */
    static final class Rig {
        final StepClock clock;
        final Stores stores;
        final MoodOrchestrator mood;
        final DriveOrchestrator drives;
        final UserModelOrchestrator userModel;
        final DefaultCognitiveResourcePool pool;
        final CognitionCore core;
        final boolean extras;

        Rig() {this(START, null, false);}

        Rig(boolean extras) {this(START, null, extras);}

        /**
         * @param stores the stores to run over, or null for new ones; stores that are handed in
         *               follow this pipeline's clock from now on
         * @param extras also wire anticipation and social inference
         */
        Rig(Instant start, Stores stores, boolean extras) {
            this(start, stores, extras, false);
        }

        /** As the three-argument form; with {@code deterministic}, new stores and the core count their ids. */
        Rig(Instant start, Stores stores, boolean extras, boolean deterministic) {
            this.clock = new StepClock(start);
            this.extras = extras;
            if (stores == null) {
                stores = new Stores(clock, deterministic);
            } else {
                stores.clock.target = clock;
            }
            this.stores = stores;
            var model = model();
            var memory = stores.memory;
            var mindMap = stores.mindMap;
            var cbr = stores.cbr;
            var defaults = EffectiveCognitiveDefaults.forTesting(clock);
            ReflectionOrchestrator noReflections = (agentId, tenantId, since, max) -> List.of();

            mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
            var narrative = new NarrativeOrchestrator(new NarrativeMemory(cbr, NarrativeConfig.defaults()), clock);
            var userMemory = new UserProfileMemory(cbr, UserModelConfig.defaults());
            userMemory.setClock(clock);
            userModel = new UserModelOrchestrator(userMemory, UserModelConfig.defaults(), model, null, clock);
            var mentalMemory = new MentalModelMemory(cbr, MentalModelConfig.defaults());
            mentalMemory.setClock(clock);
            var mentalModel = new MentalModelOrchestrator(mentalMemory, MentalModelConfig.defaults(), clock, model);
            var strategyMemory = new StrategyMemory(cbr, StrategyLearningConfig.defaults());
            strategyMemory.setClock(clock);
            var strategy = new StrategyLearningOrchestrator(strategyMemory, noReflections,
                    StrategyLearningConfig.defaults(), clock, model, null, defaults);
            var channels = new CuriosityChannelComputer();
            var curiosity = new CuriosityDrive(new InformationGapDetector(mindMap), channels, 0.5);
            var driveConfig = DriveConfig.defaults();
            drives = new DriveOrchestrator(curiosity, new CompetenceDrive(strategy),
                    new AffiliationDrive(userModel, driveConfig.affiliationDecayThreshold(),
                                         driveConfig.affiliationStaleDuration(), clock),
                    new AutonomyDrive(mentalModel, driveConfig.autonomyConfidenceFloor()),
                    mood, new DriveComposer(), driveConfig, clock, narrative);
            var goals = new GoalProposalOrchestrator(drives, List.of(), null, null, Optional.empty(), narrative,
                    null, null, GoalProposalConfig.defaults(), GoalEscalationConfig.defaults(), clock, null,
                    mood, memory);
            var innerLife = new InnerLifeOrchestrator(noReflections, List.of(), InnerLifeConfig.defaults(),
                                                      drives, model, clock);
            MemoryHygieneOrchestrator noHygiene = new MemoryHygieneOrchestrator() {
                @Override public void tick(String agentId, String tenantId) {}

                @Override public KnowledgeGapSummary knowledgeGaps(String agentId, String tenantId) {
                    return KnowledgeGapSummary.empty();
                }
            };
            pool = new DefaultCognitiveResourcePool(defaults, clock);
            var mediator = new ConsolidationMediator();
            mediator.setClock(clock);

            var builder = CognitivePipelineBuilder.create(mood, drives)
                    .userModel(userModel).mentalModel(mentalModel).strategy(strategy).narrative(narrative)
                    .goals(goals).memoryHygiene(noHygiene).innerLife(innerLife)
                    .config(CognitionConfig.all())
                    .mindMapStore(mindMap)
                    .attentionMediator(new CognitiveAttentionMediator())
                    .temporalFocus(new DefaultTemporalFocusOrchestrator(q -> List.of(), defaults, clock))
                    .reflectionOrchestrator(new DefaultReflectionRetrievalOrchestrator(memory))
                    .consolidationMediator(mediator)
                    .sessionPipeline(model)
                    .effectiveDefaults(defaults)
                    .appraisal(new LlmAppraisalStrategy(model),
                               new EntityAwareSalienceStrategy(new ConcernBasedSalienceStrategy()))
                    .gutFeeling(memory)
                    .cognitiveResourcePool(pool)
                    .searchBudget(curiosity, pool)
                    .curiosity(curiosity, channels, 0.0, 0.4)
                    .interactionDynamics(new InteractionDynamics(InteractionDynamicsConfig.defaults(), clock))
                    .clock(clock);
            if (stores.deterministic) {
                builder.idSource(io.casehub.neocortex.cognitive.world.IdSource.sequence("core"));
            }
            if (extras) {
                builder.anticipation(new StandingProspects(mindMap, memory, clock, AnticipationConfig.defaults()), clock)
                       .socialInference(new InMemorySocialInference());
            }
            core = builder.build();
            core.setMoodPersister(state -> memory.store(io.casehub.neocortex.memory.mood.MoodEvents.toMemoryInput(state)));
        }

        AgentDescriptor descriptor(String agentId) {
            return AgentDescriptor.builder().agentId(agentId).name(agentId).slot("s").tenancyId(TENANT).build();
        }

        void exchange(String agentId, String text) {
            core.tick(agentId, TENANT, descriptor(agentId), (a, t) -> Set.of(PARTNER), text, PARTNER,
                      new io.casehub.neocortex.cognition.regulation.RegulationContext(null, List.of(PARTNER), null));
            core.recordInteraction(agentId, TENANT, PARTNER, text, "I hear you.");
        }

        void idle(String agentId) {
            core.tick(agentId, TENANT, descriptor(agentId), (a, t) -> Set.of(), null, null, null);
        }

        /** Everything a host can observe of an agent after a tick. */
        String observe(String agentId) {
            var sb = new StringBuilder();
            sb.append("clock=").append(clock.instant()).append('\n');
            sb.append("mood=").append(mood.currentMood(agentId, TENANT).orElse(null)).append('\n');
            sb.append("drives=").append(drives.currentDrives(agentId, TENANT).orElse(null)).append('\n');
            sb.append("evaluations=").append(drives.lastDriveEvaluations(agentId, TENANT)).append('\n');
            sb.append("core-evaluations=").append(core.driveEvaluations(agentId, TENANT)).append('\n');
            var appraisal = core.appraisalParticipant();
            sb.append("fresh=").append(appraisal.freshResult(agentId, TENANT).orElse(null)).append('\n');
            sb.append("current=").append(appraisal.currentResult(agentId, TENANT).orElse(null)).append('\n');
            sb.append("profile=").append(userModel.currentProfile(agentId, PARTNER, TENANT)).append('\n');
            sb.append("tom=").append(core.mentalModel().tomPosterior(agentId, PARTNER, TENANT).orElse(null)).append('\n');
            sb.append("depletion=").append(pool.currentDepletion(agentId, TENANT)).append('\n');
            var budget = core.searchBudgetParticipant();
            if (budget != null) {sb.append("budget=").append(budget.currentBudget(agentId, TENANT).orElse(null)).append('\n');}
            var regulation = core.regulationParticipant();
            if (regulation != null) {
                sb.append("regulation=").append(regulation.currentResult(agentId, TENANT).orElse(null)).append('\n');
            }
            var dynamics = core.interactionDynamics();
            if (dynamics != null) {
                sb.append("irritability=").append(dynamics.generalIrritability(agentId, TENANT)).append('\n');
            }
            if (extras) {
                for (var p : core.anticipationParticipant().held(agentId, TENANT)) {
                    // Node ids are left out: two pipelines with equal stores give their nodes different ids.
                    sb.append("prospect=").append(p.name()).append(' ').append(p.kind()).append(' ')
                      .append(p.intensity()).append(' ').append(p.dueAt()).append('\n');
                }
                var position = core.socialBeliefs().position(agentId);
                if (position != null) {
                    sb.append("social=").append(position.exposureFelt()).append(' ').append(position.betrayalFelt())
                      .append(' ').append(position.round()).append('\n');
                }
            }
            var ctx = new CognitionRenderContext(agentId, TENANT, PARTNER, core.activatedDriveCategories(agentId, TENANT));
            for (CognitionPromptRenderer section : core.promptSections(agentId, TENANT)) {
                String text;
                try {
                    text = section.render(ctx);
                } catch (RuntimeException e) {
                    text = "[render failed: " + e + "]";
                }
                if (text != null && !text.isBlank()) {sb.append("section:").append(text).append('\n');}
            }
            return sb.toString();
        }
    }

    static final String[] SCRIPT = {"insult: you are useless", "praise: that was well done", "deadline: due in an hour",
                                    null, "insult: you are useless", null, null, "praise: that was well done"};
    static final Duration[] GAPS = {Duration.ofSeconds(20), Duration.ofMinutes(2), Duration.ofMinutes(7),
                                    Duration.ofMinutes(31), Duration.ofHours(3)};

    /** Step {@code i} of the script for one agent: an exchange or a quiet tick, then the clock moves. */
    static String step(Rig rig, String agentId, int i) {
        if (i == 0) {rig.core.setConversationTopic(agentId, TENANT, PARTNER, "the project deadline");}
        if (i % 9 == 4) {rig.core.noteInterruption(agentId, TENANT, PARTNER);}
        if (i == 12) {
            rig.core.recordObservedTomPosterior(agentId, "cal", TENANT, new TheoryOfMindPosterior(0.2, 0.3, 0.5));
        }
        if (rig.extras) {
            if (i == 0) {
                rig.core.socialBeliefs().register(agentId, new GameSetup(PLAYERS, 1),
                                                  ObserverKnowledge.faithful(agentId), InferenceParameters.defaults());
            }
            if (i % 4 == 1) {
                int round = i / 4 + 1;
                rig.core.socialBeliefs().witness(agentId, SocialEvent.accused(round, i * 10L, "cal", agentId), null);
                rig.core.socialBeliefs().witness(agentId, SocialEvent.defended(round, i * 10L + 1, PARTNER, agentId), null);
            }
        }
        String text = SCRIPT[i % SCRIPT.length];
        if (text == null) {rig.idle(agentId);} else {rig.exchange(agentId, text);}
        String state = rig.observe(agentId);
        rig.clock.advance(GAPS[i % GAPS.length]);
        return state;
    }

    static List<String> steps(Rig rig, String agentId, int from, int to) {
        var states = new ArrayList<String>();
        for (int i = from; i < to; i++) {states.add(step(rig, agentId, i));}
        return states;
    }

    /**
     * The determinism harness's scripted model, which also answers the regulation system: the
     * strategy and how well it works depend only on the text it is given.
     */
    static io.casehub.platform.agent.session.SessionPipeline model() {
        return io.casehub.neocortex.session.testing.StubPipelines.create(init -> {
            String system = init.systemPrompt() != null ? init.systemPrompt() : "";
            return new io.casehub.platform.agent.AgentSession() {
                @Override
                public io.smallrye.mutiny.Multi<io.casehub.platform.agent.AgentEvent> query(String prompt) {
                    String text = system.contains("emotion regulation system") ? regulation(prompt)
                                                                              : PipelineDeterminismTest.answer(system, prompt);
                    return io.smallrye.mutiny.Multi.createFrom().item(new io.casehub.platform.agent.AgentEvent.TextDelta(text));
                }

                @Override public io.smallrye.mutiny.Uni<Void> interrupt() {return io.smallrye.mutiny.Uni.createFrom().voidItem();}

                @Override public void close(Duration timeout) {}
            };
        });
    }

    static String regulation(String prompt) {
        boolean insult = prompt.contains("insult");
        double effectiveness = insult ? 0.35 : 0.6;
        return String.format(java.util.Locale.ROOT,
                "{\"strategy\":\"%s\",\"targetEmotions\":[\"ANGER\"],\"targetDrives\":[],"
                + "\"peakOriginalIntensity\":0.7,\"regulatedIntensity\":%.3f,\"effectiveness\":%.3f,"
                + "\"narrative\":\"You let the moment pass.\",\"regulationAxis\":null,"
                + "\"environmentalDirective\":null,\"targetAgentId\":null}",
                insult ? "COGNITIVE_CHANGE" : "ATTENTIONAL_DEPLOYMENT", 0.7 * (1 - effectiveness), effectiveness);
    }

    static ObjectMapper mapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule());
    }

    static void assertSameStates(List<String> expected, List<String> actual, int firstStep) {
        assertThat(actual).hasSameSizeAs(expected);
        for (int i = 0; i < expected.size(); i++) {
            var a = expected.get(i).lines().toList();
            var b = actual.get(i).lines().toList();
            for (int line = 0; line < Math.max(a.size(), b.size()); line++) {
                String x = line < a.size() ? a.get(line) : "<missing>";
                String y = line < b.size() ? b.get(line) : "<missing>";
                assertThat(y).as("step %d, line %d", firstStep + i, line).isEqualTo(x);
            }
        }
    }

    // -----------------------------------------------------------------------------------------

    @Test
    void whatWaitsForTheAgentsAttentionRoundTripsAndStaysInItsTenant() throws Exception {
        var signal = new io.casehub.neocortex.mindmap.AttentionSignal("eve", "t1", io.casehub.neocortex.mindmap.SignalCategory.COPING_SUPPRESS,
                "the guards", "the guards", 0.8, "I would rather not know");
        var here = new io.casehub.neocortex.mindmap.AttentionBriefing("eve", "t1", java.util.List.of(signal), 0.0, java.time.Instant.EPOCH);
        var elsewhere = new io.casehub.neocortex.mindmap.AttentionBriefing("eve", "t2", java.util.List.of(), 0.0, java.time.Instant.EPOCH);
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        var saved = new io.casehub.neocortex.cognition.snapshot.CoreSnapshot(null, null, java.util.Set.of(), null,
                java.util.List.of(io.casehub.neocortex.cognition.snapshot.CoreSnapshot.WaitingBriefing.of(here)));
        var read = mapper.readValue(mapper.writeValueAsString(saved), io.casehub.neocortex.cognition.snapshot.CoreSnapshot.class);
        org.assertj.core.api.Assertions.assertThat(read).isEqualTo(saved);

        var mediator = new CognitiveAttentionMediator();
        mediator.queueBriefing(here);
        mediator.queueBriefing(elsewhere);
        mediator.restoreWaiting("eve", "t1", read.waitingAttention().stream().map(b -> b.toBriefing("eve", "t1")).toList());
        org.assertj.core.api.Assertions.assertThat(mediator.waiting("eve", "t1")).containsExactly(here);
        mediator.restoreWaiting("eve", "t1", java.util.List.of());
        org.assertj.core.api.Assertions.assertThat(mediator.waiting("eve", "t1")).isEmpty();
        org.assertj.core.api.Assertions.assertThat(mediator.waiting("eve", "t2")).containsExactly(elsewhere);
    }

    @Test
    void aRestoredAgentInAFreshPipelinePlaysOnExactlyAsTheOriginal() {
        var a = new Rig();
        steps(a, AGENT, 0, 30);
        AgentSnapshot snapshot = a.core.snapshot(AGENT, TENANT);
        var expected = steps(a, AGENT, 30, 50);

        var b = new Rig();
        steps(b, AGENT, 0, 30);
        assertThat(b.clock.instant()).isEqualTo(snapshot.takenAt());

        var c = new Rig(snapshot.takenAt(), b.stores, false);
        c.core.restore(snapshot);
        var actual = steps(c, AGENT, 30, 50);

        assertSameStates(expected, actual, 30);
        // The run reached the parts that carry state across ticks.
        assertThat(snapshot.mood()).isNotNull();
        assertThat(snapshot.drives()).isNotNull();
        assertThat(snapshot.appraisal()).isNotNull();
        assertThat(snapshot.pool()).isNotNull();
        assertThat(snapshot.regulation()).isNotNull();
        assertThat(snapshot.regulation().result()).isNotNull();
        assertThat(snapshot.userModel()).isNotNull();
        assertThat(snapshot.mentalModel()).isNotNull();
        assertThat(snapshot.interaction()).isNotNull();
        assertThat(snapshot.core().observedTomSubjects()).contains("cal");
        assertThat(String.join("", expected)).contains("ANGER").contains("section:");
    }

    @Test
    void aSnapshotForksIntoWhatIfBranchesAndIsItselfUnchanged() throws Exception {
        var a = new Rig();
        steps(a, AGENT, 0, 30);
        AgentSnapshot snapshot = a.core.snapshot(AGENT, TENANT);
        var mapper = mapper();
        String before = mapper.writeValueAsString(snapshot);

        var b1 = new Rig();
        steps(b1, AGENT, 0, 30);
        var b2 = new Rig();
        steps(b2, AGENT, 0, 30);
        var hostile = new Rig(snapshot.takenAt(), b1.stores, false);
        hostile.core.restore(snapshot);
        var friendly = new Rig(snapshot.takenAt(), b2.stores, false);
        friendly.core.restore(snapshot);

        hostile.exchange(AGENT, "insult: you are useless");
        friendly.exchange(AGENT, "praise: that was well done");

        double hostileMood = hostile.mood.currentMood(AGENT, TENANT).orElseThrow().pleasure();
        double friendlyMood = friendly.mood.currentMood(AGENT, TENANT).orElseThrow().pleasure();
        assertThat(hostileMood).isLessThan(friendlyMood);
        assertThat(hostile.observe(AGENT)).isNotEqualTo(friendly.observe(AGENT));
        assertThat(hostile.core.appraisalParticipant().freshResult(AGENT, TENANT).orElseThrow().emotions())
                .anyMatch(e -> e.pad().pleasure() < 0);

        assertThat(mapper.writeValueAsString(snapshot)).as("the snapshot is not touched by playing on").isEqualTo(before);
        assertThat(mapper.readValue(before, AgentSnapshot.class)).isEqualTo(snapshot);
    }

    @Test
    void aSnapshotRoundTripsThroughJsonAndTheCopyRestoresTheSameAgent() throws Exception {
        var a = new Rig();
        steps(a, AGENT, 0, 30);
        AgentSnapshot snapshot = a.core.snapshot(AGENT, TENANT);
        var expected = steps(a, AGENT, 30, 35);

        var mapper = mapper();
        String json = mapper.writeValueAsString(snapshot);
        AgentSnapshot copy = mapper.readValue(json, AgentSnapshot.class);
        assertThat(copy).isEqualTo(snapshot);
        assertThat(mapper.readTree(mapper.writeValueAsString(copy))).isEqualTo(mapper.readTree(json));

        var b = new Rig();
        steps(b, AGENT, 0, 30);
        var c = new Rig(copy.takenAt(), b.stores, false);
        c.core.restore(copy);
        assertSameStates(expected, steps(c, AGENT, 30, 35), 30);
    }

    @Test
    void restoringOneAgentLeavesAnotherUntouched() {
        var rig = new Rig();
        for (int i = 0; i < 12; i++) {
            step(rig, AGENT, i);
            rig.exchange(OTHER, SCRIPT[(i + 3) % SCRIPT.length] != null ? SCRIPT[(i + 3) % SCRIPT.length] : "hello");
        }
        AgentSnapshot early = rig.core.snapshot(AGENT, TENANT);
        for (int i = 12; i < 20; i++) {
            step(rig, AGENT, i);
            rig.exchange(OTHER, SCRIPT[(i + 3) % SCRIPT.length] != null ? SCRIPT[(i + 3) % SCRIPT.length] : "hello");
        }
        String otherBefore = rig.observe(OTHER);
        var otherSnapshotBefore = rig.core.snapshot(OTHER, TENANT);
        var agentLater = rig.core.snapshot(AGENT, TENANT);

        rig.core.restore(early);

        assertThat(rig.observe(OTHER)).isEqualTo(otherBefore);
        assertThat(rig.core.snapshot(OTHER, TENANT)).isEqualTo(otherSnapshotBefore);
        var agentNow = rig.core.snapshot(AGENT, TENANT);
        assertThat(agentNow.mood()).isEqualTo(early.mood()).isNotEqualTo(agentLater.mood());
        assertThat(agentNow.appraisal()).isEqualTo(early.appraisal());
    }

    @Test
    void restoreReplacesTheAgentRatherThanMergingIntoIt() {
        var empty = new Rig().core.snapshot(AGENT, TENANT);
        var rig = new Rig();
        steps(rig, AGENT, 0, 10);
        assertThat(rig.core.snapshot(AGENT, TENANT).mood()).isNotNull();

        rig.core.restore(empty);

        var after = rig.core.snapshot(AGENT, TENANT);
        assertThat(after.mood()).isNull();
        assertThat(after.drives()).isNull();
        assertThat(after.appraisal()).isNull();
        assertThat(after.pool()).isNull();
        assertThat(after.userModel()).isNull();
        assertThat(after.interaction()).isNull();
        assertThat(rig.mood.currentMood(AGENT, TENANT)).isEmpty();
        assertThat(rig.core.promptSections(AGENT, TENANT)).isEmpty();
    }

    @Test
    void aSnapshotFromANewerFormatIsRefused() {
        var s = new Rig().core.snapshot(AGENT, TENANT);
        var newer = new AgentSnapshot(AgentSnapshot.FORMAT_VERSION + 1, s.agentId(), s.tenantId(), s.takenAt(),
                s.core(), s.mood(), s.drives(), s.curiosity(), s.appraisal(), s.regulation(), s.pool(),
                s.mentalModel(), s.userModel(), s.strategy(), s.goals(), s.goalBridge(), s.cognitiveGoals(),
                s.gutFeeling(), s.searchBudget(), s.situational(), s.subThoughts(), s.dissonance(),
                s.anticipation(), s.interaction(), s.social(), s.domainActivation());
        assertThatThrownBy(() -> new Rig().core.restore(newer))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("format version " + (AgentSnapshot.FORMAT_VERSION + 1))
                .hasMessageContaining("newer");
    }

    @Test
    void restoringLaterShowsTheTimeThatHasPassed() {
        var a = new Rig();
        steps(a, AGENT, 0, 30);
        AgentSnapshot snapshot = a.core.snapshot(AGENT, TENANT);
        double depletionThen = a.pool.currentDepletion(AGENT, TENANT);

        var b = new Rig();
        steps(b, AGENT, 0, 30);
        var later = new Rig(snapshot.takenAt().plus(Duration.ofHours(1)), b.stores, false);
        later.core.restore(snapshot);

        assertThat(later.core.snapshot(AGENT, TENANT).pool()).isEqualTo(snapshot.pool());
        assertThat(later.pool.currentDepletion(AGENT, TENANT)).isLessThanOrEqualTo(depletionThen);
        if (snapshot.appraisal() != null && snapshot.appraisal().result() != null) {
            assertThat(later.core.appraisalParticipant().currentResult(AGENT, TENANT).map(r -> r.emotions().size()).orElse(0))
                    .as("an hour later the felt emotion has faded").isLessThanOrEqualTo(
                            a.core.appraisalParticipant().currentResult(AGENT, TENANT).map(r -> r.emotions().size()).orElse(0));
        }
    }

    /**
     * With interaction dynamics, anticipation and social inference on, their state is in the
     * snapshot and survives the fork. The reference is a second pipeline that runs the whole
     * script (equal by determinism); the restored pipeline runs over the stores of the one the
     * snapshot was taken from, so the node ids the saved state refers to are the ones in its stores.
     */
    @Test
    void interactionAnticipationAndSocialStateSurviveTheFork() throws Exception {
        var reference = new Rig(true);
        steps(reference, AGENT, 0, 30);
        var expected = steps(reference, AGENT, 30, 45);

        var a = new Rig(true);
        steps(a, AGENT, 0, 30);
        AgentSnapshot snapshot = a.core.snapshot(AGENT, TENANT);
        assertThat(snapshot.interaction()).isNotNull();
        assertThat(snapshot.interaction().partners()).containsKey(PARTNER);
        assertThat(snapshot.anticipation()).isNotNull();
        assertThat(snapshot.anticipation().held()).isNotEmpty();
        assertThat(snapshot.social()).isNotNull();
        assertThat(snapshot.social().mind().events()).isNotEmpty();
        assertThat(snapshot.mood().standingBiases()).containsKey("anticipation");

        var json = mapper().writeValueAsString(snapshot);
        var copy = mapper().readValue(json, AgentSnapshot.class);
        assertThat(copy).isEqualTo(snapshot);

        var c = new Rig(snapshot.takenAt(), a.stores, true);
        c.core.restore(copy);
        var actual = steps(c, AGENT, 30, 45);
        assertSameStates(expected, actual, 30);
        assertThat(String.join("", expected)).contains("prospect=project review").contains("social=");
    }

    // -----------------------------------------------------------------------------------------

    /**
     * Every map or set a stateful pipeline class holds must be accounted for: saved in the
     * snapshot, or recomputed on the next tick from saved state and the stores (with the reason),
     * or listed as not saved (with the reason). A new field fails here until it is classified.
     */
    @Test
    void everyMapAndSetOnTheStatefulClassesIsAccountedFor() {
        List<Class<?>> classes = List.of(
                CognitionCore.class,
                MoodOrchestrator.class, DriveOrchestrator.class, CuriosityDrive.class, AffiliationDrive.class,
                AutonomyDrive.class, CompetenceDrive.class,
                io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant.class,
                io.casehub.neocortex.cognition.regulation.EmotionRegulationTickParticipant.class,
                io.casehub.neocortex.cognition.regulation.RegulationMonitor.class,
                io.casehub.neocortex.cognition.prompt.observation.RegulationTracker.class,
                DefaultCognitiveResourcePool.class,
                MentalModelOrchestrator.class, UserModelOrchestrator.class, StrategyLearningOrchestrator.class,
                NarrativeOrchestrator.class, GoalProposalOrchestrator.class,
                io.casehub.neocortex.cognition.goal.DriveGoalBridgeParticipant.class,
                io.casehub.neocortex.cognition.goal.CognitiveGoalOrchestrator.class,
                io.casehub.neocortex.cognition.gut.GutFeelingParticipant.class,
                io.casehub.neocortex.cognition.search.SearchBudgetTickParticipant.class,
                io.casehub.neocortex.cognition.situational.SituationalPersonalityParticipant.class,
                io.casehub.neocortex.cognition.situational.PersonalityStateService.class,
                io.casehub.neocortex.cognition.subthought.SubThoughtTickParticipant.class,
                io.casehub.neocortex.cognition.dissonance.DissonanceTickParticipant.class,
                io.casehub.neocortex.cognition.dissonance.DissonanceDetectionPhase.class,
                io.casehub.neocortex.cognition.anticipation.AnticipationTickParticipant.class,
                StandingProspects.class,
                InteractionDynamics.class,
                io.casehub.neocortex.cognition.social.SocialBeliefs.class,
                DefaultTemporalFocusOrchestrator.class, DefaultReflectionRetrievalOrchestrator.class,
                InnerLifeOrchestrator.class,
                DomainActivationParticipant.class, CognitiveProfileParticipant.class);

        Set<String> saved = Set.of(
                "CognitionCore.lastMoodDelta", "CognitionCore.observedTom", "CognitionCore.lastPersistedMood",
                "MoodOrchestrator.states", "MoodOrchestrator.lastTickTimes",
                "DriveOrchestrator.profiles", "DriveOrchestrator.lastEvaluations",
                "DriveOrchestrator.pendingAppraisalModulations", "DriveOrchestrator.pendingAppraisalDescriptions",
                "DriveOrchestrator.lastTickTimes", "DriveOrchestrator.preTickBaselines",
                "CuriosityDrive.lastGapsByAgent", "CuriosityDrive.lastChannelByAgent",
                "AppraisalTickParticipant.results", "AppraisalTickParticipant.freshThisTick",
                "AppraisalTickParticipant.habituationStates", "AppraisalTickParticipant.lastSeen",
                "AppraisalTickParticipant.concernSaliences", "AppraisalTickParticipant.channelWeights",
                "AppraisalTickParticipant.regulatedNarratives", "AppraisalTickParticipant.resultEventRefs",
                "AppraisalTickParticipant.inputActivations", "AppraisalTickParticipant.lastTickTimes",
                "AppraisalTickParticipant.resultTimes",
                "EmotionRegulationTickParticipant.failureSignals", "EmotionRegulationTickParticipant.results",
                "EmotionRegulationTickParticipant.copingStates",
                "RegulationMonitor.states", "RegulationTracker.history",
                "DefaultCognitiveResourcePool.accumulators",
                "MentalModelOrchestrator.states", "MentalModelOrchestrator.tomPosteriors",
                "MentalModelOrchestrator.tomPosteriorTimes",
                "UserModelOrchestrator.states",
                "StrategyLearningOrchestrator.states", "StrategyLearningOrchestrator.lastTickTimes",
                "GoalProposalOrchestrator.states", "GoalProposalOrchestrator.lastTickTimes",
                "DriveGoalBridgeParticipant.states",
                "DomainActivationParticipant.lastComputedAt", "DomainActivationParticipant.snapshots",
                "CognitiveGoalOrchestrator.lastSurfacedTimestamps",
                "GutFeelingParticipant.results", "GutFeelingParticipant.lastTickTimes",
                "SearchBudgetTickParticipant.results", "SearchBudgetTickParticipant.lastTickTimes",
                "SituationalPersonalityParticipant.lastResults", "SituationalPersonalityParticipant.lastResultAccess",
                "PersonalityStateService.compositionVersionCache",
                "SubThoughtTickParticipant.state", "SubThoughtTickParticipant.asyncCache",
                "DissonanceTickParticipant.raised", "DissonanceDetectionPhase.cache",
                "AnticipationTickParticipant.held", "AnticipationTickParticipant.lastSeen",
                "StandingProspects.lastRecorded", "StandingProspects.settled",
                "InteractionDynamics.ledgers",
                "SocialBeliefs.registered", "SocialBeliefs.rounds");

        Map<String, String> derived = Map.ofEntries(
                Map.entry("CognitionCore.agentState", "the view each tick builds from its arguments and the mediators; rebuilt by the next tick"),
                Map.entry("CognitionCore.customParticipants", "wiring, not agent state"),
                Map.entry("CognitionCore.worldComponents", "wiring: the stores a world save point covers, not agent state"),
                Map.entry("CognitionCore.needTierMapping", "configuration, not agent state"),
                Map.entry("AffiliationDrive.lastProfilesByAgent", "recomputed from the saved user model on every drive tick; only exposed by an accessor"),
                Map.entry("AutonomyDrive.lastSnapshotsByAgent", "recomputed from the saved mental model on every drive tick; only exposed by an accessor"),
                Map.entry("CompetenceDrive.lastTrendByAgent", "recomputed from the saved strategy state on every drive tick; only exposed by an accessor"),
                Map.entry("AppraisalTickParticipant.contexts", "replaced by the same tick's appraisal before coping reads it; coping acts only on a fresh appraisal"),
                Map.entry("EmotionRegulationTickParticipant.historySubgraphByTenant", "per-tenant lookup of a subgraph id in the MindMap store"),
                Map.entry("CapsSettlementParticipant.settlements", "the CAPS settle of this tick's fresh appraisal; cleared at tick start, presence implies fresh"),
                Map.entry("NarrativeOrchestrator.cache", "reloaded from the narrative memory (CBR store) on every narrative tick, before anything reads it"),
                Map.entry("NarrativeOrchestrator.tickLocks", "locks"),
                Map.entry("NarrativeOrchestrator.lastTickTimes", "idle eviction of the narrative cache, which is itself derived"),
                Map.entry("CognitiveGoalOrchestrator.states", "goal emotions recomputed from the MindMap store every tick"),
                Map.entry("CognitiveGoalOrchestrator.standing", "whether a goal stands, recomputed from the MindMap store every tick (A7)"),
                Map.entry("PersonalityStateService.stateCache", "written to the MindMap store on every transition and read back from it"),
                Map.entry("PersonalityStateService.subgraphIds", "per-tenant lookup of a subgraph id in the MindMap store"),
                Map.entry("CognitiveProfileParticipant.resolvedByAgent", "what each agent knows of the things in front of it; recomputed from the stores on every tick"),
                Map.entry("SocialBeliefs.positions", "read afresh from the inference engine at the start of every tick"),
                Map.entry("DefaultTemporalFocusOrchestrator.focusByAgent", "recomputed from the stores and the clock at the start of every tick"),
                Map.entry("DefaultReflectionRetrievalOrchestrator.byAgent", "re-read from the memory store at the start of every tick"),
                Map.entry("PersonalityStateService.facetNames", "configuration, not agent state"),
                Map.entry("CognitiveGoalOrchestrator.tickLocks", "locks"),
                Map.entry("MoodOrchestrator.tickLocks", "locks"), Map.entry("DriveOrchestrator.tickLocks", "locks"),
                Map.entry("MentalModelOrchestrator.tickLocks", "locks"), Map.entry("UserModelOrchestrator.tickLocks", "locks"),
                Map.entry("StrategyLearningOrchestrator.tickLocks", "locks"), Map.entry("GoalProposalOrchestrator.tickLocks", "locks"));

        Map<String, String> notSaved = Map.ofEntries(
                Map.entry("InnerLifeOrchestrator.agentStates", "host-driven (tick() does not call it); its event buffer holds arbitrary LevelEvent payloads"),
                Map.entry("InnerLifeOrchestrator.lastTickTimes", "goes with the inner-life state above"),
                Map.entry("InnerLifeOrchestrator.tickLocks", "locks"),
                Map.entry("CognitionCore.coldStartChecked", "runtime-only dedup; re-checks on restore are idempotent"),
                Map.entry("CognitionCore.characterNodesWritten",
                          "runtime-only dedup of the character-node copy; a re-run after restore finds the agent's nodes in the MindMap and changes nothing"));

        var unaccounted = new TreeSet<String>();
        for (var type : classes) {
            for (Field f : type.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) {continue;}
                if (!Map.class.isAssignableFrom(f.getType()) && !Set.class.isAssignableFrom(f.getType())) {continue;}
                String name = type.getSimpleName() + "." + f.getName();
                if (!saved.contains(name) && !derived.containsKey(name) && !notSaved.containsKey(name)) {
                    unaccounted.add(name);
                }
            }
        }
        assertThat(unaccounted).as("maps and sets neither saved, derived nor listed as not saved").isEmpty();
        assertThat(derived.values()).allMatch(reason -> !reason.isBlank());
    }
}
