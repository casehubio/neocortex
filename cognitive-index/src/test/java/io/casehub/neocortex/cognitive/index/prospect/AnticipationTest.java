package io.casehub.neocortex.cognitive.index.prospect;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AnticipationTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final AnticipationConfig CONFIG = AnticipationConfig.defaults();

    private static final InMemoryMindMapStore STORE = new InMemoryMindMapStore();
    private static final String SUBGRAPH =
            STORE.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), "tenant");

    private static MindMapNode event(String name, Duration in, Double pleasure, double confidence, String... traits) {
        var input = NodeInput.of(name, SUBGRAPH)
                             .withValidFrom(NOW.plus(in))
                             .withConfidence(Confidence.stated(confidence, NOW))
                             .withTraits(Set.of(traits));
        if (pleasure != null) {input = input.withPleasure(pleasure);}
        return STORE.getNode(STORE.addNode(input, "tenant"), "tenant");
    }

    private static Prospect only(MindMapNode node) {
        var prospects = Anticipation.anticipate(List.of(node), NOW, CONFIG);
        assertThat(prospects).hasSize(1);
        return prospects.getFirst();
    }

    @Test
    void aDreadedEventIsAFearAndAWelcomeOneIsAHope() {
        assertThat(only(event("disciplinary meeting", Duration.ofDays(2), -0.7, 1.0)).kind()).isEqualTo(EmotionType.FEAR);
        assertThat(only(event("holiday", Duration.ofDays(2), 0.8, 1.0)).kind()).isEqualTo(EmotionType.HOPE);
    }

    @Test
    void theFeelingGrowsAsTheEventNears() {
        double previous = 0.0;
        for (int days : new int[]{30, 14, 7, 3, 1}) {
            double intensity = only(event("exam", Duration.ofDays(days), -0.8, 1.0)).intensity();
            assertThat(intensity).as("%d days out", days).isGreaterThan(previous);
            previous = intensity;
        }
        assertThat(only(event("exam", Duration.ofMinutes(1), -0.8, 1.0)).intensity()).isCloseTo(0.8, within(0.01));
    }

    @Test
    void dreadRisesMoreSteeplyThanHope() {
        // Equal and opposite events at the same distances. Far off, hope is the stronger; the gap
        // closes as the event nears, so dread has risen by more.
        double dreadFar = only(event("exam", Duration.ofDays(14), -0.8, 1.0)).intensity();
        double hopeFar = only(event("party", Duration.ofDays(14), 0.8, 1.0)).intensity();
        double dreadNear = only(event("exam", Duration.ofHours(6), -0.8, 1.0)).intensity();
        double hopeNear = only(event("party", Duration.ofHours(6), 0.8, 1.0)).intensity();

        assertThat(dreadFar).isLessThan(hopeFar);
        assertThat(dreadNear / dreadFar).isGreaterThan(hopeNear / hopeFar);
    }

    @Test
    void anUncertainEventIsFeltLess() {
        double sure = only(event("redundancy", Duration.ofDays(3), -0.8, 1.0)).intensity();
        double rumour = only(event("redundancy", Duration.ofDays(3), -0.8, 0.3)).intensity();
        assertThat(rumour).isLessThan(sure);
        assertThat(rumour / sure).isCloseTo(0.3, within(1e-9));
    }

    @Test
    void anEventKnownOnlyByItsKindIsStillAnticipated() {
        assertThat(only(event("audit", Duration.ofDays(2), null, 1.0, "Threatening")).kind()).isEqualTo(EmotionType.FEAR);
        assertThat(only(event("promotion", Duration.ofDays(2), null, 1.0, "Aspirational")).kind()).isEqualTo(EmotionType.HOPE);
    }

    @Test
    void neutralPastAndDistantEventsAreNotProspects() {
        var neutral = event("dentist", Duration.ofDays(2), null, 1.0, "Appointable");
        var past = event("yesterday's exam", Duration.ofDays(-1), -0.8, 1.0);
        var distant = event("retirement", Duration.ofDays(4000), 0.8, 1.0);
        assertThat(Anticipation.anticipate(List.of(neutral, past, distant), NOW, CONFIG)).isEmpty();
    }

    @Test
    void anEventWhoseTimeHasJustPassedIsHeldAtFullNearnessUntilItsOutcomeIsKnown() {
        var justPast = event("this morning's exam", Duration.ofHours(-3), -0.8, 1.0);
        var held = Anticipation.anticipate(List.of(justPast), NOW, CONFIG);
        assertThat(held).hasSize(1);
        assertThat(held.getFirst().proximity()).isEqualTo(1.0);
        assertThat(held.getFirst().intensity()).isCloseTo(0.8, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void prospectsAreOrderedStrongestFirst() {
        var prospects = Anticipation.anticipate(List.of(
                event("holiday", Duration.ofDays(40), 0.6, 1.0),
                event("exam", Duration.ofDays(1), -0.8, 1.0),
                event("party", Duration.ofDays(5), 0.5, 1.0)), NOW, CONFIG);
        assertThat(prospects).extracting(Prospect::name).first().isEqualTo("exam");
        assertThat(prospects).isSortedAccordingTo((a, b) -> Double.compare(b.intensity(), a.intensity()));
    }

    @Test
    void aDreadedEventPullsMoodDownAndManyWeakProspectsDoNotAddUp() {
        var dread = Anticipation.anticipate(List.of(event("exam", Duration.ofDays(1), -0.8, 1.0)), NOW, CONFIG);
        assertThat(Anticipation.moodPull(dread).pleasure()).isNegative();

        var manyWeak = Anticipation.anticipate(List.of(
                event("a", Duration.ofDays(30), -0.4, 1.0), event("b", Duration.ofDays(30), -0.4, 1.0),
                event("c", Duration.ofDays(30), -0.4, 1.0), event("d", Duration.ofDays(30), -0.4, 1.0)), NOW, CONFIG);
        var oneWeak = Anticipation.anticipate(List.of(event("a", Duration.ofDays(30), -0.4, 1.0)), NOW, CONFIG);
        assertThat(Anticipation.moodPull(manyWeak).pleasure())
                .isCloseTo(Anticipation.moodPull(oneWeak).pleasure(), within(1e-9));

        assertThat(Anticipation.moodPull(List.of()).pleasure()).isZero();
    }

    @Test
    void anOutcomeSettlesOnlyTheProspectItIsAbout() {
        var prospects = Anticipation.anticipate(List.of(
                event("driving test", Duration.ofDays(1), -0.6, 1.0),
                event("holiday", Duration.ofDays(5), 0.7, 1.0)), NOW, CONFIG);

        assertThat(Anticipation.concerning(prospects, "I passed my driving test!"))
                .extracting(Prospect::name).containsExactly("driving test");
        assertThat(Anticipation.concerning(prospects, "The coffee machine is fixed.")).isEmpty();
        assertThat(Anticipation.concerning(prospects, "They cancelled the HOLIDAY."))
                .extracting(Prospect::name).containsExactly("holiday");
    }
}
