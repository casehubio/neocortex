package io.casehub.neocortex.memory.runtime;

import io.casehub.neocortex.memory.*;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.NotificationOptions;
import jakarta.enterprise.util.TypeLiteral;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static org.assertj.core.api.Assertions.assertThat;

class SupersessionNotificationCaseMemoryStoreTest {

    private static final Instant FIXED = Instant.parse("2026-08-26T12:00:00Z");

    @Test
    void firesOnlyWhenTheStateChanged() {
        var superseded = new ArrayList<MemorySuperseded>();
        var reinstated = new ArrayList<MemoryReinstated>();
        var answer = new boolean[]{true};
        CaseMemoryStore stub = new CaseMemoryStore() {
            @Override public String store(MemoryInput input) { return "m"; }
            @Override public List<Memory> query(MemoryQuery query) { return List.of(); }
            @Override public int erase(EraseRequest request) { return 0; }
            @Override public boolean supersede(String id, String by, String reason, String t) { return answer[0]; }
            @Override public boolean reinstate(String id, String t) { return answer[0]; }
        };
        var sut = new SupersessionNotificationCaseMemoryStore(stub, capturing(superseded), capturing(reinstated),
                                                              Clock.fixed(FIXED, ZoneOffset.UTC));
        assertThat(sut.supersede("m-1", "m-2", "why", "t-1")).isTrue();
        assertThat(sut.reinstate("m-1", "t-1")).isTrue();
        answer[0] = false;
        assertThat(sut.supersede("m-1", null, "why", "t-1")).isFalse();
        assertThat(sut.reinstate("m-1", "t-1")).isFalse();
        assertThat(superseded).containsExactly(new MemorySuperseded("t-1", "m-1", "m-2", "why", FIXED));
        assertThat(reinstated).containsExactly(new MemoryReinstated("t-1", "m-1", FIXED));
    }

    @SuppressWarnings("unchecked")
    private static <T> Event<T> capturing(List<T> captured) {
        return new Event<>() {
            @Override public void fire(T event) { captured.add(event); }
            @Override public <U extends T> CompletionStage<U> fireAsync(U event) { return CompletableFuture.completedFuture(event); }
            @Override public <U extends T> CompletionStage<U> fireAsync(U event, NotificationOptions options) { return CompletableFuture.completedFuture(event); }
            @Override public Event<T> select(Annotation... qualifiers) { return this; }
            @Override public <U extends T> Event<U> select(Class<U> subtype, Annotation... qualifiers) { return (Event<U>) this; }
            @Override public <U extends T> Event<U> select(TypeLiteral<U> subtype, Annotation... qualifiers) { return (Event<U>) this; }
        };
    }
}
