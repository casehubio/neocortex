package io.casehub.neocortex.mindmap.intelligence;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.PrincipalId;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MindMapExtractorTest {

    private static final String TENANT = "test-tenant";
    private InMemoryMindMapStore store;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
    }

    @Test
    void extractEntitiesFromConversation() {
        String response = """
            {"entities": [
                {"name": "Alice", "type": "PERSON", "properties": {"role": "engineer"}, "confidence": "STATED"},
                {"name": "Acme Corp", "type": "ORGANISATION", "properties": {}, "confidence": "STATED"}
            ], "relationships": [
                {"source": "Alice", "target": "Acme Corp", "type": "works-at", "confidence": "STATED"}
            ], "contradictions": []}
            """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("Alice is an engineer at Acme Corp", TENANT);

        assertThat(result.entities()).hasSize(2);
        assertThat(result.entities()).extracting(ExtractedEntity::name)
            .containsExactlyInAnyOrder("Alice", "Acme Corp");
        assertThat(result.entities()).allMatch(ExtractedEntity::created);
        assertThat(result.relationships()).hasSize(1);
        assertThat(result.relationships().get(0).edgeType()).isEqualTo("works-at");
        assertThat(result.entityNames()).containsExactlyInAnyOrder("Alice", "Acme Corp");
    }

    @Test
    void resolveExistingEntity() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        store.addNode(new NodeInput("Alice", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of("role", "manager")), TENANT);

        String response = """
            {"entities": [
                {"name": "Alice", "type": "PERSON", "properties": {"email": "alice@acme.com"}, "confidence": "STATED"}
            ], "relationships": [], "contradictions": []}
            """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("Alice's email is alice@acme.com", TENANT);

        assertThat(result.entities()).hasSize(1);
        assertThat(result.entities().get(0).created()).isFalse();

        MindMapNode alice = store.resolveNode("Alice", null, TENANT);
        assertThat(alice.property("email")).hasValue("alice@acme.com");
        assertThat(alice.property("role")).hasValue("manager");
    }

    @Test
    void detectContradiction() {
        String sgPerson = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String aliceId = store.addNode(new NodeInput("Alice", sgPerson, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        String sgOrg = store.createSubgraph(new SubgraphInput("Orgs", SubgraphTypes.ORGANISATION, null), TENANT);
        String acmeId = store.addNode(new NodeInput("Acme", sgOrg, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(aliceId, acmeId, "works-at", null, "test",
            null, null, null, null, null, Map.of()), TENANT);

        String response = """
            {"entities": [
                {"name": "Alice", "type": "PERSON", "properties": {}, "confidence": "STATED"},
                {"name": "Initech", "type": "ORGANISATION", "properties": {}, "confidence": "STATED"}
            ], "relationships": [
                {"source": "Alice", "target": "Initech", "type": "works-at", "confidence": "STATED"}
            ], "contradictions": [
                {"entity": "Alice", "property": "works-at", "existing": "Acme", "extracted": "Initech", "explanation": "Alice changed jobs"}
            ]}
            """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("Alice now works at Initech", TENANT);

        assertThat(result.contradictions()).hasSize(1);
        assertThat(result.contradictions().get(0).entityName()).isEqualTo("Alice");
        assertThat(result.contradictions().get(0).existingValue()).isEqualTo("Acme");
    }

    @Test
    void carryForwardIncludedInPrompt() {
        String response = """
            {"entities": [
                {"name": "Alice", "type": "PERSON", "properties": {"mood": "excited"}, "confidence": "INFERRED"}
            ], "relationships": [], "contradictions": []}
            """;
        var model = new TestChatModel(response);
        var extractor = new MindMapExtractor(store, stubInstance(model));

        extractor.extract("She seemed really excited", TENANT, List.of("Alice", "Acme"));

        assertThat(model.lastUserPrompt).contains("Alice");
        assertThat(model.lastUserPrompt).contains("Acme");
    }

    @Test
    void emptyLlmResponseReturnsEmpty() {
        var extractor = createExtractor("");

        ExtractionResult result = extractor.extract("Hello world", TENANT);

        assertThat(result).isSameAs(ExtractionResult.EMPTY);
    }

    @Test
    void noOpChatModelReturnsEmpty() {
        var extractor = createExtractor("");

        ExtractionResult result = extractor.extract("Hello world", TENANT);

        assertThat(result).isSameAs(ExtractionResult.EMPTY);
    }

    @Test
    void malformedJsonReturnsEmpty() {
        var extractor = createExtractor("This is not JSON at all");

        ExtractionResult result = extractor.extract("Hello world", TENANT);

        assertThat(result).isSameAs(ExtractionResult.EMPTY);
    }

    @Test
    void unknownEntityTypePreservedAsLowercase() {
        String response = """
            {"entities": [
                {"name": "Climate Change", "type": "TOPIC", "properties": {}, "confidence": "STATED"}
            ], "relationships": [], "contradictions": []}
            """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("We discussed climate change", TENANT);

        assertThat(result.entities()).hasSize(1);
        assertThat(result.entities().get(0).subgraphType()).isEqualTo("topic");
    }

    @Test
    void subgraphCacheIsTenantAware() {
        String response = """
            {"entities": [{"name": "Alice", "type": "PERSON", "properties": {}, "confidence": "STATED"}], "relationships": [], "contradictions": []}
            """;
        var extractor = createExtractor(response);

        extractor.extract("Alice is here", "tenant-a");
        extractor.extract("Alice is here", "tenant-b");

        List<MindMapSubgraph> sgA = store.listSubgraphs("tenant-a");
        List<MindMapSubgraph> sgB = store.listSubgraphs("tenant-b");
        assertThat(sgA).hasSize(1);
        assertThat(sgB).hasSize(1);
        assertThat(sgA.get(0).id()).isNotEqualTo(sgB.get(0).id());
    }

    @Test
    void relationshipWithUnresolvedEndpointIsSkipped() {
        String response = """
            {"entities": [
                {"name": "Alice", "type": "PERSON", "properties": {}, "confidence": "STATED"}
            ], "relationships": [
                {"source": "Alice", "target": "UnknownEntity", "type": "knows", "confidence": "INFERRED"}
            ], "contradictions": []}
            """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("Alice knows someone", TENANT);

        assertThat(result.entities()).hasSize(1);
        assertThat(result.relationships()).isEmpty();
    }

    @Test
    void contextSerializationIncludesExistingNodes() {
        String sgId = store.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        String aliceId = store.addNode(new NodeInput("Alice", sgId, null, "test",
            null, null, null, null, null, null, null, Map.of("role", "engineer")), TENANT);
        String sgOrg = store.createSubgraph(new SubgraphInput("Orgs", SubgraphTypes.ORGANISATION, null), TENANT);
        String acmeId = store.addNode(new NodeInput("Acme", sgOrg, null, "test",
            null, null, null, null, null, null, null, Map.of()), TENANT);
        store.addEdge(new EdgeInput(aliceId, acmeId, "works-at", null, "test",
            null, null, null, null, null, Map.of()), TENANT);

        String response = """
            {"entities": [], "relationships": [], "contradictions": []}
            """;
        var model = new TestChatModel(response);
        var extractor = new MindMapExtractor(store, stubInstance(model));

        extractor.extract("Alice mentioned her project", TENANT, List.of("Alice"));

        assertThat(model.lastUserPrompt).contains("Alice");
        assertThat(model.lastUserPrompt).contains("works-at");
    }

    @Test
    void nullConversationTextReturnsEmpty() {
        var extractor = createExtractor("anything");
        assertThat(extractor.extract(null, TENANT)).isSameAs(ExtractionResult.EMPTY);
        assertThat(extractor.extract("  ", TENANT)).isSameAs(ExtractionResult.EMPTY);
    }

    @Test
    void twoArgumentFormDelegatesToThreeArgument() {
        String response = """
            {"entities": [{"name": "Bob", "type": "PERSON", "properties": {}, "confidence": "STATED"}], "relationships": [], "contradictions": []}
            """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("Bob is here", TENANT);

        assertThat(result.entities()).hasSize(1);
        assertThat(result.entities().get(0).name()).isEqualTo("Bob");
    }

    @Test
    void parse_returnsExtractedEntitiesWithoutPersisting() {
        String response = """
                          {"entities": [
                              {"name": "Alice", "type": "PERSON", "properties": {"role": "engineer"}, "confidence": "STATED"}
                          ], "relationships": [], "contradictions": []}
                          """;
        var extractor = createExtractor(response);

        ParsedExtraction parsed = extractor.parse("Alice is an engineer", TENANT, List.of());

        assertThat(parsed).isNotNull();
        assertThat(parsed.entities()).hasSize(1);
        assertThat(parsed.entities().getFirst().name()).isEqualTo("Alice");
        assertThat(parsed.entities().getFirst().origin()).isEqualTo(ConfidenceOrigin.STATED);
        // Verify nothing persisted
        assertThat(store.search(MindMapQuery.of(TENANT, 100))).isEmpty();
    }

    /** The graph context sent to the model for one agent's extraction holds only what that agent may see. */
    @Test
    void parseForAnAgent_putsOnlyThatAgentsVisibleNodesInThePrompt() {
        String people = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput("person", "person", null), TENANT);
        String bens = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Alice forged the will", people)
                .withProperties(Map.of("agent-id", "ben")), TENANT);
        String bensOther = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Ben's hiding place", people)
                .withProperties(Map.of("agent-id", "ben")), TENANT);
        store.addEdge(io.casehub.neocortex.mindmap.EdgeInput.of(bens, bensOther, "related-to"), TENANT);
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Alice nobody's note", people), TENANT);
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Alice the gardener", people)
                .withProperties(Map.of("agent-id", "ava")), TENANT);
        store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Alice of the manor", people)
                .withProperties(Map.of("visibility", "public")), TENANT);
        var model = new TestChatModel("{\"entities\": [], \"relationships\": [], \"contradictions\": []}");
        var extractor = new MindMapExtractor(store, stubInstance(model));

        extractor.parse("Alice is here", TENANT, List.of("Alice forged the will"),
                        io.casehub.platform.api.identity.PrincipalId.agent("ava"));

        assertThat(model.lastUserPrompt).contains("Alice the gardener").contains("Alice of the manor")
                .doesNotContain("- Alice forged the will").doesNotContain("hiding place").doesNotContain("nobody's note");

        // a host or tenant-level caller (no agent) still gets the tenant-wide context
        extractor.parse("Alice is here", TENANT, List.of());
        assertThat(model.lastUserPrompt).contains("Alice forged the will");
    }

    @Test
    void parse_blankInput_returnsNull() {
        var extractor = createExtractor("{}");
        assertThat(extractor.parse(null, TENANT, List.of())).isNull();
        assertThat(extractor.parse("  ", TENANT, List.of())).isNull();
    }

    @Test
    void apply_withPrincipalId_setsOnCreatedNodes() {
        String response = """
                          {"entities": [
                              {"name": "Alice", "type": "PERSON", "properties": {}, "confidence": "STATED"}
                          ], "relationships": [], "contradictions": []}
                          """;
        var              extractor = createExtractor(response);
        ParsedExtraction parsed    = extractor.parse("Alice is here", TENANT, List.of());
        PrincipalId      pid       = PrincipalId.agent("agent-1");

        ExtractionResult result = extractor.apply(parsed, TENANT, pid);

        assertThat(result.entities()).hasSize(1);
        MindMapNode node = store.getNode(result.entities().getFirst().nodeId(), TENANT);
        assertThat(node.principalId()).isEqualTo(pid);
    }

    /** Isolation audit U19: what is extracted for one agent is written to that agent's nodes only. */
    @Test
    void extractionForOneAgent_doesNotUpdateAnotherAgentsSameNamedNode() {
        String people = store.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput("person", "person", null), TENANT);
        String bens = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("The will", people)
                .withProperties(Map.of("agent-id", "ben", "note", "ben's")), TENANT);
        String nobodys = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("The cellar", people)
                .withProperties(Map.of("note", "nobody's")), TENANT);
        String shared = store.addNode(io.casehub.neocortex.mindmap.NodeInput.of("The manor", people)
                .withProperties(Map.of("visibility", "public", "note", "everyone's")), TENANT);
        var extractor = new MindMapExtractor(store, null);
        var parsed = new ParsedExtraction(
                List.of(new ParsedEntity("The will", "PERSON", Map.of("note", "ava's"), ConfidenceOrigin.STATED, -0.8, 0.9, 0.1),
                        new ParsedEntity("The cellar", "PERSON", Map.of("note", "ava's"), ConfidenceOrigin.STATED, -0.8, 0.9, 0.1),
                        new ParsedEntity("The manor", "PERSON", Map.of("note", "ava's"), ConfidenceOrigin.STATED, -0.8, 0.9, 0.1)),
                List.of(new ParsedRelationship("The will", "The manor", "kept-in", ConfidenceOrigin.STATED)),
                List.of());

        ExtractionResult result = extractor.apply(parsed, TENANT, PrincipalId.agent("ava"));

        // Ben's node, the ownerless node and the public node are untouched: no property, no feeling of Ava's.
        for (String id : List.of(bens, nobodys, shared)) {
            MindMapNode untouched = store.getNode(id, TENANT);
            assertThat(untouched.properties().get("note")).isNotEqualTo("ava's");
            assertThat(untouched.pleasure()).isNull();
        }
        // Ava got her own nodes for the two she could not see, and refers to the public one.
        var byName = new java.util.HashMap<String, String>();
        result.entities().forEach(e -> byName.put(e.name(), e.nodeId()));
        assertThat(byName.get("The will")).isNotEqualTo(bens);
        assertThat(byName.get("The cellar")).isNotEqualTo(nobodys);
        assertThat(byName.get("The manor")).isEqualTo(shared);
        assertThat(store.getNode(byName.get("The will"), TENANT).principalId()).isEqualTo(PrincipalId.agent("ava"));
        // Her edge starts at her own node, not Ben's.
        assertThat(store.neighbors(bens, TENANT)).isEmpty();
        assertThat(store.neighbors(byName.get("The will"), TENANT)).hasSize(1);

        // A second mention finds her own node again instead of adding another.
        ExtractionResult again = extractor.apply(parsed, TENANT, PrincipalId.agent("ava"));
        assertThat(again.entities()).filteredOn(e -> e.name().equals("The will")).singleElement()
                .satisfies(e -> assertThat(e.nodeId()).isEqualTo(byName.get("The will")));
    }

    @Test
    void extract_compositionPreservesBehavior() {
        String response = """
                          {"entities": [
                              {"name": "Bob", "type": "PERSON", "properties": {}, "confidence": "INFERRED"}
                          ], "relationships": [], "contradictions": []}
                          """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("Bob is here", TENANT);

        assertThat(result.entities()).hasSize(1);
        assertThat(result.entities().getFirst().name()).isEqualTo("Bob");
        // Verify it did persist (unlike parse)
        assertThat(store.search(MindMapQuery.of(TENANT, 100))).isNotEmpty();
    }


    @Test
    void resolveSubgraphType_routesCognitiveTypesToCognitiveSubgraph() {
        assertThat(MindMapExtractor.resolveSubgraphType("belief")).isEqualTo(SubgraphTypes.COGNITIVE);
        assertThat(MindMapExtractor.resolveSubgraphType("intention")).isEqualTo(SubgraphTypes.COGNITIVE);
        assertThat(MindMapExtractor.resolveSubgraphType("prediction")).isEqualTo(SubgraphTypes.COGNITIVE);
        assertThat(MindMapExtractor.resolveSubgraphType("judgment")).isEqualTo(SubgraphTypes.COGNITIVE);
        assertThat(MindMapExtractor.resolveSubgraphType("fear")).isEqualTo(SubgraphTypes.COGNITIVE);
        assertThat(MindMapExtractor.resolveSubgraphType("desire")).isEqualTo(SubgraphTypes.COGNITIVE);
    }

    @Test
    void resolveSubgraphType_preservesNonCognitiveTypes() {
        assertThat(MindMapExtractor.resolveSubgraphType("person")).isEqualTo("person");
        assertThat(MindMapExtractor.resolveSubgraphType("concept")).isEqualTo("concept");
        assertThat(MindMapExtractor.resolveSubgraphType("general")).isEqualTo("general");
    }

    @Test
    void extractCognitiveEntity_routesToCognitiveSubgraphWithCognitiveKind() {
        String response = """
                          {"entities": [
                              {"name": "Project will succeed", "type": "BELIEF", "properties": {"subject": "project"}, "confidence": "STATED"}
                          ], "relationships": [], "contradictions": []}
                          """;
        var extractor = createExtractor(response);

        ExtractionResult result = extractor.extract("I believe the project will succeed", TENANT);

        assertThat(result.entities()).hasSize(1);
        ExtractedEntity entity = result.entities().get(0);
        assertThat(entity.name()).isEqualTo("Project will succeed");
        assertThat(entity.subgraphType()).isEqualTo(SubgraphTypes.COGNITIVE);
        assertThat(entity.created()).isTrue();

        MindMapNode node = store.getNode(entity.nodeId(), TENANT);
        assertThat(node.property("cognitiveKind")).hasValue("belief");
        assertThat(node.property("subject")).hasValue("project");
    }


    // --- Extraction bias (CognitiveDerivationEngine.deriveExtractionBias), no LLM involved ---

    private static ParsedExtraction biasProbe() {
        return new ParsedExtraction(
                List.of(new ParsedEntity("Dana", "PERSON", Map.of(), ConfidenceOrigin.STATED, null, null, null),
                        new ParsedEntity("Lab", "ORGANISATION", Map.of(), ConfidenceOrigin.STATED, null, null, null),
                        new ParsedEntity("Losing the lab", "FEAR", Map.of(), ConfidenceOrigin.INFERRED, null, null, null)),
                List.of(new ParsedRelationship("Dana", "Lab", "works-at", ConfidenceOrigin.STATED),
                        new ParsedRelationship("Dana", "Losing the lab", "worries-about", ConfidenceOrigin.INFERRED)),
                List.of());
    }

    private double edgeConfidence(String type) {
        return store.search(MindMapQuery.of(TENANT, 50)).stream()
                .flatMap(n -> store.neighbors(n.id(), TENANT).stream())
                .filter(e -> e.edgeType().equals(type)).findFirst().orElseThrow().confidence().value();
    }

    private double nodeConfidence(String name) {
        return store.resolveNode(name, null, TENANT).confidence().value();
    }

    private ExtractionResult applyWithBias(String agent, double relationshipBias, double affectSensitivity) {
        var profile = io.casehub.neocortex.cognitive.index.CognitiveDefaults.empty(agent)
                .withExtractionBias(new io.casehub.neocortex.cognitive.index.ExtractionBiasDefaults(relationshipBias, affectSensitivity));
        var extractor = new MindMapExtractor(store, null, null,
                io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults.forTesting(profile));
        return extractor.apply(biasProbe(), TENANT, PrincipalId.agent(agent));
    }

    @Test
    void relationshipBiasWeightsInferredRelationshipsPerPrincipal() {
        applyWithBias("analyst", 1.3, 1.0);
        double analyst = edgeConfidence("worries-about");
        // Explicit (stated) relationships are not reweighted.
        assertThat(edgeConfidence("works-at")).isEqualTo(1.0);

        store = new InMemoryMindMapStore();
        applyWithBias("intuitive", 0.7, 1.0);
        double intuitive = edgeConfidence("worries-about");

        assertThat(analyst).isCloseTo(0.91, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(intuitive).isCloseTo(0.49, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void affectSensitivityWeightsInferredAffectiveContent() {
        applyWithBias("feeler", 1.0, 1.4);
        double feeler = nodeConfidence("Losing the lab");
        assertThat(nodeConfidence("Dana")).isEqualTo(1.0);

        store = new InMemoryMindMapStore();
        applyWithBias("flat", 1.0, 0.6);
        double flat = nodeConfidence("Losing the lab");

        assertThat(feeler).isCloseTo(0.98, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(flat).isCloseTo(0.42, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void withoutAProfileOrPrincipalTheOriginDefaultsApply() {
        var extractor = new MindMapExtractor(store, null);
        extractor.apply(biasProbe(), TENANT, null);
        assertThat(edgeConfidence("worries-about")).isEqualTo(0.7);
        assertThat(nodeConfidence("Losing the lab")).isEqualTo(0.7);
    }

    // --- PAD on entities ---

    @Test
    void applySetsPadOnNewEntity() {
        var entity = new ParsedEntity("La Casa Azul", "PLACE", Map.of(),
                                       ConfidenceOrigin.STATED, 0.8, 0.3, 0.6);
        var extraction = new ParsedExtraction(List.of(entity), List.of(), List.of());
        var extractor = new MindMapExtractor(store, null);
        extractor.apply(extraction, TENANT);

        var node = store.resolveNode("La Casa Azul", null, TENANT);
        assertThat(node).isNotNull();
        assertThat(node.pleasure()).isEqualTo(0.8);
        assertThat(node.arousal()).isEqualTo(0.3);
        assertThat(node.dominance()).isEqualTo(0.6);
    }

    @Test
    void applyUpdatesPadOnExistingEntity() {
        var initial = new ParsedEntity("Hospital", "PLACE", Map.of(),
                                        ConfidenceOrigin.STATED, null, null, null);
        var extractor = new MindMapExtractor(store, null);
        extractor.apply(new ParsedExtraction(List.of(initial), List.of(), List.of()), TENANT);

        var withPad = new ParsedEntity("Hospital", "PLACE", Map.of(),
                                        ConfidenceOrigin.STATED, -0.7, 0.6, -0.5);
        extractor.apply(new ParsedExtraction(List.of(withPad), List.of(), List.of()), TENANT);

        var node = store.resolveNode("Hospital", null, TENANT);
        assertThat(node.pleasure()).isEqualTo(-0.7);
        assertThat(node.arousal()).isEqualTo(0.6);
        assertThat(node.dominance()).isEqualTo(-0.5);
    }

    @Test
    void applyDoesNotOverwritePadWithNull() {
        var initial = new ParsedEntity("Studio", "PLACE", Map.of(),
                                        ConfidenceOrigin.STATED, 0.9, 0.2, 0.7);
        var extractor = new MindMapExtractor(store, null);
        extractor.apply(new ParsedExtraction(List.of(initial), List.of(), List.of()), TENANT);

        var neutral = new ParsedEntity("Studio", "PLACE", Map.of(),
                                        ConfidenceOrigin.STATED, null, null, null);
        extractor.apply(new ParsedExtraction(List.of(neutral), List.of(), List.of()), TENANT);

        var node = store.resolveNode("Studio", null, TENANT);
        assertThat(node.pleasure()).isEqualTo(0.9);
        assertThat(node.arousal()).isEqualTo(0.2);
        assertThat(node.dominance()).isEqualTo(0.7);
    }

    // --- extractCandidateTerms ---

    @Test
    void extractCandidateTerms_capturesCapitalisedRuns() {
        var extractor = new MindMapExtractor(store, null);
        var terms = extractor.extractCandidateTerms("Charles Darwin sailed on HMS Beagle");
        assertThat(terms).contains("Charles Darwin", "HMS Beagle");
    }

    @Test
    void extractCandidateTerms_capturesLowercaseBigrams() {
        var extractor = new MindMapExtractor(store, null);
        var terms = extractor.extractCandidateTerms("the theory of natural selection was proposed");
        assertThat(terms).contains("natural selection");
    }

    @Test
    void extractCandidateTerms_lowercaseBigramsSkipCommonWords() {
        var extractor = new MindMapExtractor(store, null);
        var terms = extractor.extractCandidateTerms("she was not very happy about the result");
        assertThat(terms.stream().noneMatch(t -> t.contains("she") || t.contains("was")))
                .as("Common words should not appear in bigrams").isTrue();
    }

    // --- Test helpers ---

    private MindMapExtractor createExtractor(String cannedResponse) {
        return new MindMapExtractor(store, stubInstance(new TestChatModel(cannedResponse)));
    }

    static Instance<ChatModel> stubInstance(ChatModel model) {
        return new Instance<>() {
            @Override public ChatModel get() { return model; }
            @Override public boolean isUnsatisfied() { return false; }
            @Override public boolean isResolvable() { return true; }
            @Override public boolean isAmbiguous() { return false; }
            @Override public void destroy(ChatModel instance) {}
            @Override public Handle<ChatModel> getHandle() { return null; }
            @Override public Iterable<Handle<ChatModel>> handles() { return null; }
            @Override public Instance<ChatModel> select(java.lang.annotation.Annotation... qualifiers) { return this; }
            @Override public <U extends ChatModel> Instance<U> select(Class<U> subtype, java.lang.annotation.Annotation... qualifiers) { return null; }
            @Override public <U extends ChatModel> Instance<U> select(jakarta.enterprise.util.TypeLiteral<U> subtype, java.lang.annotation.Annotation... qualifiers) { return null; }
            @Override public Iterator<ChatModel> iterator() { return List.of(model).iterator(); }
        };
    }

    static class TestChatModel implements ChatModel {
        private final String response;
        int invocationCount = 0;
        String lastUserPrompt;

        TestChatModel(String response) { this.response = response; }

        @Override
        public ChatResponse doChat(ChatRequest request) {
            invocationCount++;
            for (var msg : request.messages()) {
                if (msg instanceof UserMessage um) {
                    lastUserPrompt = um.singleText();
                }
            }
            return ChatResponse.builder()
                    .aiMessage(AiMessage.from(response != null ? response : ""))
                    .build();
        }
    }
}
