package io.casehub.neocortex.generation;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.MindMapExtractor;
import dev.langchain4j.model.chat.ChatModel;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentProvider;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.AgentSessionConfig;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.claude.ClaudeAgentClient;
import io.casehub.platform.agent.claude.ClaudeAgentProperties;
import io.casehub.platform.agent.claude.ClaudeAgentProvider;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.smallrye.mutiny.Multi;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("llm-eval")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExtractionParityTest {

    private static final String TENANT = "parity-test";
    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "parity"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    private InMemoryMindMapStore mindMap;
    private GenerationResult result;
    private int totalEntities;
    private int goalEntities;
    private int totalEdges;
    private Set<String> edgeTypes;


    @SuppressWarnings("unchecked")
    private static <T> Instance<T> unsatisfied() {
        return new Instance<>() {
            @Override
            public T get()                                                                                                          {return null;}

            @Override
            public boolean isUnsatisfied()                                                                                          {return true;}

            @Override
            public boolean isResolvable()                                                                                           {return false;}

            @Override
            public boolean isAmbiguous()                                                                                            {return false;}

            @Override
            public void destroy(T i)                                                                                                {}

            @Override
            public Instance.Handle<T> getHandle()                                                                                   {return null;}

            @Override
            public Iterable<Instance.Handle<T>> handles()                                                                           {return null;}

            @Override
            public Instance<T> select(java.lang.annotation.Annotation... q)                                                         {return this;}

            @Override
            public <U extends T> Instance<U> select(Class<U> s, java.lang.annotation.Annotation... q)                               {return null;}

            @Override
            public <U extends T> Instance<U> select(jakarta.enterprise.util.TypeLiteral<U> s, java.lang.annotation.Annotation... q) {return null;}

            @Override
            public java.util.Iterator<T> iterator()                                                                                 {return List.<T>of().iterator();}
        };
    }

    @BeforeAll
    void generateFromPassages() throws IOException {
        AgentProvider provider = createProviderOrSkip();
        assumeTrue(provider != null, "No Vertex credentials");

        mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var caps = new InMemoryCapsEngine();
        var classifier = new RuleBasedSituationClassifier(caps.topology());
        var registry = new CognitiveDefaultsRegistry();

        @SuppressWarnings("unchecked")
        ChatModel chatModel = new AgentProviderChatModel(provider);
        Instance<ChatModel> providerInstance = new Instance<>() {
            @Override public ChatModel get() { return chatModel; }
            @Override public boolean isUnsatisfied() { return false; }
            @Override public boolean isResolvable() { return true; }
            @Override public boolean isAmbiguous() { return false; }
            @Override public void destroy(ChatModel i) {}
            @Override public Instance.Handle<ChatModel> getHandle() { return null; }
            @Override public Iterable<Instance.Handle<ChatModel>> handles() { return null; }
            @Override public Instance<ChatModel> select(java.lang.annotation.Annotation... q) { return this; }
            @Override public <U extends ChatModel> Instance<U> select(Class<U> s, java.lang.annotation.Annotation... q) { return null; }
            @Override public <U extends ChatModel> Instance<U> select(jakarta.enterprise.util.TypeLiteral<U> s, java.lang.annotation.Annotation... q) { return null; }
            @Override public java.util.Iterator<ChatModel> iterator() { return List.of(chatModel).iterator(); }
        };

        var extractor = new MindMapExtractor(mindMap, providerInstance,
                unsatisfied(), unsatisfied(), unsatisfied());
        var config = new GenerationConfig(TENANT, "darwin",
                "Charles Darwin", "darwin", 0, true, false);

        var allPassages = PassageLoader.load(
                getClass().getResourceAsStream("/darwin-passages.json"));
        assumeTrue(allPassages.size() == 26, "Expected 26 passages");
        var passages = allPassages.subList(0, 5);

        var pipeline = new GenerationPipeline(
                mindMap, memory, caps, classifier, extractor, registry, config, null);
        result = pipeline.generate(passages);

        var allNodes = mindMap.search(MindMapQuery.of(TENANT, 100_000));
        totalEntities = allNodes.size();
        goalEntities = (int) allNodes.stream()
                .filter(n -> SubgraphTypes.GOAL.equals(n.subgraphType()))
                .count();

        edgeTypes = new HashSet<>();
        var edgeIds = new HashSet<String>();
        for (var node : allNodes) {
            for (var edge : mindMap.neighbors(node.id(), TENANT)) {
                edgeIds.add(edge.id());
                edgeTypes.add(edge.edgeType());
            }
        }
        totalEdges = edgeIds.size();

        System.out.println("\n=== Extraction Parity Report ===");
        System.out.printf("Passages: %d%n", result.passagesProcessed());
        System.out.printf("Entities: %d (goals: %d)%n", totalEntities, goalEntities);
        System.out.printf("Edges: %d%n", totalEdges);
        System.out.printf("Memories: %d%n", result.memoriesCreated());
        System.out.printf("Edge types: %s%n", edgeTypes);
        System.out.println("================================\n");
    }

    @Test
    void entityCountExceedsThreshold() {
        assertThat(totalEntities)
                .as("total entities from 5 passages")
                .isGreaterThan(20);
    }

    @Test
    void goalEntitiesExtracted() {
        assertThat(goalEntities)
                .as("goal entities present — GOAL type in STRUCTURE_PROMPT produces goals")
                .isGreaterThan(0);
    }

    @Test
    void edgeCountExceedsThreshold() {
        assertThat(totalEdges)
                .as("total edges from 5 passages (pro-rata from Python 925/26 ≈ 178)")
                .isGreaterThan(100);
    }

    @Test
    void pursuesEdgeTypePresent() {
        assertThat(edgeTypes)
                .as("pursues edge type should exist (goals → pursues edges)")
                .contains("pursues");
    }

    @Test
    void memoriesCreatedForAllPassages() {
        assertThat(result.memoriesCreated())
                .as("one memory per passage minimum")
                .isGreaterThanOrEqualTo(5);
    }

    private AgentProvider createProviderOrSkip() {
        String projectId = System.getenv("ANTHROPIC_VERTEX_PROJECT_ID");
        if (projectId == null || projectId.isBlank()) return null;

        var props = new ClaudeAgentProperties() {
            @Override public Optional<String> binaryPath() { return Optional.empty(); }
            @Override public Duration defaultTimeout() { return Duration.ofMinutes(10); }
            @Override public int maxConcurrentSessions() { return 1; }
        };
        var env = Map.of(
                "CLAUDE_CODE_USE_VERTEX", "1",
                "ANTHROPIC_VERTEX_PROJECT_ID", projectId,
                "ANTHROPIC_VERTEX_REGION",
                System.getenv().getOrDefault("ANTHROPIC_VERTEX_REGION", "us-east5"));
        var client = new ClaudeAgentClient(props, env);
        var backend = new ClaudeAgentProvider(client);
        return new AgentProvider() {
            @Override public Multi<AgentEvent> invoke(AgentSessionConfig config) {
                return backend.invoke(config);
            }
            @Override public AgentSession openSession(AgentSessionInit init) {
                return backend.openSession(init);
            }
        };
    }
}
