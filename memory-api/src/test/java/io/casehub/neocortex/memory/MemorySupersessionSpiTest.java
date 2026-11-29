package io.casehub.neocortex.memory;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The supersession part of the {@link CaseMemoryStore} SPI: defaults, the flag on queries and scans. */
class MemorySupersessionSpiTest {

    static final MemoryDomain DOMAIN = new MemoryDomain("d");

    final CaseMemoryStore bare = new CaseMemoryStore() {
        @Override public String store(MemoryInput i) { return "mem-1"; }
        @Override public List<Memory> query(MemoryQuery q) { return List.of(); }
        @Override public int erase(EraseRequest r) { return 0; }
    };

    @Test
    void defaultsThrowTheCapabilityException() {
        assertThatThrownBy(() -> bare.supersede("m", null, "r", "t"))
                .isInstanceOfSatisfying(MemoryCapabilityException.class,
                                        e -> assertThat(e.required()).isEqualTo(MemoryCapability.SUPERSESSION));
        assertThatThrownBy(() -> bare.reinstate("m", "t")).isInstanceOf(MemoryCapabilityException.class);
        assertThatThrownBy(() -> bare.getSupersessionStatus("m", "t")).isInstanceOf(MemoryCapabilityException.class);
        assertThatThrownBy(() -> bare.findSupersededMemories(DOMAIN, "t")).isInstanceOf(MemoryCapabilityException.class);
    }

    @Test
    void delegatingStoreForwardsSupersession() {
        var calls = new java.util.ArrayList<String>();
        CaseMemoryStore inner = new CaseMemoryStore() {
            @Override public String store(MemoryInput i) { return "x"; }
            @Override public List<Memory> query(MemoryQuery q) { return List.of(); }
            @Override public int erase(EraseRequest r) { return 0; }
            @Override public boolean supersede(String id, String by, String reason, String t) { calls.add("s:" + id + ":" + by + ":" + reason); return true; }
            @Override public boolean reinstate(String id, String t) { calls.add("r:" + id); return true; }
            @Override public MemorySupersessionStatus getSupersessionStatus(String id, String t) { calls.add("g:" + id); return MemorySupersessionStatus.NOT_SUPERSEDED; }
            @Override public List<MemorySupersessionStatus> findSupersededMemories(MemoryDomain d, String t) { calls.add("f:" + d.name()); return List.of(); }
        };
        CaseMemoryStore wrapper = new DelegatingCaseMemoryStore(inner) {};
        assertThat(wrapper.supersede("a", "b", "why", "t")).isTrue();
        assertThat(wrapper.reinstate("a", "t")).isTrue();
        assertThat(wrapper.getSupersessionStatus("a", "t")).isEqualTo(MemorySupersessionStatus.NOT_SUPERSEDED);
        assertThat(wrapper.findSupersededMemories(DOMAIN, "t")).isEmpty();
        assertThat(calls).containsExactly("s:a:b:why", "r:a", "g:a", "f:d");
    }

    @Test
    void queryExcludesSupersededByDefaultAndTheFlagSurvivesEveryWither() {
        var q = MemoryQuery.forSubject(Subject.of("agent", "a"), DOMAIN, "t");
        assertThat(q.includeSuperseded()).isFalse();
        var inc = q.withIncludeSuperseded(true);
        assertThat(inc.includeSuperseded()).isTrue();
        assertThat(inc.withLimit(3).withQuestion("x").withCaseId("c").withSince(Instant.EPOCH)
                      .withOrder(MemoryOrder.RELEVANCE).withCallerPrincipalId(null).includeSuperseded()).isTrue();
        // The constructor without the flag keeps its meaning.
        var old = new MemoryQuery(List.of(Subject.of("agent", "a")), DOMAIN, "t", null, null, 5, null,
                                  MemoryOrder.CHRONOLOGICAL, null);
        assertThat(old.includeSuperseded()).isFalse();
    }

    @Test
    void scanExcludesSupersededByDefaultAndTheFlagSurvivesEveryWither() {
        var s = MemoryScanRequest.newest("t", "d", 10);
        assertThat(s.includeSuperseded()).isFalse();
        var inc = s.withIncludeSuperseded(true);
        assertThat(inc.withCursor("c").withOrder(MemoryScanRequest.Order.OLDEST_FIRST)
                      .withCallerPrincipal(null).includeSuperseded()).isTrue();
        var old = new MemoryScanRequest("t", "d", null, null, 5, null, null, MemoryScanRequest.Order.OLDEST_FIRST);
        assertThat(old.includeSuperseded()).isFalse();
    }

    @Test
    void statusRecordMirrorsTheCbrOne() {
        var now = Instant.parse("2026-01-01T00:00:00Z");
        var st = new MemorySupersessionStatus("m", true, now, "n", "why", null);
        assertThat(st.wasReinstated()).isFalse();
        assertThat(new MemorySupersessionStatus("m", false, null, null, null, now).wasReinstated()).isTrue();
        assertThat(MemorySupersessionStatus.NOT_SUPERSEDED.superseded()).isFalse();
        assertThat(MemorySupersessionStatus.NOT_SUPERSEDED.memoryId()).isNull();
    }
}
