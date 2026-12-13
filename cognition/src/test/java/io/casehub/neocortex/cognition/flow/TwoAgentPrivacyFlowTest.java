package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two characters in one tenant and one set of stores. Ava holds a private goal, private memories and
 * private nodes; the stores also hold content with no owner at all. None of that text may appear in any
 * section of Ben's rendered prompt, on the factory path or the builder path, whichever of the two ticked
 * last. Ava's own prompt must still show her own content (otherwise the test proves nothing), and both see
 * what the host marked public.
 *
 * <p>The rule under test: content with no owner is visible to nobody; content every agent may see carries
 * {@code visibility=public} (docs/research/2026-12-13-agent-isolation-audit.md).
 */
class TwoAgentPrivacyFlowTest {

    private static final String AVA_GOAL = "Unmask the heir before midnight";
    private static final String AVA_NODE = "ava suspects ben forged the will";
    private static final String AVA_NODE_2 = "ava hid the first will in the cellar";
    private static final String AVA_MEMORY = "Mara told Ava where the second will is hidden";
    private static final String AVA_IMPORTED = "Ava burned her brother's letters in 1987";
    private static final String OWNERLESS_GOAL = "Poison the soup at dinner";
    private static final String OWNERLESS_NODE = "somebody saw the gardener at the well";
    private static final String OWNERLESS_MEMORY = "Mara is secretly the gardener's daughter";
    private static final String PUBLIC_MEMORY = "Mara is the housekeeper of the manor";
    private static final String PUBLIC_GOAL = "Be in the dining room at eight";

    private static final List<String> NOT_FOR_BEN = List.of(
            AVA_GOAL, AVA_NODE, AVA_NODE_2, AVA_MEMORY, AVA_IMPORTED, OWNERLESS_GOAL, OWNERLESS_NODE, OWNERLESS_MEMORY);

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void noneOfAvasPrivateContent_norAnyOwnerlessContent_reachesBensPrompt(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        seed(h);
        Duration step = Duration.ofMinutes(10);

        // Ben ticks, then Ava: Ben's prompt is assembled after Ava's tick (a host that ticks everyone, then renders).
        h.step(BEN, step, "cold", "Mara ignored your greeting", "mara");
        h.step(AVA, step, "cold", "Mara ignored your greeting", "mara");
        String benAfterAvaTicked = PipelineFlowTest.render(h, BEN, "mara");
        String ava = PipelineFlowTest.render(h, AVA, "mara");

        // Ava ticks about herself too, then Ben ticks and renders (strict tick-then-render order).
        h.step(AVA, step, "cold", "Mara ignored your greeting", AVA);
        h.step(BEN, step, "cold", "Mara ignored your greeting", "mara");
        String benAfterOwnTick = PipelineFlowTest.render(h, BEN, "mara");
        // Ben looks straight at Ava: her person node is public, her memories are not.
        h.step(BEN, step, "cold", "Ava ignored your greeting", AVA);
        String benLookingAtAva = PipelineFlowTest.render(h, BEN, AVA);

        for (String secret : NOT_FOR_BEN) {
            assertThat(benAfterAvaTicked).as("Ben's prompt, assembled after Ava ticked").doesNotContain(secret);
            assertThat(benAfterOwnTick).as("Ben's prompt after his own tick").doesNotContain(secret);
            assertThat(benLookingAtAva).as("Ben's prompt when Ava is his subject").doesNotContain(secret);
        }

        // Ava still has her own mind, and nobody is told ownerless content.
        assertThat(ava).contains(AVA_GOAL).contains(AVA_MEMORY);
        assertThat(ava).doesNotContain(OWNERLESS_GOAL).doesNotContain(OWNERLESS_MEMORY).doesNotContain(OWNERLESS_NODE);
        // What the host marked public reaches both.
        assertThat(ava).contains(PUBLIC_GOAL).contains(PUBLIC_MEMORY);
        // (Ben's first prompt: a goal is surfaced once, then rests for a while.)
        assertThat(benAfterAvaTicked).contains(PUBLIC_GOAL).contains(PUBLIC_MEMORY);
    }

    private static void seed(FlowHost h) {
        var publicMarker = Map.of("visibility", "public");
        PrincipalId ava = PrincipalId.agent(AVA);

        // The cast, as the host shares it: one public person node per character.
        String people = h.mindMap.createSubgraph(new SubgraphInput("people", SubgraphTypes.PERSON, null), TENANT);
        String mara = h.mindMap.addNode(NodeInput.of("mara", people).withProperties(publicMarker), TENANT);
        h.mindMap.addNode(NodeInput.of(AVA, people).withProperties(publicMarker), TENANT);
        h.mindMap.addNode(NodeInput.of(BEN, people).withProperties(publicMarker), TENANT);

        // Goals: all agents' goals live in the tenant's one goal subgraph.
        String goals = h.mindMap.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), TENANT);
        h.mindMap.addNode(NodeInput.of(AVA_GOAL, goals).withPrincipalId(ava)
                .withProperties(Map.of("status", "active", "priority", "0.9", "agent-id", AVA)), TENANT);
        h.mindMap.addNode(NodeInput.of(OWNERLESS_GOAL, goals)
                .withProperties(Map.of("status", "active", "priority", "0.9")), TENANT);
        h.mindMap.addNode(NodeInput.of(PUBLIC_GOAL, goals)
                .withProperties(Map.of("status", "active", "priority", "0.9", "visibility", "public")), TENANT);

        // Ava's private nodes, written the way the pipeline's own writers do: agent-id, no principal.
        String avaMind = h.mindMap.createSubgraph(new SubgraphInput("cognitive-" + AVA, SubgraphTypes.COGNITIVE, null), TENANT);
        String n1 = h.mindMap.addNode(NodeInput.of(AVA_NODE, avaMind).withProperties(Map.of("agent-id", AVA)), TENANT);
        String n2 = h.mindMap.addNode(NodeInput.of(AVA_NODE_2, avaMind).withProperties(Map.of("agent-id", AVA)), TENANT);
        h.mindMap.addEdge(EdgeInput.of(n1, n2, "relates-to"), TENANT);
        h.mindMap.addEdge(EdgeInput.of(n1, mara, "about"), TENANT);
        // A node nobody owns, linked to the shared person.
        String stray = h.mindMap.addNode(NodeInput.of(OWNERLESS_NODE, avaMind), TENANT);
        h.mindMap.addEdge(EdgeInput.of(stray, mara, "about"), TENANT);

        // Memories about Mara: Ava's own, one with no owner, one the host marked public.
        Subject maraSubject = Subject.of("person", "mara");
        h.memory.store(MemoryInput.ownedBy(maraSubject, ExperienceEvents.DOMAIN, TENANT, AVA_MEMORY, ava));
        h.memory.store(MemoryInput.of(maraSubject, ExperienceEvents.DOMAIN, TENANT, OWNERLESS_MEMORY));
        h.memory.store(MemoryInput.of(maraSubject, ExperienceEvents.DOMAIN, TENANT, PUBLIC_MEMORY)
                .withAttribute("visibility", "public"));
        // Ava's backstory, stored under her own subject and owned by her (what the importers now write).
        h.memory.store(MemoryInput.ownedBy(Subject.of("agent", AVA), ExperienceEvents.DOMAIN, TENANT, AVA_IMPORTED, ava));
        h.memory.store(MemoryInput.ownedBy(Subject.of("agent", AVA), new MemoryDomain("relationship"), TENANT,
                AVA_IMPORTED + " (relationship)", ava));
    }
}
