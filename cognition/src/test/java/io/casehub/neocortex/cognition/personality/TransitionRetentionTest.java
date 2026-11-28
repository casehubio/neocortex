package io.casehub.neocortex.cognition.personality;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.platform.api.path.Path;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Disposition transition audit records: one per transition, the newest few kept per agent. */
class TransitionRetentionTest {

    private static final MemoryDomain DOMAIN = new MemoryDomain("disposition-transition");

    private static void transition(InMemoryCbrRecordStore store, String agent, int i) {
        var record = new CbrFeatureRecord("disposition-transition:" + agent + i, "transition-recorded", null, null,
                                          Map.of(DispositionEvolutionPhase.RECORDED_AT, FeatureValue.number(1000.0 * i)),
                                          null, agent);
        store.store(record, "disposition-transition", agent, DOMAIN, "t", agent + "-intent-" + i, Path.root());
    }

    @Test
    void keepsTheNewestTransitionsPerAgent() {
        var store = new InMemoryCbrRecordStore();
        for (int i = 0; i < 8; i++) {transition(store, "alice", i);}
        transition(store, "bob", 0);

        int erased = DispositionEvolutionPhase.retireTransitions(store, "t", "alice", 5);

        assertThat(erased).isEqualTo(3);
        var left = store.retrieveSimilar(CbrQuery.of("t", DOMAIN, Path.root(), "disposition-transition", Map.of(), 100)
                                                 .withMinSimilarity(0.0), CbrRecord.class);
        assertThat(left).extracting(m -> m.caseId())
                        .containsExactlyInAnyOrder("alice-intent-3", "alice-intent-4", "alice-intent-5",
                                                   "alice-intent-6", "alice-intent-7", "bob-intent-0");
    }
}
