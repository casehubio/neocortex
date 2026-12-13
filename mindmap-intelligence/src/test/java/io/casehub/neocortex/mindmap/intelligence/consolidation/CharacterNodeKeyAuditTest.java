package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.session.SessionPipeline;
import io.smallrye.mutiny.Multi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The character-node readers agree on one key form per node kind: the form the consumer guide tells a host
 * to seed (§What a host must call, character dossier). Each test seeds that form and shows the reader finds it,
 * and that a key the guide does not name is not read.
 *
 * <p>Provenance: engineering choice (a data contract between a host and the readers; no claim about minds).
 */
class CharacterNodeKeyAuditTest {

    private static final String TENANT = "t1";
    private static final String AGENT = "ava";

    private InMemoryMindMapStore store;
    private String mind;
    private final List<String> prompts = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        mind = store.createSubgraph(new SubgraphInput("cognitive-" + AGENT, SubgraphTypes.COGNITIVE, null), TENANT);
        node("gallantry", Map.of("cognitiveKind", "drive-intensity", "agent-id", AGENT,
                                 "drive-type", "gallantry", "intensity", "0.9"));
        node("Your father knelt to help the stranger", Map.of("cognitiveKind", "formative-experience",
                "agent-id", AGENT, "source-memory-id", "m1", "situation-types", "formation,gallantry"));
    }

    /** The relationship prose is {@code rel.description} (the key the drive-description phase also reads). */
    @Test
    void otherModelPhase_readsTheDocumentedRelationalSchemaForm() {
        node("rel-ava-mara", Map.of("cognitiveKind", "relational-schema", "agent-id", AGENT, "target-id", "mara",
                                    "rel.role", "rival", "rel.description", "She took the post you were promised"));
        var phase = new OtherModelDerivationPhase(store);
        phase.setSessionPipeline(pipeline("{\"empathic_sensing\": \"x\"}"));

        phase.run(TENANT, List.of());

        assertThat(prompts).isNotEmpty();
        assertThat(String.join("\n", prompts)).contains("She took the post you were promised");
    }

    /** One documented form: the undocumented key {@code schema} is not a second way in. */
    @Test
    void otherModelPhase_readsNoOtherProseKey() {
        node("rel-ava-mara", Map.of("cognitiveKind", "relational-schema", "agent-id", AGENT, "target-id", "mara",
                                    "rel.role", "rival", "schema", "An undocumented key"));
        var phase = new OtherModelDerivationPhase(store);
        phase.setSessionPipeline(pipeline("{\"empathic_sensing\": \"x\"}"));

        phase.run(TENANT, List.of());

        assertThat(prompts).isNotEmpty();
        assertThat(String.join("\n", prompts)).doesNotContain("An undocumented key");
    }

    /** Facets: {@code facet} and {@code score} on the 0–100 scale; attachment: {@code style}, {@code anxiety}, {@code avoidance}. */
    @Test
    void driveDescriptionPhase_readsTheDocumentedFacetAndAttachmentForm() {
        node("facet-hostility", Map.of("cognitiveKind", "personality-facet", "agent-id", AGENT,
                                       "facet", "Hostility", "score", "85"));
        node("attachment-style", Map.of("cognitiveKind", "attachment-style", "agent-id", AGENT,
                                        "style", "anxious", "anxiety", "0.8", "avoidance", "0.2"));
        var phase = new DriveDescriptionGenerationPhase(store);
        phase.setSessionPipeline(pipeline("{\"description\": \"A warmth rises.\"}"));

        phase.run(TENANT, List.of());

        String all = String.join("\n", prompts);
        assertThat(all).contains("Hostility: 85/100");
        assertThat(all).contains("Attachment: anxious (anxiety=0.8, avoidance=0.2)");
    }

    private void node(String name, Map<String, String> props) {
        store.addNode(NodeInput.of(name, mind).withProperties(props), TENANT);
    }

    private SessionPipeline pipeline(String reply) {
        return StubPipelines.create(init -> new AgentSession() {
            @Override
            public Multi<AgentEvent> query(String userPrompt) {
                prompts.add(userPrompt);
                return Multi.createFrom().items(new AgentEvent.TextDelta(reply));
            }

            @Override
            public io.smallrye.mutiny.Uni<Void> interrupt() {
                return io.smallrye.mutiny.Uni.createFrom().voidItem();
            }

            @Override
            public void close(java.time.Duration timeout) {}
        });
    }
}
