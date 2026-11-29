package io.casehub.neocortex.memory.inmem;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.testing.CaseMemoryStoreSupersessionContractTest;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InMemorySupersessionTest extends CaseMemoryStoreSupersessionContractTest {

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId()             { return "actor"; }
        @Override public Set<String> groups()         { return Set.of(); }
        @Override public String tenancyId()           { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    private static final Instant T0 = Instant.parse("2026-03-01T10:00:00Z");
    private InMemoryMemoryStore sut;

    @BeforeEach
    void setUp() {
        sut = new InMemoryMemoryStore(principal, Clock.fixed(T0, ZoneOffset.UTC));
    }

    @Override
    protected CaseMemoryStore store() {
        return sut;
    }

    @Test
    void supersessionTimesComeFromTheStoreClock() {
        String id = sut.store(MemoryInput.of(Subject.of("agent", "x"), new MemoryDomain("d"), TENANT, "t"));
        sut.setClock(Clock.fixed(T0.plusSeconds(60), ZoneOffset.UTC));
        sut.supersede(id, null, "r", TENANT);
        assertThat(sut.getSupersessionStatus(id, TENANT).supersededAt()).isEqualTo(T0.plusSeconds(60));
        sut.setClock(Clock.fixed(T0.plusSeconds(120), ZoneOffset.UTC));
        sut.reinstate(id, TENANT);
        assertThat(sut.getSupersessionStatus(id, TENANT).reinstatedAt()).isEqualTo(T0.plusSeconds(120));
    }
}
