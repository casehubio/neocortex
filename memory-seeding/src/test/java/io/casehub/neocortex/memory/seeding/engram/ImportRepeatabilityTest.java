package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.mood.MoodAttributeKeys;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Two imports of one engram give the same stored values: nothing an import writes depends on the wall clock
 * or on a hash map's iteration order.
 */
class ImportRepeatabilityTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void theMoodBaselineIsStampedWithTheInstantTheImportWasGiven() throws Exception {
        var memories = MAPPER.readTree("""
                [{"text": "a good day", "pad": {"pleasure": 0.4, "arousal": 0.2, "dominance": 0.0}}]""");
        var store = mock(CaseMemoryStore.class);
        var importedAt = Instant.parse("2001-02-03T04:05:06Z");

        MoodBaselinePhase.execute(memories, store, "t1", "agent-1", importedAt);

        var stored = ArgumentCaptor.forClass(MemoryInput.class);
        verify(store).store(stored.capture());
        assertThat(stored.getValue().attributes()).containsEntry(MoodAttributeKeys.TIMESTAMP, importedAt.toString());
    }

    @Test
    void mentionedEntitiesAreListedLongestFirstThenByName() throws Exception {
        var memories = MAPPER.readTree("""
                [{"text": "Bertram met Fred, Emma, Dora, Carl, Bert and Anna at the fair"}]""");
        var ctx = new ImportContext();
        for (var name : new String[]{"emma", "carl", "fred", "bertram", "anna", "dora", "bert"}) {
            ctx.putNodeId(name, "node-" + name);
        }
        var store = mock(CaseMemoryStore.class);

        MemoryImportPhase.execute(memories, store, "t1", ctx, Subject.of("agent", "agent-1"),
                io.casehub.platform.api.identity.PrincipalId.agent("agent-1"));

        var stored = ArgumentCaptor.forClass(MemoryInput.class);
        verify(store).store(stored.capture());
        assertThat(stored.getValue().attributes())
                .containsEntry(ExperienceAttributeKeys.MENTIONED_ENTITIES, "bertram,anna,bert,carl,dora,emma,fred");
    }
}
