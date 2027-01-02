package io.casehub.neocortex.generation.bioml;

import io.casehub.neocortex.generation.bioml.provenance.AtomAddress;
import io.casehub.neocortex.generation.bioml.provenance.ProvenanceIndex;
import io.casehub.neocortex.generation.bioml.provenance.ProvenanceSerializer;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class BiomlCompilerProvenanceTest {

    private static final String TENANT = "test-tenant";
    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "test"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    private MindMapStore mindMap;
    private CaseMemoryStore memory;

    @BeforeEach
    void setUp() {
        mindMap = new InMemoryMindMapStore();
        memory = new InMemoryMemoryStore(PRINCIPAL);
    }

    @Test
    void compileResultCarriesProvenanceIndex() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);

        assertNotNull(result.provenanceIndex());
        assertFalse(result.provenanceIndex().isEmpty());
    }

    @Test
    void compileEventRecordsMemoryTextProvenance() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);
        var index = result.provenanceIndex();

        var textEntries = index.entries().stream()
                .filter(e -> e.atom().kind() == AtomAddress.Kind.MEMORY_TEXT)
                .toList();
        assertFalse(textEntries.isEmpty(), "Should record text provenance for event memory");

        var eventTexts = textEntries.stream()
                .filter(e -> "event".equals(e.source().blockType()))
                .toList();
        assertFalse(eventTexts.isEmpty(), "Should have event-sourced text provenance");
        assertTrue(eventTexts.stream().anyMatch(e -> "compileEvent.observation".equals(e.derivationRule())),
                "Should have observation provenance for event");
    }

    @Test
    void applyScopeRecordsAttributeProvenance() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);
        var index = result.provenanceIndex();

        var attrEntries = index.entries().stream()
                .filter(e -> e.atom().kind() == AtomAddress.Kind.MEMORY_ATTR)
                .toList();

        var eventTypeEntry = attrEntries.stream()
                .filter(e -> "event-type".equals(e.atom().field()))
                .findFirst();
        assertTrue(eventTypeEntry.isPresent(), "Should record event-type provenance");
        assertEquals("applyScope.eventType", eventTypeEntry.get().derivationRule());
    }

    @Test
    void storePsychMemoriesRecordsPerTypeProvenance() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);
        var index = result.provenanceIndex();

        var psychEntries = index.entries().stream()
                .filter(e -> e.derivationRule().startsWith("storePsych"))
                .toList();
        assertTrue(psychEntries.size() >= 2, "felt + patterns should each produce provenance");
    }

    @Test
    void everyStoredMemoryHasTextProvenance() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);
        var index = result.provenanceIndex();

        var textIds = index.entries().stream()
                .filter(e -> e.atom().kind() == AtomAddress.Kind.MEMORY_TEXT)
                .map(e -> e.atom().id())
                .distinct()
                .count();
        assertEquals(result.memories(), textIds,
                "Every stored memory should have text provenance");
    }

    @Test
    void bidirectionalLookupWorksEndToEnd() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);
        var index = result.provenanceIndex();

        var slaveryEntries = index.forSource("slavery-argument");
        assertFalse(slaveryEntries.isEmpty(), "slavery-argument event should produce atoms");

        var firstMemId = slaveryEntries.stream()
                .filter(e -> e.atom().kind() == AtomAddress.Kind.MEMORY_TEXT)
                .findFirst()
                .map(e -> e.atom().id())
                .orElseThrow();

        var reverseEntries = index.forAtom(firstMemId);
        assertFalse(reverseEntries.isEmpty());
        assertTrue(reverseEntries.stream().anyMatch(
                e -> "slavery-argument".equals(e.source().blockId())));
    }

    @Test
    void comprehensiveProvenanceWithSerializationRoundTrip() throws Exception {
        var doc = BiomlParser.parse(loadFixture());
        var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);
        var index = result.provenanceIndex();

        var textIds = index.entries().stream()
                .filter(e -> e.atom().kind() == AtomAddress.Kind.MEMORY_TEXT)
                .map(e -> e.atom().id())
                .collect(Collectors.toSet());
        assertEquals(result.memories(), textIds.size(),
                "Every stored memory should have exactly one text provenance entry");

        var blockIds = collectBlockIds(doc);
        for (var entry : index.entries()) {
            assertTrue(blockIds.contains(entry.source().blockId()),
                    "Provenance references unknown block: " + entry.source().blockId());
        }

        String json = ProvenanceSerializer.serialize(index);
        var restored = ProvenanceSerializer.deserialize(json);
        assertEquals(index.size(), restored.size());
        for (int i = 0; i < index.size(); i++) {
            assertEquals(index.entries().get(i).atom(), restored.entries().get(i).atom());
            assertEquals(index.entries().get(i).source(), restored.entries().get(i).source());
            assertEquals(index.entries().get(i).derivationRule(), restored.entries().get(i).derivationRule());
        }
    }

    private static Set<String> collectBlockIds(BiomlDocument doc) {
        var ids = new HashSet<String>();
        for (var entity : doc.entities()) {
            ids.add(entity.id());
            for (var period : entity.periods()) {
                addPeriodIds(period, ids);
            }
            for (var rel : entity.relationships()) {
                ids.add(rel.target());
                ids.add(rel.type());
                ids.add(rel.type() + ":" + rel.target());
            }
        }
        for (var period : doc.periods()) {
            addPeriodIds(period, ids);
        }
        for (var cognitive : doc.cognitiveEntries()) ids.add(cognitive.id());
        for (var theme : doc.themes()) ids.add(theme.id());
        for (var tension : doc.ambivalentTensions()) ids.add(tension.id());
        return ids;
    }

    private static void addPeriodIds(BiomlBlock.Period period, Set<String> ids) {
        ids.add(period.id());
        for (var event : period.events()) ids.add(event.id());
        for (var rel : period.relationships()) {
            ids.add(rel.target());
            ids.add(rel.type());
            ids.add(rel.type() + ":" + rel.target());
        }
        for (var sub : period.subPeriods()) addPeriodIds(sub, ids);
    }

    private static String loadFixture() throws Exception {
        return Files.readString(
                Path.of("src/test/resources/bioml/sulivan-minimal.bioml"));
    }
}
