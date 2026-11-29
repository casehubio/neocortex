package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.MemoryCapability;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.consolidation.CognitionConsolidationAccess;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ExperienceConsolidationPhase;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Memory hygiene retires experience memories only when nothing can still read them: older than every
 * wired reader's window, outside every reader's newest-N, consolidated (or past the pending window), not
 * formative. Retired memories are superseded (the store keeps them, with their id and created time) and can
 * be reinstated unchanged; a store without supersession gets the older move into the retired domain.
 */
class ExperienceRetirementTest {

    static final String T = "t1", A = "ava";

    static final class SimClock extends Clock {
        Instant now = Instant.parse("2026-02-01T08:00:00Z");
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
        void advance(Duration d) {now = now.plus(d);}
    }

    static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() {return "host";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return T;}
        @Override public boolean isCrossTenantAdmin() {return true;}
    };

    final SimClock clock = new SimClock();
    final InMemoryMemoryStore memory = new InMemoryMemoryStore(PRINCIPAL, clock);
    final InMemoryMindMapStore mindMap = new InMemoryMindMapStore();
    final ExperienceConsolidationPhase consolidation = CognitionConsolidationAccess.experienceConsolidation(memory, mindMap);

    String experience(String subject, String text, Map<String, String> extra, Double arousal) {
        var attrs = new HashMap<String, String>(Map.of(ExperienceAttributeKeys.EVENT_TYPE, "observation",
                                                       ExperienceAttributeKeys.SUBJECT, subject));
        attrs.putAll(extra);
        return memory.store(new MemoryInput(Subject.of("agent", A), ExperienceEvents.DOMAIN, T, null, text, attrs,
                                            null, null, arousal, null, null, null));
    }

    /** When false, hygiene sees the store without {@link MemoryCapability#SUPERSESSION} (the fallback path). */
    boolean supersession = true;

    io.casehub.neocortex.memory.CaseMemoryStore hygieneStore() {
        if (supersession) {return memory;}
        return new io.casehub.neocortex.memory.DelegatingCaseMemoryStore(memory) {
            @Override public Set<MemoryCapability> capabilities() {
                var caps = java.util.EnumSet.copyOf(memory.capabilities());
                caps.remove(MemoryCapability.SUPERSESSION);
                return Set.copyOf(caps);
            }
            @Override public boolean supersede(String id, String by, String r, String t) {
                throw new io.casehub.neocortex.memory.MemoryCapabilityException(MemoryCapability.SUPERSESSION, getClass());
            }
        };
    }

    MemoryHygieneOrchestratorImpl hygiene(ExperienceReader... extra) {
        var readers = new ArrayList<ExperienceReader>(List.of(ExperienceReaders.graduation(mindMap)));
        readers.addAll(List.of(extra));
        var h = new MemoryHygieneOrchestratorImpl(hygieneStore(), ExperienceRetention.defaults().withReaders(readers),
                                                  () -> RetentionConfig.DEFAULT, e -> {}, clock);
        return h;
    }

    List<Memory> current() {
        return memory.scan(new MemoryScanRequest(T, ExperienceEvents.DOMAIN.name(), null, null, 10_000, null));
    }

    /** Retired experiences: superseded in the experience domain, or (fallback path) moved to the retired domain. */
    List<Memory> retired() {
        if (supersession) {
            var ids = memory.findSupersededMemories(ExperienceEvents.DOMAIN, T).stream()
                            .map(io.casehub.neocortex.memory.MemorySupersessionStatus::memoryId).collect(java.util.stream.Collectors.toSet());
            return memory.scan(new MemoryScanRequest(T, ExperienceEvents.DOMAIN.name(), null, null, 10_000, null)
                                       .withIncludeSuperseded(true))
                         .stream().filter(m -> ids.contains(m.memoryId())).toList();
        }
        return memory.scan(new MemoryScanRequest(T, MemoryHygieneOrchestratorImpl.RETIRED_DOMAIN.name(), null, null,
                                                 10_000, null));
    }

    /** One experience every 30 minutes for {@code n} steps, about eight subjects, consolidated every 30. */
    void stream(int n) {
        String[] subjects = {"mara", "sam", "storm", "guild", "rent", "lena", "exam", "river"};
        for (int i = 0; i < n; i++) {
            clock.advance(Duration.ofMinutes(30));
            experience(subjects[(i * 3) % subjects.length], subjects[(i * 3) % subjects.length] + " happened (" + i + ")",
                       Map.of(), null);
            if (i % 30 == 29) {
                consolidation.beginTick();
                consolidation.run(T, List.of());
            }
        }
    }

    @Test
    void consolidatedOldExperiencesAreRetiredAndTheCountStaysBounded() {
        var h = hygiene();
        stream(210);
        h.tick(A, T);
        int afterOne = current().size();
        assertThat(afterOne).isLessThan(210);
        stream(420);
        h.tick(A, T);
        assertThat(current().size()).as("after three times as many").isLessThan(afterOne + 30);
        assertThat(retired()).isNotEmpty();
    }

    @Test
    void nothingIsRetiredBeforeItIsConsolidated() {
        var h = hygiene();
        for (int i = 0; i < 50; i++) {
            clock.advance(Duration.ofMinutes(30));
            experience("sam", "Sam helped (" + i + ")", Map.of(), null);
        }
        clock.advance(Duration.ofDays(30));
        h.tick(A, T);
        assertThat(current()).hasSize(50);
    }

    @Test
    void aMemoryInsideAReaderWindowIsKept() {
        var h = hygiene(ExperienceReaders.window("recurring-thought", Duration.ofDays(400)));
        stream(210);
        clock.advance(Duration.ofDays(30));
        h.tick(A, T);
        assertThat(current()).hasSize(210);
    }

    @Test
    void theNewestAReaderReadsAreKept() {
        var h = hygiene(ExperienceReaders.newest("goal-proposal", 40));
        stream(210);
        clock.advance(Duration.ofDays(30));
        h.tick(A, T);
        assertThat(current()).hasSize(40);
    }

    @Test
    void formativeAndSurfacingEventMemoriesAreKept() {
        var h = hygiene();
        String formative = memory.store(new MemoryInput(Subject.of("agent", A), ExperienceEvents.DOMAIN, T, null,
                                                        "my father left", Map.of(ExperienceAttributeKeys.EVENT_TYPE, "formative"),
                                                        null, null, null, null, null, null));
        String surfaced = experience("goal", "goal surfaced", Map.of("cognitive-event", "goal-surfaced"), null);
        stream(210);
        clock.advance(Duration.ofDays(30));
        h.tick(A, T);
        var ids = current().stream().map(Memory::memoryId).toList();
        assertThat(ids).contains(formative, surfaced);
    }

    @Test
    void importanceSlowsRetirementAmongEligibleMemories() {
        var h = hygiene();
        String calm = experience("sam", "Sam said hello", Map.of(), null);
        String vivid = experience("sam", "Sam shouted at me", Map.of(), 0.95);
        stream(60);
        clock.advance(Duration.ofHours(60));
        h.tick(A, T);
        var ids = current().stream().map(Memory::memoryId).toList();
        assertThat(ids).doesNotContain(calm);
        assertThat(ids).contains(vivid);
    }

    @Test
    void aRetiredMemoryIsSupersededAndReinstatedUnchanged() {
        var h = hygiene();
        String first = experience("sam", "Sam helped with the harvest", Map.of(), null);
        var recorded = current().stream().filter(m -> m.memoryId().equals(first)).findFirst().orElseThrow();
        stream(210);
        clock.advance(Duration.ofDays(30));
        h.tick(A, T);
        assertThat(current().stream().map(Memory::memoryId)).doesNotContain(first);
        assertThat(memory.findSupersededMemories(MemoryHygieneOrchestratorImpl.RETIRED_DOMAIN, T)).isEmpty();
        var status = memory.getSupersessionStatus(first, T);
        assertThat(status.superseded()).isTrue();
        assertThat(status.reason()).isEqualTo(MemoryHygieneOrchestratorImpl.RETIREMENT_REASON);
        assertThat(status.supersededAt()).isEqualTo(clock.instant());
        var archived = retired().stream().filter(m -> m.memoryId().equals(first)).findFirst().orElseThrow();
        assertThat(archived).isEqualTo(recorded);

        assertThat(h.reinstate(first, T)).isEqualTo(first);
        var restored = current().stream().filter(m -> m.memoryId().equals(first)).findFirst().orElseThrow();
        assertThat(restored).isEqualTo(recorded);
        assertThat(memory.getSupersessionStatus(first, T).wasReinstated()).isTrue();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> h.reinstate(first, T))
                                       .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void withoutSupersessionARetiredMemoryIsMovedAndCanBeReinstated() {
        supersession = false;
        var h = hygiene();
        String first = experience("sam", "Sam helped with the harvest", Map.of(), null);
        stream(210);
        clock.advance(Duration.ofDays(30));
        h.tick(A, T);
        assertThat(current().stream().map(Memory::memoryId)).doesNotContain(first);
        var archived = retired().stream()
                                .filter(m -> first.equals(m.attributes().get(MemoryHygieneOrchestratorImpl.RETIRED_FROM)))
                                .findFirst().orElseThrow();
        assertThat(archived.text()).isEqualTo("Sam helped with the harvest");
        assertThat(archived.attributes()).containsKey(MemoryHygieneOrchestratorImpl.RETIRED_AT)
                                         .containsEntry(ExperienceAttributeKeys.SUBJECT, "sam");
        String back = h.reinstate(archived.memoryId(), T);
        var restored = current().stream().filter(m -> m.memoryId().equals(back)).findFirst().orElseThrow();
        assertThat(restored.text()).isEqualTo("Sam helped with the harvest");
        assertThat(restored.attributes()).containsEntry(MemoryHygieneOrchestratorImpl.REINSTATED_FROM, first)
                                         .doesNotContainKey(MemoryHygieneOrchestratorImpl.RETIRED_AT);
        assertThat(retired().stream().map(Memory::memoryId)).doesNotContain(archived.memoryId());
    }

    @Test
    void bothPathsGiveReadersTheSameView() {
        var withSupersession = new ExperienceRetirementTest();
        var withMove = new ExperienceRetirementTest();
        withMove.supersession = false;
        for (var r : List.of(withSupersession, withMove)) {
            var h = r.hygiene();
            r.stream(300);
            h.tick(A, T);
            r.stream(120);
            h.tick(A, T);
        }
        assertThat(withSupersession.retired()).hasSameSizeAs(withMove.retired()).isNotEmpty();
        // Ids differ between the two stores (each assigns its own); texts are unique per experience.
        // What every reader of the experience domain sees: scan, newest-first scan, query and text search.
        assertThat(withSupersession.current()).extracting(Memory::text)
                                              .isEqualTo(withMove.current().stream().map(Memory::text).toList());
        var subject = Subject.of("agent", A);
        var q = io.casehub.neocortex.memory.MemoryQuery.forSubject(subject, ExperienceEvents.DOMAIN, T).withLimit(10_000);
        assertThat(withSupersession.memory.query(q)).extracting(Memory::text)
                                                    .isEqualTo(withMove.memory.query(q).stream().map(Memory::text).toList());
        var search = q.withQuestion("sam").withOrder(io.casehub.neocortex.memory.MemoryOrder.RELEVANCE);
        assertThat(withSupersession.memory.query(search)).extracting(Memory::text)
                                                         .isEqualTo(withMove.memory.query(search).stream().map(Memory::text).toList());
        var newest = MemoryScanRequest.newest(T, ExperienceEvents.DOMAIN.name(), 10_000);
        assertThat(withSupersession.memory.scan(newest)).extracting(Memory::text)
                                                        .isEqualTo(withMove.memory.scan(newest).stream().map(Memory::text).toList());
    }

    @Test
    void theSameRunRetiresTheSameMemories() {
        var a = new ExperienceRetirementTest();
        var b = new ExperienceRetirementTest();
        for (var r : List.of(a, b)) {
            var h = r.hygiene();
            r.stream(300);
            h.tick(A, T);
        }
        assertThat(a.current().stream().map(Memory::text).toList())
                .isEqualTo(b.current().stream().map(Memory::text).toList());
    }
}
