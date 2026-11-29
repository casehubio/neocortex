package io.casehub.neocortex.memory.cbr.inmem;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrFeatureRecord;
import io.casehub.neocortex.memory.cbr.CbrOutcome;
import io.casehub.neocortex.memory.cbr.CbrStoreSnapshot;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.platform.api.path.Path;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryCbrRecordStoreSnapshotTest {

    static final Instant START = Instant.parse("2026-01-05T08:00:00Z");
    static final MemoryDomain DOMAIN = new MemoryDomain("strategy");

    static void populate(InMemoryCbrRecordStore s, SimulatedClock clock) {
        var record = new CbrFeatureRecord("p", "s", "o", Confidence.stated(0.5, START),
                                          Map.of("k", FeatureValue.string("v")), null, null);
        s.store(record, "type-a", "ava", DOMAIN, "t1", "case-1", Path.root());
        clock.advance(Duration.ofMinutes(1));
        s.store(record, "type-a", "ava", DOMAIN, "t1", "case-2", Path.root());
        s.store(record, "type-a", "ava", DOMAIN, "t2", "case-3", Path.root());
        clock.advance(Duration.ofMinutes(1));
        s.recordOutcome("case-1", CbrOutcome.of(1.0, "good", clock.instant()), "t1");
        s.supersede("case-2", "case-1", "replaced", "t1");
    }

    @Test
    void sameScriptSameSnapshotAndARestoredStoreContinuesTheSame() {
        var c1 = new SimulatedClock(START);
        var s1 = new InMemoryCbrRecordStore(c1, IdSource.sequence("cbr"));
        populate(s1, c1);
        var c2 = new SimulatedClock(START);
        var s2 = new InMemoryCbrRecordStore(c2, IdSource.sequence("cbr"));
        populate(s2, c2);
        CbrStoreSnapshot saved = s1.snapshot("t1");
        assertThat(s2.snapshot("t1")).isEqualTo(saved);
        assertThat(saved.cases()).extracting(CbrStoreSnapshot.Case::id).containsExactly("cbr-000000000001", "cbr-000000000002");
        assertThat(saved.cases().get(1).supersededAt()).isEqualTo(START.plus(Duration.ofMinutes(2)));
        assertThat(saved.cases().getFirst().record().confidence().value()).isGreaterThan(0.5);

        var copy = new InMemoryCbrRecordStore(new SimulatedClock(c1.instant()), IdSource.sequence("cbr"));
        copy.restore(saved);
        assertThat(copy.snapshot("t1")).isEqualTo(saved);
        assertThat(copy.getSupersessionStatus("case-2", "t1").superseded()).isTrue();
        var record = saved.cases().getFirst().record();
        assertThat(copy.store(record, "type-a", "ava", DOMAIN, "t1", "case-9", Path.root()))
                .isEqualTo(s1.store(record, "type-a", "ava", DOMAIN, "t1", "case-9", Path.root()));
        assertThat(copy.snapshot("t2").cases()).isEmpty();
        assertThat(s1.snapshot("t2").cases()).hasSize(1);
        assertThat(copy.snapshot("t1").schemas()).isEqualTo(List.of());
    }
}
