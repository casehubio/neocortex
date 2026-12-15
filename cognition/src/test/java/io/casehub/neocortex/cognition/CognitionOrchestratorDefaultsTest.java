package io.casehub.neocortex.cognition;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The module must be able to assemble its own orchestrators. Built here by hand, the way the
 * container would, to prove the default composition is complete and shares one curiosity drive.
 */
class CognitionOrchestratorDefaultsTest {

    @SuppressWarnings("unchecked")
    private static <T> Instance<T> none() {
        Instance<T> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(false);
        when(instance.stream()).thenAnswer(inv -> Stream.empty());
        return instance;
    }

    @SuppressWarnings("unchecked")
    private static <T> Instance<T> of(T value) {
        Instance<T> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(true);
        when(instance.get()).thenReturn(value);
        when(instance.stream()).thenAnswer(inv -> Stream.of(value));
        return instance;
    }

    @Test
    void theDefaultCompositionBuildsEveryOrchestratorAndSharesTheCuriosityDrive() {
        var configs = new CognitionDefaultBeans();
        var beans   = new CognitionOrchestratorDefaults();
        MindMapStore store = new InMemoryMindMapStore();
        var cbr   = new InMemoryCbrRecordStore();
        var clock = Clock.systemUTC();
        var mood  = new MoodOrchestrator(MoodConfig.defaults());

        var channelComputer = beans.curiosityChannelComputer();
        CuriosityDrive curiosity = beans.curiosityDrive(store, channelComputer);

        beans.sessionPipeline = none();
        beans.memoryRetriever = none();
        beans.effectiveDefaults = none();
        beans.defaultsRegistry = none();
        beans.mindMapStore = of(store);
        beans.memoryStore = none();
        beans.curiosityDrive = of(curiosity);
        beans.civilityConstraints = none();
        beans.driveGoalMappers = none();
        beans.formationStrategy = none();
        beans.deductiveStrategy = none();
        beans.goalSignalStore = none();
        beans.escalationPolicy = none();
        beans.crossAxisEnricher = none();

        var narrative = beans.narrativeOrchestrator(beans.narrativeMemory(cbr, configs.narrativeConfig()), clock);
        beans.narrativeOrchestrator = of(narrative);
        var mentalModel = beans.mentalModelOrchestrator(
                beans.mentalModelMemory(cbr, configs.mentalModelConfig(), clock), configs.mentalModelConfig(), clock);
        var userModel = beans.userModelOrchestrator(
                beans.userProfileMemory(cbr, configs.userModelConfig(), clock), configs.userModelConfig(), clock);
        var reflection = mock(ReflectionOrchestrator.class);
        var strategy = beans.strategyLearningOrchestrator(
                beans.strategyMemory(cbr, configs.strategyLearningConfig(), clock), reflection,
                configs.strategyLearningConfig(), clock);
        var drives = beans.driveOrchestrator(strategy, userModel, mentalModel, mood,
                                             beans.driveComposer(), configs.driveConfig(), clock);
        var goals = beans.goalProposalOrchestrator(drives, mood, configs.goalProposalConfig(),
                                                   configs.goalEscalationConfig(), clock);
        var innerLife = beans.innerLifeOrchestrator(reflection, configs.innerLifeConfig(), drives, clock);

        assertThat(Stream.of(narrative, mentalModel, userModel, strategy, drives, goals, innerLife)).doesNotContainNull();

        // Something the agent half-knows, so there is a gap to be curious about.
        var sg = store.createSubgraph(new SubgraphInput("people", SubgraphTypes.PERSON, null), "tenant");
        store.addNode(NodeInput.of("Bob", sg).withConfidence(Confidence.stated(0.5, Instant.now()))
                .withProperty("agent-id", "alice"), "tenant");
        var descriptor = AgentDescriptor.builder().agentId("alice").name("Alice").slot("s").tenancyId("tenant").build();

        drives.tick("alice", "tenant", descriptor);

        // The drive orchestrator evaluated the same instance the prompt section and search budget read.
        assertThat(curiosity.lastChannel("alice")).isNotNull();

        var core = CognitivePipelineBuilder.create(mood, drives)
                .userModel(userModel).mentalModel(mentalModel).strategy(strategy).narrative(narrative)
                .goals(goals).innerLife(innerLife).mindMapStore(store)
                .config(CognitionConfig.none().with("mood", true).with("drives", true).with("goals", true)
                                       .with("narrative", true).with("userModel", true)
                                       .with("mentalModel", true).with("strategy", true))
                .build();
        assertThat(core.enabledButUnwired()).isEmpty();
        core.tick("alice", "tenant", descriptor, (a, t) -> Set.of(), "hello", null, null);
    }
}
