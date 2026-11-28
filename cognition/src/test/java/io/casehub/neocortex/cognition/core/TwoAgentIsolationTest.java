package io.casehub.neocortex.cognition.core;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.prompt.AttentionPromptSection;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.mindmap.AttentionBriefing;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.SignalCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Two agents share one core. What one agent's tick leaves behind must never show up in the
 * other agent's prompt, whichever of them ticked last and whichever thread asks.
 */
class TwoAgentIsolationTest {

    private static final String TENANT = "tenant";

    private CognitiveAttentionMediator attention;
    private CognitionCore core;
    private AgentDescriptor alice;
    private AgentDescriptor bob;

    @BeforeEach
    void setUp() {
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        var noOpHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {
                return KnowledgeGapSummary.empty();
            }
        };
        attention = new CognitiveAttentionMediator();
        core = CognitivePipelineBuilder.create(new MoodOrchestrator(MoodConfig.defaults()), drives)
                                       .memoryHygiene(noOpHygiene)
                                       .attentionMediator(attention)
                                       .config(CognitionConfig.none().with("attention", true))
                                       .build();
        alice = AgentDescriptor.builder().agentId("alice").name("Alice").slot("s").tenancyId(TENANT).build();
        bob   = AgentDescriptor.builder().agentId("bob").name("Bob").slot("s").tenancyId(TENANT).build();
    }

    private void brief(String agentId) {
        attention.queueBriefing(new AttentionBriefing(agentId, TENANT, List.of(new AttentionSignal(
                agentId, TENANT, SignalCategory.URGENCY_SPIKE, "n1", "deadline", 0.9, "urgent")), 0.0, Instant.now()));
    }

    private boolean hasAttentionSection(String agentId) {
        return core.promptSections(agentId, TENANT).stream().anyMatch(s -> s instanceof AttentionPromptSection);
    }

    @Test
    void oneAgentsBriefingDoesNotAppearInTheOthersPrompt() {
        brief("alice");
        core.tick("alice", TENANT, alice, (a, t) -> Set.of(), "something happened", null, null);
        core.tick("bob", TENANT, bob, (a, t) -> Set.of(), "something else", null, null);

        assertThat(hasAttentionSection("alice")).isTrue();
        assertThat(hasAttentionSection("bob")).isFalse();
        // Asking about Bob must not change what Alice sees next.
        assertThat(hasAttentionSection("alice")).isTrue();
        assertThat(core.briefing("alice", TENANT)).isNotNull();
        assertThat(core.briefing("bob", TENANT)).isNull();
    }

    @Test
    void eachAgentKeepsItsOwnDescriptor() {
        core.tick("alice", TENANT, alice, (a, t) -> Set.of(), null, null, null);
        core.tick("bob", TENANT, bob, (a, t) -> Set.of(), null, null, null);

        assertThat(core.descriptor("alice", TENANT)).isSameAs(alice);
        assertThat(core.descriptor("bob", TENANT)).isSameAs(bob);

        // The short tick form reuses the agent's own descriptor, not the last one ticked.
        core.tick("alice", TENANT, Set.of());
        assertThat(core.descriptor("alice", TENANT)).isSameAs(alice);
    }

    @Test
    void concurrentReadersNeverSeeTheOtherAgentsState() throws Exception {
        brief("alice");
        core.tick("alice", TENANT, alice, (a, t) -> Set.of(), "x", null, null);
        core.tick("bob", TENANT, bob, (a, t) -> Set.of(), "y", null, null);

        var wrong = new AtomicInteger();
        var pool = Executors.newFixedThreadPool(8);
        var done = new CountDownLatch(8);
        for (int i = 0; i < 8; i++) {
            boolean readAlice = i % 2 == 0;
            pool.submit(() -> {
                try {
                    for (int n = 0; n < 500; n++) {
                        if (hasAttentionSection(readAlice ? "alice" : "bob") != readAlice) {wrong.incrementAndGet();}
                    }
                } finally {
                    done.countDown();
                }
            });
        }
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        pool.shutdownNow();
        assertThat(wrong.get()).isZero();
    }

    @Test
    void configuringSearchBudgetTwiceLeavesOneParticipantAndOneSection() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        var defaults = io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults.forTesting(
                io.casehub.neocortex.cognitive.index.CognitiveDefaults.empty("alice"));
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        var mood = new MoodOrchestrator(MoodConfig.defaults());

        core.configureSearchBudget(drives, mood, defaults, store, null, null);
        var first = core.searchBudgetParticipant();
        core.configureSearchBudget(drives, mood, defaults, store, null, null);

        assertThat(core.searchBudgetParticipant()).isNotSameAs(first);
        core.tick("alice", TENANT, alice, (a, t) -> Set.of(), "x", null, null);
        long sections = core.promptSections("alice", TENANT).stream()
                .filter(s -> s.getClass().getName().contains("SearchBudgetPromptSection")
                             || String.valueOf(s.blockTag()).contains("SEARCH"))
                .count();
        assertThat(sections).isLessThanOrEqualTo(1);
    }
}
