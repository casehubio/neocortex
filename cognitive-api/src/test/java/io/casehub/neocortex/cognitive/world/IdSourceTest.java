package io.casehub.neocortex.cognitive.world;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdSourceTest {

    @Test
    void aSequenceIsDeterministicAndSortsInTheOrderHandedOut() {
        var a = IdSource.sequence("node");
        var b = IdSource.sequence("node");
        var ids = new ArrayList<String>();
        for (int i = 0; i < 1200; i++) {
            String id = a.next();
            assertThat(b.next()).isEqualTo(id);
            ids.add(id);
        }
        assertThat(ids.getFirst()).isEqualTo("node-000000000001");
        var sorted = new ArrayList<>(ids);
        sorted.sort(null);
        assertThat(sorted).isEqualTo(ids);
        assertThat(a.position()).isEqualTo(1200);
    }

    @Test
    void seekingContinuesAsIfTheIdsHadBeenHandedOut() {
        var original = IdSource.sequence("m");
        for (int i = 0; i < 7; i++) {original.next();}
        var restored = IdSource.sequence("m");
        IdSource.seek(restored, IdSource.positionOf(original));
        assertThat(restored.next()).isEqualTo(original.next());
        assertThatThrownBy(() -> restored.seek(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRandomSourceHasNoPositionAndIgnoresSeek() {
        IdSource random = IdSource.randomUuid();
        assertThat(IdSource.positionOf(random)).isNull();
        IdSource.seek(random, 5L);
        assertThat(List.of(random.next(), random.next())).doesNotHaveDuplicates();
    }

    @Test
    void aSimulatedClockMovesOnlyWhenMoved() {
        var start = Instant.parse("2026-01-01T00:00:00Z");
        var clock = new SimulatedClock(start);
        assertThat(clock.instant()).isEqualTo(start);
        clock.advance(Duration.ofMinutes(3));
        assertThat(clock.instant()).isEqualTo(start.plusSeconds(180));
        clock.set(start);
        assertThat(clock.instant()).isEqualTo(start);
        assertThatThrownBy(() -> clock.advance(Duration.ofSeconds(-1))).isInstanceOf(IllegalArgumentException.class);
    }
}
