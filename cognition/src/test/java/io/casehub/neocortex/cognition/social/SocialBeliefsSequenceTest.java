package io.casehub.neocortex.cognition.social;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodTestClocks;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.mindmap.intelligence.tom.BehaviorType;
import io.casehub.neocortex.social.inference.GameSetup;
import io.casehub.neocortex.social.inference.InMemorySocialInference;
import io.casehub.neocortex.social.inference.InferenceBias;
import io.casehub.neocortex.social.inference.InferenceParameters;
import io.casehub.neocortex.social.inference.ObserverKnowledge;
import io.casehub.neocortex.social.inference.SocialEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A faithful player over four rounds: one ally who defends her and then turns, one player who
 * accuses her throughout, and a room that slowly comes round to suspecting her.
 */
class SocialBeliefsSequenceTest {

    private static final String TENANT = "game";
    private static final List<String> PLAYERS = List.of("Alice", "Bob", "Carol", "Dan", "Eve", "Fred", "Gina", "Hal");
    private static final GameSetup SETUP = new GameSetup(PLAYERS, 2);

    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-11-01T09:00:00Z");
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }

    private TestClock clock;
    private MoodOrchestrator mood;
    private CognitionCore core;
    private long time;
    private final List<String> readings = new ArrayList<>();

    @BeforeEach
    void setUp() {
        clock = new TestClock();
        mood = MoodTestClocks.create(MoodConfig.defaults(), clock);
        core = build(CognitionConfig.none().with("mood", true).with("socialInference", true));
    }

    private CognitionCore build(CognitionConfig config) {
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        var hygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {return KnowledgeGapSummary.empty();}
        };
        return CognitivePipelineBuilder.create(mood, drives).memoryHygiene(hygiene).config(config)
                                       .socialInference(new InMemorySocialInference()).build();
    }

    private void sees(String agent, SocialEvent event) {
        core.socialBeliefs().witness(agent, event, (who, behavior, threat) -> readings.add(who + ":" + behavior));
    }

    /** One round as Alice sees it. Dan stands by her for three rounds and turns in the fourth. */
    private void round(String observer, int round) {
        if (round <= 3) {
            sees(observer, SocialEvent.defended(round, time++, "Dan", "Alice"));
            sees(observer, SocialEvent.voted(round, time++, "Dan", "Bob"));
            sees(observer, SocialEvent.voted(round, time++, "Alice", "Bob"));
        } else {
            sees(observer, SocialEvent.accused(round, time++, "Dan", "Alice"));
            sees(observer, SocialEvent.voted(round, time++, "Dan", "Alice"));
        }
        sees(observer, SocialEvent.accused(round, time++, "Bob", "Alice"));
        sees(observer, SocialEvent.voted(round, time++, "Bob", "Alice"));
        if (round >= 2) {sees(observer, SocialEvent.voted(round, time++, "Carol", "Alice"));}
        clock.now = clock.now.plus(Duration.ofHours(6));
        core.tick(observer, TENANT, null, (a, t) -> Set.of(), null, null, null);
    }

    private String prompt(String agent) {
        var ctx = new CognitionRenderContext(agent, TENANT, null);
        return core.promptSections(agent, TENANT).stream().map(s -> s.render(ctx))
                   .filter(java.util.Objects::nonNull).collect(Collectors.joining(" "));
    }

    @Test
    void suspicionBuildsAcrossRoundsAndIsFeltAndDescribed() {
        assertThat(core.enabledButUnwired()).doesNotContain("socialInference");
        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());

        double previous = 0;
        for (int r = 1; r <= 3; r++) {
            round("Alice", r);
            var position = social.position("Alice");
            assertThat(position.exposureFelt()).as("round " + r).isGreaterThan(previous);
            assertThat(position.betrayalFelt()).isZero();
            previous = position.exposureFelt();
        }
        assertThat(social.capsInputs("Alice")).containsKey("social_threat").doesNotContainKey("betrayal");
        assertThat(social.trust("Alice", "Dan").orElseThrow()).as("an ally earns trust").isGreaterThan(0.65);
        assertThat(mood.currentMood("Alice", TENANT).orElseThrow().pleasure())
                .as("being suspected weighs on mood").isNegative();
        assertThat(readings).as("what people did is also a reading of them").contains("Dan:" + BehaviorType.APPROACH);

        String text = prompt("Alice");
        assertThat(text).contains("You think Bob is likely a traitor")
                        .contains("Carol seems to suspect you strongly")
                        .doesNotContain("turned on you");
        assertThat(text).doesNotContainPattern("\\d\\.\\d");
        assertThat(text.toLowerCase()).doesNotContain("you should").doesNotContain("you must").doesNotContain("vote for");
    }

    @Test
    void anAllyTurningIsABetrayalForARoundAndCostsTrustForLonger() {
        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        for (int r = 1; r <= 3; r++) {round("Alice", r);}
        double trusted = social.trust("Alice", "Dan").orElseThrow();

        round("Alice", 4);
        assertThat(social.position("Alice").betrayalFelt()).isGreaterThan(0.3);
        assertThat(social.capsInputs("Alice")).containsKey("betrayal");
        assertThat(social.trust("Alice", "Dan").orElseThrow()).isLessThan(trusted - 0.3);
        assertThat(prompt("Alice")).contains("Dan had been on your side and has turned on you.");

        // Two rounds on with nothing more from Dan: the sting has gone, the lost trust has not.
        sees("Alice", SocialEvent.voted(6, time++, "Bob", "Alice"));
        core.tick("Alice", TENANT, null, (a, t) -> Set.of(), null, null, null);
        assertThat(social.position("Alice").betrayalFelt()).isZero();
        assertThat(social.capsInputs("Alice")).doesNotContainKey("betrayal");
        assertThat(social.trust("Alice", "Dan").orElseThrow()).isLessThan(0.5);
        assertThat(prompt("Alice")).doesNotContain("turned on you");
    }

    @Test
    void aSavedGameCanBePlayedOnTwoWays() {
        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        for (int r = 1; r <= 3; r++) {round("Alice", r);}
        var saved = social.snapshot("Alice");
        double trusted = social.trust("Alice", "Dan").orElseThrow();

        round("Alice", 4);                       // Dan turns
        double afterBetrayal = social.trust("Alice", "Dan").orElseThrow();
        assertThat(afterBetrayal).isLessThan(trusted - 0.3);

        social.restore("Alice", saved);          // back to the end of round three
        assertThat(social.position("Alice")).isNull();
        sees("Alice", SocialEvent.defended(4, time++, "Dan", "Alice"));
        core.tick("Alice", TENANT, null, (a, t) -> Set.of(), null, null, null);
        assertThat(social.trust("Alice", "Dan").orElseThrow()).isGreaterThan(trusted);
        assertThat(social.position("Alice").betrayalFelt()).isZero();
        assertThat(prompt("Alice")).doesNotContain("turned on you");
    }

    @Test
    void theAppraisalIsToldWhereTheAgentStandsWhenSomethingHappens() {
        var seen = new java.util.concurrent.atomic.AtomicReference<String>();
        io.casehub.neocortex.cognition.appraisal.AppraisalStrategy strategy = ctx -> {
            seen.set(ctx.standingContext());
            return new io.casehub.neocortex.cognition.appraisal.AppraisalResult(List.of(), List.of(), null, null, java.util.Map.of());
        };
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        var hygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {return KnowledgeGapSummary.empty();}
        };
        core = CognitivePipelineBuilder.create(mood, drives).memoryHygiene(hygiene)
                .config(CognitionConfig.none().with("mood", true).with("appraisal", true).with("socialInference", true))
                .appraisal(strategy, new io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy())
                .socialInference(new InMemorySocialInference()).build();
        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        for (int r = 1; r <= 4; r++) {round("Alice", r);}
        assertThat(seen.get()).as("no observation, no appraisal").isNull();

        core.tick("Alice", TENANT, null, (a, t) -> Set.of(), "Dan will not meet your eye at breakfast.", "Dan", null);
        assertThat(seen.get()).contains("Dan had been on your side and has turned on you")
                              .contains("Carol seems to suspect you");
    }

    @Test
    void twoPlayersWatchingTheSameEventsHoldTheirOwnPositions() {
        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        social.register("Bob", SETUP, ObserverKnowledge.traitor("Bob", Set.of("Bob", "Carol")), InferenceParameters.defaults());
        for (int r = 1; r <= 3; r++) {
            long start = time;
            round("Alice", r);
            time = start;
            round("Bob", r);
        }
        // Bob has been voted against by two people for three rounds and has something to hide.
        assertThat(social.position("Bob").exposureFelt())
                .isNotEqualTo(social.position("Alice").exposureFelt()).isGreaterThan(0.3);
        assertThat(social.position("Bob").beliefs().pTraitor("Alice")).isZero();
        assertThat(social.position("Alice").beliefs().pTraitor("Bob")).isGreaterThan(0.5);
        assertThat(prompt("Bob")).contains("You know Carol is a traitor.").doesNotContain("Carol seems to suspect you");
        assertThat(prompt("Alice")).doesNotContain("You know");
    }

    @Test
    void anUnregisteredAgentAndAnAgentWithTheFlagOffAreUntouched() {
        core.tick("Eve", TENANT, null, (a, t) -> Set.of(), null, null, null);
        assertThat(core.socialBeliefs().position("Eve")).isNull();
        assertThat(prompt("Eve")).doesNotContain("traitor").doesNotContain("suspect");

        core = build(CognitionConfig.none().with("mood", true));
        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), InferenceParameters.defaults());
        for (int r = 1; r <= 3; r++) {round("Alice", r);}
        assertThat(social.position("Alice")).isNull();
        assertThat(social.capsInputs("Alice")).isEmpty();
        assertThat(social.trust("Alice", "Dan")).isEmpty();
        assertThat(prompt("Alice")).doesNotContain("traitor");
    }

    @Test
    void aSuspiciousPersonalityReadsTheSameEvidenceAsStrongerGroundsForSuspicion() {
        InferenceBias neutral = SocialBiasDerivation.derive(List.of());
        assertThat(neutral).isEqualTo(InferenceBias.HUMAN_DEFAULT);

        var suspicious = List.of(new PersonalityFacet(PersonalityFacet.SUSPICIOUSNESS, 0.95, "test"));
        var trusting = List.of(new PersonalityFacet(PersonalityFacet.SUSPICIOUSNESS, 0.1, "test"));
        assertThat(SocialBiasDerivation.derive(suspicious).suspicion()).isGreaterThan(0.8);
        assertThat(SocialBiasDerivation.derive(suspicious).truthBias()).isLessThan(0.05);
        assertThat(SocialBiasDerivation.derive(trusting).suspicion()).isZero();
        assertThat(SocialBiasDerivation.derive(trusting).truthBias()).isGreaterThan(neutral.truthBias());

        var social = core.socialBeliefs();
        social.register("Alice", SETUP, ObserverKnowledge.faithful("Alice"), SocialBiasDerivation.parameters(suspicious));
        social.register("Eve", SETUP, ObserverKnowledge.faithful("Eve"), SocialBiasDerivation.parameters(trusting));
        for (String who : List.of("Alice", "Eve")) {
            time = 0;
            sees(who, SocialEvent.accused(1, time++, "Bob", "Dan"));
            sees(who, SocialEvent.voted(1, time++, "Bob", "Dan"));
            sees(who, SocialEvent.accused(1, time++, "Bob", "Fred"));
            core.tick(who, TENANT, null, (a, t) -> Set.of(), null, null, null);
        }
        assertThat(social.position("Alice").beliefs().pTraitor("Bob"))
                .isGreaterThan(social.position("Eve").beliefs().pTraitor("Bob"));
    }
}
