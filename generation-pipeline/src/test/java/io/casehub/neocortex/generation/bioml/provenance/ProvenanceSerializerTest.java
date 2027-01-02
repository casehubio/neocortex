package io.casehub.neocortex.generation.bioml.provenance;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProvenanceSerializerTest {

    @Test
    void serializeProducesValidJson() throws Exception {
        var index = indexWithEntries();
        String json = ProvenanceSerializer.serialize(index);

        var mapper = new ObjectMapper();
        var root = mapper.readTree(json);
        assertEquals("provenance-v1", root.get("format").asText());
        assertTrue(root.get("entries").isArray());
        assertTrue(root.get("sourceIndex").isObject());
    }

    @Test
    void entriesContainCorrectStructure() throws Exception {
        var index = indexWithEntries();
        String json = ProvenanceSerializer.serialize(index);

        var root = new ObjectMapper().readTree(json);
        var first = root.get("entries").get(0);
        assertEquals("MEMORY_TEXT", first.get("atom").get("kind").asText());
        assertEquals("mem-1", first.get("atom").get("id").asText());
        assertEquals("event", first.get("source").get("blockType").asText());
        assertEquals("bahia-landing", first.get("source").get("blockId").asText());
        assertEquals("compileEvent.observation", first.get("derivationRule").asText());
    }

    @Test
    void sourceIndexContainsBidirectionalMapping() throws Exception {
        var index = indexWithEntries();
        String json = ProvenanceSerializer.serialize(index);

        var root = new ObjectMapper().readTree(json);
        var sourceIndex = root.get("sourceIndex");
        assertTrue(sourceIndex.has("bahia-landing"));
        var ids = sourceIndex.get("bahia-landing");
        assertTrue(ids.isArray());
        assertEquals("mem-1", ids.get(0).asText());
    }

    @Test
    void roundTripPreservesEntries() {
        var index = indexWithEntries();
        String json = ProvenanceSerializer.serialize(index);
        var restored = ProvenanceSerializer.deserialize(json);

        assertEquals(index.size(), restored.size());
        assertEquals(index.entries().getFirst().atom(), restored.entries().getFirst().atom());
        assertEquals(index.entries().getFirst().source(), restored.entries().getFirst().source());
        assertEquals(index.entries().getFirst().derivationRule(),
                restored.entries().getFirst().derivationRule());
    }

    @Test
    void emptyIndexSerializesToValidJson() {
        String json = ProvenanceSerializer.serialize(new ProvenanceIndex());
        var restored = ProvenanceSerializer.deserialize(json);
        assertTrue(restored.isEmpty());
    }

    @Test
    void nullFieldsOmittedInJson() throws Exception {
        var index = new ProvenanceIndex();
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-1", null),
                new SourceLocation("event", "bahia-landing", null),
                "rule");
        String json = ProvenanceSerializer.serialize(index);
        var root = new ObjectMapper().readTree(json);
        var atom = root.get("entries").get(0).get("atom");
        assertFalse(atom.has("field"));
    }

    private ProvenanceIndex indexWithEntries() {
        var index = new ProvenanceIndex();
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-1", null),
                new SourceLocation("event", "bahia-landing", "description"),
                "compileEvent.observation");
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_ATTR, "mem-1", "event-type"),
                new SourceLocation("event", "bahia-landing", null),
                "applyScope.eventType");
        return index;
    }
}
