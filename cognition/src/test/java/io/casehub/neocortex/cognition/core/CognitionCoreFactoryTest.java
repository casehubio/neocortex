package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodSignal;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryInput;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Builds a core through the factory, the path production uses, with only a mood orchestrator
 * and a memory store available.
 */
class CognitionCoreFactoryTest {

    @SuppressWarnings("unchecked")
    private static Instance<Object> none() {
        Instance<Object> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(false);
        when(instance.stream()).thenAnswer(inv -> Stream.empty());
        return instance;
    }

    @SuppressWarnings("unchecked")
    private static Instance<Object> of(Object value) {
        Instance<Object> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(true);
        when(instance.get()).thenReturn(value);
        return instance;
    }

    private static CognitionCoreFactory factoryWith(MoodOrchestrator mood, CaseMemoryStore store) throws Exception {
        var factory = new CognitionCoreFactory();
        for (Field field : CognitionCoreFactory.class.getDeclaredFields()) {
            if (field.getType() != Instance.class) {continue;}
            field.setAccessible(true);
            String type = field.getGenericType().getTypeName();
            if (type.contains("MoodOrchestrator")) {
                field.set(factory, of(mood));
            } else if (type.contains("CaseMemoryStore")) {
                field.set(factory, of(store));
            } else {
                field.set(factory, none());
            }
        }
        return factory;
    }

    @Test
    void aFactoryBuiltCoreEvictsIdleStateAndRecordsMoodHistory() throws Exception {
        var mood = new MoodOrchestrator(MoodConfig.defaults());
        var store = mock(CaseMemoryStore.class);
        var core = factoryWith(mood, store).create(CognitionConfig.none().with("mood", true));

        assertThat(core.capabilityManifest())
                .filteredOn(s -> s.name().equals("cache-eviction"))
                .singleElement().satisfies(s -> assertThat(s.wired()).isTrue());

        mood.record(new MoodSignal.DirectShift(-0.3, 0.2, 0.0, "test"), "alice", "tenant");
        core.tick("alice", "tenant", null, (a, t) -> Set.of(), null, null, null);

        var stored = ArgumentCaptor.forClass(MemoryInput.class);
        verify(store, atLeastOnce()).store(stored.capture());
        assertThat(stored.getValue().domain().toString()).contains("mood");
    }
}
