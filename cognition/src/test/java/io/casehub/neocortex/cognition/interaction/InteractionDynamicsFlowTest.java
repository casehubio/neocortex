package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.ConvergenceType;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.cognition.core.CapabilityStatus;
import io.casehub.neocortex.cognition.core.CacheEvictionScheduler;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.usermodel.InteractionSignal;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static io.casehub.neocortex.cognition.interaction.InteractionHarness.APOLOGY;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.DEMAND;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.TENANT;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.angerFamily;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Each new signal reaches at least one consumer that changes something. */
class InteractionDynamicsFlowTest {

    private static final String REGULATION_JSON = """
            {"strategy": "RESPONSE_MODULATION", "targetEmotions": ["anger"], "targetDrives": [],
             "peakOriginalIntensity": 0.6, "regulatedIntensity": 0.24, "effectiveness": 0.6,
             "narrative": "You hold it in"}
            """;

    private static final String INSULT = "That is an insult to my work.";

    private static void pester(InteractionHarness h, int times) {
        for (int i = 0; i < times; i++) {h.turn("alice", "bob", DEMAND);}
    }

    @Test
    void irritationMakesSuppressionLeakAndLoadsRegulation() {
        var options = new InteractionHarness.Options().with("regulation", true);
        options.sessionPipeline = InteractionHarness.regulationPipeline(REGULATION_JSON);
        var fresh = new InteractionHarness(options);
        fresh.turn("alice", "bob", INSULT);
        var calm = fresh.core.regulationParticipant().currentResult("alice", TENANT).orElseThrow();

        var h = new InteractionHarness(options);
        var regulation = h.core.regulationParticipant();
        pester(h, 9);
        h.turn("alice", "bob", INSULT);
        assertThat(h.pattern("alice", "bob").shortTempered()).isTrue();
        var shortTempered = regulation.currentResult("alice", TENANT).orElseThrow();

        // The first insult already irritates a little; after nine demands suppression works far worse.
        assertThat(calm.effectiveness()).isGreaterThan(0.5);
        assertThat(shortTempered.effectiveness()).isLessThan(calm.effectiveness() - 0.1);
        assertThat(shortTempered.peakOriginalIntensity() - shortTempered.regulatedIntensity())
                .isLessThan(calm.peakOriginalIntensity() - calm.regulatedIntensity());
        assertThat(regulation.effectiveDepletion(0.0, 0.8)).isEqualTo(0.4, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void theRegulationCascadeSeesInteractionInputsOnExistingCapsNodes() {
        var options = new InteractionHarness.Options().with("regulation", true);
        options.sessionPipeline = InteractionHarness.regulationPipeline(REGULATION_JSON);
        var caps = mock(CapsEngine.class);
        var seen = new CopyOnWriteArrayList<Map<String, Double>>();
        when(caps.loadState(anyString(), anyString())).thenReturn(mock(AgentCapsState.class));
        when(caps.settle(any(), anyMap())).thenAnswer(inv -> {
            seen.add(Map.copyOf(inv.getArgument(1)));
            return new SettlingResult(Map.of(), 1, ConvergenceType.CONVERGED, 0.0, List.of());
        });
        options.capsEngine = caps;
        var h = new InteractionHarness(options);

        h.turn("alice", "bob", DEMAND);
        h.core.recordInteraction("alice", TENANT, "bob", DEMAND, "It will be ready on Friday.");
        pester(h, 3);

        // The participant also settles once with no input (the no-input reference for strengths),
        // so the situation it saw is the last non-empty input.
        var last = seen.stream().filter(m -> !m.isEmpty()).reduce((x, y) -> y).orElseThrow();
        assertThat(last).containsKeys("controlled", "neglect", "punishment");
        assertThat(last.get("controlled")).isGreaterThan(0.3);

        h.turn("alice", "bob", APOLOGY);
        assertThat(h.dynamics.capsInputs("alice", TENANT, "bob")).containsKey("perceived_responsiveness");
    }

    @Test
    void repeatedAsksAndRunningOutOfPatienceAreRecordedAgainstTheRelationshipAndRepairForIt() {
        var userModel = mock(UserModelOrchestrator.class);
        var options = new InteractionHarness.Options().with("userModel", true);
        options.userModel = userModel;
        var h = new InteractionHarness(options);

        pester(h, 6);
        verify(userModel, atLeastOnce()).record(argThat((InteractionSignal s) -> s.quality() == QualitySignal.NEGATIVE
                                                         && s.description().contains("third time")),
                                                eq("alice"), eq("bob"), eq(TENANT));
        verify(userModel, atLeastOnce()).record(argThat((InteractionSignal s) -> s.description().contains("patience")),
                                                eq("alice"), eq("bob"), eq(TENANT));
        h.turn("alice", "bob", APOLOGY);
        verify(userModel).record(argThat((InteractionSignal s) -> s.quality() == QualitySignal.POSITIVE),
                                 eq("alice"), eq("bob"), eq(TENANT));
    }

    @Test
    void eachAppraisedPartnerTurnIsJournalled() {
        var entries = new ArrayList<CognitiveEntry>();
        var options = new InteractionHarness.Options();
        options.journal = entries::add;
        var h = new InteractionHarness(options);
        pester(h, 4);
        var updates = entries.stream().filter(e -> e instanceof CognitiveEntry.InteractionDynamicsUpdated)
                             .map(e -> (CognitiveEntry.InteractionDynamicsUpdated) e).toList();
        assertThat(updates).hasSize(4);
        assertThat(updates.get(3).partnerId()).isEqualTo("bob");
        assertThat(updates.get(3).sameActRun()).isEqualTo(4);
        assertThat(updates.get(3).irritation()).isGreaterThan(updates.get(0).irritation());
    }

    @Test
    void persistingIrritationHoldsMoodBelowBaselineAsAStandingBiasThatFadesWithIt() {
        var on = new InteractionHarness();
        var off = new InteractionHarness(new InteractionHarness.Options().with("interactionDynamics", false));
        for (var h : List.of(on, off)) {
            pester(h, 8);
            // Long enough for the direct emotional shifts to decay, short enough for irritation to persist.
            h.clock.advance(Duration.ofMinutes(15));
            h.idle("alice");
        }
        double withBias = on.mood.currentMood("alice", TENANT).orElseThrow().pleasure();
        double without = off.mood.currentMood("alice", TENANT).orElseThrow().pleasure();
        assertThat(withBias).isLessThan(without - 0.02);

        on.clock.advance(Duration.ofHours(4));
        on.idle("alice");
        on.clock.advance(Duration.ofHours(4));
        on.idle("alice");
        assertThat(on.mood.currentMood("alice", TENANT).orElseThrow().pleasure()).isGreaterThan(-0.01);
    }

    @Test
    void manifestListsTheCapabilityAndItIsLiveOnlyWhenWired() {
        var h = new InteractionHarness();
        var status = h.core.capabilityManifest().stream()
                           .filter(s -> s.name().equals(CapabilityStatus.nameOf(CognitionConfig.Subsystem.INTERACTION_DYNAMICS)))
                           .findFirst().orElseThrow();
        assertThat(status.flagged()).isTrue();
        assertThat(status.enabled()).isTrue();
        assertThat(status.wired()).isTrue();

        var unwiredOptions = new InteractionHarness.Options();
        unwiredOptions.wireDynamics = false;
        var unwired = new InteractionHarness(unwiredOptions);
        assertThat(unwired.core.enabledButUnwired()).contains(CapabilityStatus.nameOf(CognitionConfig.Subsystem.INTERACTION_DYNAMICS));
    }

    @Test
    void withTheFlagOffNothingChanges() {
        var off = new InteractionHarness(new InteractionHarness.Options().with("interactionDynamics", false));
        var unwiredOptions = new InteractionHarness.Options().with("interactionDynamics", false);
        unwiredOptions.wireDynamics = false;
        var baseline = new InteractionHarness(unwiredOptions);
        for (int i = 0; i < 6; i++) {
            double a = angerFamily(off.turn("alice", "bob", DEMAND));
            double b = angerFamily(baseline.turn("alice", "bob", DEMAND));
            assertThat(a).isEqualTo(b);
        }
        off.core.recordInteraction("alice", TENANT, "bob", DEMAND, "Friday.");
        off.core.noteInterruption("alice", TENANT, "bob");
        assertThat(off.dynamics.history("alice", TENANT, "bob")).isEmpty();
        assertThat(off.section("alice")).isNull();
        assertThat(off.core.ownRepetition("alice", TENANT, "bob", "Friday.").reluctance()).isZero();
    }

    @Test
    void boundedOverAThousandProvocations() {
        var h = new InteractionHarness();
        double maxAnger = 0;
        for (int i = 0; i < 1000; i++) {
            var r = h.turn("alice", "bob", i % 3 == 0 ? "Send me the report now, you insult to the trade." : DEMAND,
                           Duration.ofSeconds(20));
            for (var e : r.emotions()) {
                assertThat(Double.isFinite(e.intensity())).isTrue();
                assertThat(e.intensity()).isBetween(0.0, 1.0);
            }
            maxAnger = Math.max(maxAnger, angerFamily(r));
        }
        var p = h.pattern("alice", "bob");
        for (double v : new double[]{p.partnerIrritation(), p.generalIrritability(), p.effectiveIrritation(), p.patience(),
                                     p.sensitisation(), h.dynamics.boredom("alice", TENANT)}) {
            assertThat(Double.isFinite(v)).isTrue();
        }
        assertThat(p.partnerIrritation()).isBetween(0.0, 1.0);
        assertThat(p.patience()).isBetween(0.0, 1.0);
        assertThat(maxAnger).isLessThan(1.0);
        assertThat(h.dynamics.history("alice", TENANT, "bob")).hasSizeLessThanOrEqualTo(InteractionDynamicsConfig.defaults().historySize());
        var mood = h.mood.currentMood("alice", TENANT).orElseThrow();
        assertThat(Double.isFinite(mood.pleasure())).isTrue();
        assertThat(mood.pleasure()).isGreaterThan(-1.0).isLessThan(0.0);
        assertThat(mood.arousal()).isLessThan(1.0);
        System.out.printf("[temporal] after 1000 provocations: irritation=%.3f patience=%.3f maxAnger=%.3f mood P=%.4f A=%.4f D=%.4f%n",
                          p.partnerIrritation(), p.patience(), maxAnger, mood.pleasure(), mood.arousal(), mood.dominance());
    }

    @Test
    void stateIsEvictedWhenIdleThroughTheCacheEvictionScheduler() {
        var h = new InteractionHarness();
        var scheduler = new CacheEvictionScheduler(1, Duration.ZERO, Duration.ofMinutes(10), h.clock);
        h.core.configureCacheEviction(scheduler);
        h.turn("alice", "bob", DEMAND);
        assertThat(h.dynamics.heldAgents(TENANT)).contains("alice");
        h.clock.advance(Duration.ofHours(1));
        h.turn("dave", "bob", "Hello there.");
        assertThat(h.dynamics.heldAgents(TENANT)).containsExactly("dave");
    }

    @Test
    void twoAgentsOnOneCoreDoNotShareHistory() {
        var h = new InteractionHarness();
        pester(h, 6);
        h.turn("dave", "bob", DEMAND);
        var dave = h.pattern("dave", "bob");
        assertThat(dave.timesAsked()).isEqualTo(1);
        assertThat(dave.partnerIrritation()).isLessThan(0.15);
        assertThat(dave.patience()).isGreaterThan(0.95);
        assertThat(h.pattern("alice", "bob").timesAsked()).isEqualTo(6);
        var daveSection = h.section("dave");
        assertThat(daveSection == null || !daveSection.contains("time bob has asked")).isTrue();
    }

    @Test
    void theAppraisalIsToldWhatHasBeenBuildingUp() {
        var h = new InteractionHarness();
        pester(h, 4);
        h.turn("alice", "bob", DEMAND);
        var context = h.core.appraisalParticipant().currentContext("alice", TENANT).orElseThrow();
        assertThat(context.interactionContext()).contains("fourth time bob has asked");
    }
}
