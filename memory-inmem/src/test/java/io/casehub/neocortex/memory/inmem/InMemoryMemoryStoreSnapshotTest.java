package io.casehub.neocortex.memory.inmem;

import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.MemoryStoreSnapshot;
import io.casehub.neocortex.memory.Subject;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryMemoryStoreSnapshotTest {

    static final Instant START = Instant.parse("2026-01-05T08:00:00Z");
    static final MemoryDomain DOMAIN = new MemoryDomain("experience");

    /** The tenant the principal acts for; switched to write the second tenant's memory. */
    static volatile String tenant = "t1";

    static final CurrentPrincipal ADMIN = new CurrentPrincipal() {
        @Override public String actorId() {return "test";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return tenant;}
        @Override public boolean isCrossTenantAdmin() {return true;}
    };

    static InMemoryMemoryStore store(SimulatedClock clock) {
        return new InMemoryMemoryStore(ADMIN, clock, IdSource.sequence("mem"));
    }

    static List<String> populate(InMemoryMemoryStore s, SimulatedClock clock) {
        var a = s.store(MemoryInput.of(Subject.of("agent", "ava"), DOMAIN, "t1", "first").withAttributes(Map.of("b", "2", "a", "1")));
        clock.advance(Duration.ofMinutes(5));
        var b = s.store(MemoryInput.of(Subject.of("agent", "ava"), DOMAIN, "t1", "second"));
        tenant = "t2";
        try {
            s.store(MemoryInput.of(Subject.of("agent", "ava"), DOMAIN, "t2", "other tenant"));
        } finally {
            tenant = "t1";
        }
        clock.advance(Duration.ofMinutes(5));
        s.supersede(a, b, "retired", "t1");
        return List.of(a, b);
    }

    @Test
    void sameScriptSameIdsTimesAndSupersession() {
        var c1 = new SimulatedClock(START);
        var s1 = store(c1);
        var ids = populate(s1, c1);
        var c2 = new SimulatedClock(START);
        var s2 = store(c2);
        populate(s2, c2);
        assertThat(ids).containsExactly("mem-000000000001", "mem-000000000002");
        assertThat(s2.snapshot("t1")).isEqualTo(s1.snapshot("t1"));
        var first = s1.snapshot("t1").memories().getFirst();
        assertThat(first.supersededAt()).isEqualTo(START.plus(Duration.ofMinutes(10)));
        assertThat(first.attributes().keySet()).containsExactly("a", "b");
    }

    @Test
    void restoreIntoANewStoreKeepsSupersessionAndContinuesIds() {
        var clock = new SimulatedClock(START);
        var original = store(clock);
        populate(original, clock);
        MemoryStoreSnapshot saved = original.snapshot("t1");

        var copy = store(new SimulatedClock(clock.instant()));
        copy.restore(saved);
        assertThat(copy.snapshot("t1")).isEqualTo(saved);
        assertThat(copy.scan(new MemoryScanRequest("t1", DOMAIN.name(), null, null, 100, null)))
                .extracting(m -> m.text()).containsExactly("second");
        assertThat(copy.reinstate(saved.memories().getFirst().memoryId(), "t1")).isTrue();

        var input = MemoryInput.of(Subject.of("agent", "ava"), DOMAIN, "t1", "next");
        assertThat(copy.store(input)).isEqualTo(original.store(input));
    }

    @Test
    void restoreReplacesOnlyItsTenantAndRefusesAForeignId() {
        var clock = new SimulatedClock(START);
        var s = store(clock);
        populate(s, clock);
        var other = s.snapshot("t2");
        s.restore(new MemoryStoreSnapshot("t1", 0L, List.of()));
        assertThat(s.snapshot("t1").memories()).isEmpty();
        assertThat(s.snapshot("t2").memories()).isEqualTo(other.memories());

        var foreign = new MemoryStoreSnapshot("t1", null, other.memories());
        assertThatThrownBy(() -> s.restore(foreign)).isInstanceOf(IllegalArgumentException.class);
        assertThat(s.snapshot("t2").memories()).isEqualTo(other.memories());
    }
}
