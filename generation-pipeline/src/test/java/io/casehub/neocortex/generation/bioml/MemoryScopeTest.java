package io.casehub.neocortex.generation.bioml;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MemoryScopeTest {

    @Test
    void emptyScope() {
        var scope = MemoryScope.empty();
        assertNull(scope.period());
        assertTrue(scope.relatedEntities().isEmpty());
        assertTrue(scope.mentionedEntities().isEmpty());
        assertNull(scope.developmentalPeriod());
    }

    @Test
    void withPeriodMerges() {
        var scope = MemoryScope.empty().withPeriod("1832-02");
        assertEquals("1832-02", scope.period());
        assertTrue(scope.relatedEntities().isEmpty());
    }

    @Test
    void withEntitiesMerges() {
        var scope = MemoryScope.empty()
                .withEntities(List.of("Darwin[person]"), List.of("Darwin[person]", "Bahia[place]"));
        assertEquals(List.of("Darwin[person]"), scope.relatedEntities());
        assertEquals(List.of("Darwin[person]", "Bahia[place]"), scope.mentionedEntities());
    }

    @Test
    void withDevelopmentalPeriodMerges() {
        var scope = MemoryScope.empty().withDevelopmentalPeriod("early_adulthood (18-30)");
        assertEquals("early_adulthood (18-30)", scope.developmentalPeriod());
    }

    @Test
    void defensiveCopy() {
        var related = new java.util.ArrayList<>(List.of("A"));
        var scope = new MemoryScope("1832", related, List.of("A"), null);
        related.add("B");
        assertEquals(1, scope.relatedEntities().size());
    }
}
