package io.casehub.neocortex.generation.bioml.provenance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProvenanceIndexTest {

    @Test
    void recordAndRetrieve() {
        var index = new ProvenanceIndex();
        var atom = new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-1", null);
        var source = new SourceLocation("event", "bahia-landing", "description");
        index.record(atom, source, "compileEvent.observation");

        assertEquals(1, index.entries().size());
        var entry = index.entries().getFirst();
        assertEquals(atom, entry.atom());
        assertEquals(source, entry.source());
        assertEquals("compileEvent.observation", entry.derivationRule());
    }

    @Test
    void lookupByAtomId() {
        var index = new ProvenanceIndex();
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-1", null),
                new SourceLocation("event", "bahia-landing", "description"),
                "compileEvent.observation");
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_ATTR, "mem-1", "event-type"),
                new SourceLocation("event", "bahia-landing", null),
                "applyScope.eventType");

        var results = index.forAtom("mem-1");
        assertEquals(2, results.size());
    }

    @Test
    void lookupBySourceBlockId() {
        var index = new ProvenanceIndex();
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-1", null),
                new SourceLocation("event", "bahia-landing", "description"),
                "compileEvent.observation");
        index.record(
                new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-2", null),
                new SourceLocation("cognitive", "geology-goal", "content"),
                "compileCognitive");

        var results = index.forSource("bahia-landing");
        assertEquals(1, results.size());
        assertEquals("mem-1", results.getFirst().atom().id());
    }

    @Test
    void emptyIndexReturnsEmptyLists() {
        var index = new ProvenanceIndex();
        assertTrue(index.isEmpty());
        assertEquals(0, index.size());
        assertTrue(index.entries().isEmpty());
        assertTrue(index.forAtom("nonexistent").isEmpty());
        assertTrue(index.forSource("nonexistent").isEmpty());
    }

    @Test
    void multipleAtomsFromSameSource() {
        var index = new ProvenanceIndex();
        index.record(new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, "mem-1", null),
                new SourceLocation("event", "bahia-landing", "description"),
                "compileEvent.text");
        index.record(new AtomAddress(AtomAddress.Kind.MEMORY_ATTR, "mem-1", "event-type"),
                new SourceLocation("event", "bahia-landing", null),
                "applyScope.eventType");
        index.record(new AtomAddress(AtomAddress.Kind.MEMORY_ATTR, "mem-1", "period"),
                new SourceLocation("event", "bahia-landing", "when"),
                "applyScope.period");

        assertEquals(3, index.forSource("bahia-landing").size());
        assertEquals(3, index.forAtom("mem-1").size());
        assertFalse(index.isEmpty());
        assertEquals(3, index.size());
    }
}
