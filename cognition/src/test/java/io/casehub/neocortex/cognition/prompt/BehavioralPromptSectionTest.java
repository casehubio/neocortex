package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognition.gut.GutFeeling;
import io.casehub.neocortex.cognition.gut.GutFeelingParticipant;
import io.casehub.neocortex.cognition.gut.GutValence;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BehavioralPromptSectionTest {

    private InMemoryMindMapStore store;
    private BehavioralPromptSection section;
    private CognitionRenderContext context;

    @BeforeEach
    void setUp() {
        store = new InMemoryMindMapStore();
        section = new BehavioralPromptSection(store);
        context = new CognitionRenderContext("agent1", "t1", null);
    }

    /** A9: an attractor's node name joins two CAPS ids; the prompt describes them, it does not print them. */
    @Test
    void anAttractorIsDescribedNotPrintedAsItsIdentifiers() {
        var sgId = store.createSubgraph(new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("situation_selection-social_threat", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of("caps-node-id", "situation_selection", "dominant-input", "social_threat",
                                   "category", "regulation", "strength", "0.5", "agent-id", "agent1",
                                   "source-count", "3", "source-names", "the insult")), "t1");
        var plain = section.render(context);
        assertThat(plain).doesNotContain("situation_selection").doesNotContain("social_threat").doesNotContain("_");
        var described = new BehavioralPromptSection(store, null, null, null, null, null,
                io.casehub.neocortex.cognition.habit.HabitConfig.defaults(), null,
                Map.of("situation_selection", "keeping away from situations like this",
                       "social_threat", "Public humiliation or being mocked in front of others")::get)
                .render(context);
        assertThat(described).contains("keeping away from situations like this")
                             .contains("public humiliation or being mocked in front of others")
                             .doesNotContain("situation selection");
    }

    @Test
    void anotherAgentsVolumeOfAttractors_doesNotHideThisAgentsOwn() {
        var sgId = store.createSubgraph(new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("completionism", sgId).withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of("caps-node-id", "completionism", "category", "achievement", "strength", "0.9",
                                   "agent-id", "agent1", "source-count", "3")), "t1");
        for (int i = 0; i < 3000; i++) {
            store.addNode(NodeInput.of("other-" + i, sgId).withTraits(Set.of("CapsGenerated"))
                .withProperties(Map.of("caps-node-id", "other", "category", "achievement", "strength", "0.9",
                                       "agent-id", "agent2", "source-count", "3")), "t1");
        }

        assertThat(section.render(context)).isNotNull().containsIgnoringCase("completionism");
    }

    @Test
    void returnsNullWhenNoAttractors() {
        assertThat(section.render(context)).isNull();
    }

    @Test
    void rendersSingleStrongAttractor() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("completionism", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "completionism",
                "category", "achievement",
                "strength", "0.82",
                "agent-id", "agent1",
                "source-count", "14",
                "source-names", "task abandonment, deadline pressure")),
            "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("deeply ingrained");
        assertThat(rendered).contains("completionism");
        assertThat(rendered).contains("task abandonment");
    }

    @Test
    void attractorIsNamedByItsNodeNotByAStrayLabelProperty() {
        // No producer sets "personality-label" (CapsSettler never fills it); the node name is the name.
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("cautious_approach", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "cautious_approach", "category", "approach_avoidance", "strength", "0.82",
                "agent-id", "agent1", "source-count", "3", "source-names", "new places",
                "personality-label", "stale label nobody writes")),
            "t1");

        var rendered = section.render(context);
        assertThat(rendered).contains("cautious approach").doesNotContain("stale label").doesNotContain("cautious_approach");
    }

    @Test
    void anAttractorConsolidationExcludedIsNotShown() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("flight", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "flight", "category", "approach_avoidance", "strength", "0.80",
                "agent-id", "agent1", "source-count", "5", "source-names", "confrontations",
                "prompt-eligible", "true", "prompt-rank", "1")),
            "t1");
        store.addNode(NodeInput.of("approach", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "approach", "category", "approach_avoidance", "strength", "0.70",
                "agent-id", "agent1", "source-count", "5", "source-names", "invitations",
                "prompt-eligible", "false", "prompt-excluded-reason", "competition")),
            "t1");

        var rendered = section.render(context);
        // Fleeing and approaching are rival tendencies; only the one selected is described.
        assertThat(rendered).contains("flight").doesNotContain("approach");
    }

    @Test
    void rendersStrengtheningTrend() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("authority-distrust", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "authority-distrust",
                "category", "social",
                "strength", "0.55",
                "previous-strength", "0.40",
                "agent-id", "agent1",
                "source-count", "6",
                "source-names", "criticism encounters, hierarchical interactions")),
            "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("noticeable");
        assertThat(rendered).contains("strengthening");
    }

    @Test
    void rendersFadingTrend() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("resource-anxiety", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "resource-anxiety",
                "category", "survival",
                "strength", "0.28",
                "previous-strength", "0.45",
                "agent-id", "agent1",
                "source-count", "3",
                "source-names", "early scarcity experiences")),
            "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("emerging");
        assertThat(rendered).contains("fading");
        assertThat(rendered).contains("an emerging").doesNotContain("a emerging");
    }

    @Test
    void omitsTrendWhenStable() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("stable-pattern", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "stable-pattern",
                "category", "social",
                "strength", "0.50",
                "previous-strength", "0.48",
                "agent-id", "agent1",
                "source-count", "5",
                "source-names", "repeated interactions")),
            "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).doesNotContain("strengthening");
        assertThat(rendered).doesNotContain("fading");
    }

    @Test
    void filtersAttractorsBelowThreshold() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("weak-pattern", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "weak-pattern",
                "category", "misc",
                "strength", "0.08",
                "agent-id", "agent1",
                "source-count", "1")),
            "t1");

        assertThat(section.render(context)).isNull();
    }

    @Test
    void rendersAllAboveThresholdAttractors() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        for (int i = 1; i <= 7; i++) {
            store.addNode(NodeInput.of("pattern-" + i, sgId)
                .withTraits(Set.of("CapsGenerated"))
                .withProperties(Map.of(
                    "caps-node-id", "pattern-" + i,
                    "category", "cat",
                    "strength", String.valueOf(0.2 + i * 0.1),
                    "agent-id", "agent1",
                    "source-count", "3")),
                "t1");
        }

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        for (int i = 1; i <= 7; i++) {
            assertThat(rendered).contains("pattern-" + i);
        }
    }

    @Test
    void onlyRendersForRequestingAgent() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("other-agent-pattern", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "other-pattern",
                "category", "social",
                "strength", "0.80",
                "agent-id", "agent2",
                "source-count", "10")),
            "t1");

        assertThat(section.render(context)).isNull();
    }

    @Test
    void rendersWithoutSourceNames() {
        var sgId = store.createSubgraph(
            new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("unnamed-pattern", sgId)
            .withTraits(Set.of("CapsGenerated"))
            .withProperties(Map.of(
                "caps-node-id", "unnamed-pattern",
                "category", "misc",
                "strength", "0.60",
                "agent-id", "agent1",
                "source-count", "4")),
            "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("unnamed-pattern");
        assertThat(rendered).doesNotContain("rooted in");
    }

    private static GutFeelingParticipant stubGutFeeling(
            String agentId, String tenantId, GutFeeling feeling) {
        return new GutFeelingParticipant(null, null) {
            @Override
            public Optional<GutFeeling> currentResult(String aId, String tId) {
                if (agentId.equals(aId) && tenantId.equals(tId)) {return Optional.of(feeling);}
                return Optional.empty();
            }
        };
    }

    @Test
    void nullGutFeelingParticipantRendersNormally() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("pattern", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "pattern",
                                       "category", "misc",
                                       "strength", "0.60",
                                       "agent-id", "agent1",
                                       "source-count", "4")),
                      "t1");

        var sectionWithNull = new BehavioralPromptSection(store, null);
        var rendered        = sectionWithNull.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).doesNotContain("transient");
    }

    @Test
    void rendersGutFeelingAlongsideCrystallized() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("completionism", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "completionism",
                                       "category", "achievement",
                                       "strength", "0.80",
                                       "agent-id", "agent1",
                                       "source-count", "10")),
                      "t1");

        var gutParticipant = stubGutFeeling("agent1", "t1",
                                            new GutFeeling(GutValence.AVOID, 0.6, "past authority criticism"));
        var sectionWithGut = new BehavioralPromptSection(store, gutParticipant);
        var rendered       = sectionWithGut.render(context);

        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("completionism");
        assertThat(rendered).contains("authority criticism");
        assertThat(rendered).contains("transient");
    }

    @Test
    void rendersGutFeelingAloneWhenNoAttractors() {
        var gutParticipant = stubGutFeeling("agent1", "t1",
                                            new GutFeeling(GutValence.CAUTIOUS, 0.4, "uncertain territory"));
        var sectionWithGut = new BehavioralPromptSection(store, gutParticipant);
        var rendered       = sectionWithGut.render(context);

        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("cautious wariness");
        assertThat(rendered).contains("transient");
    }

    @Test
    void rendersApproachValence() {
        var gut = stubGutFeeling("agent1", "t1",
                                 new GutFeeling(GutValence.APPROACH, 0.5, "positive collaboration"));
        var sectionWithGut = new BehavioralPromptSection(store, gut);
        assertThat(sectionWithGut.render(context)).contains("drawn to engage");
    }

    @Test
    void rendersAvoidValence() {
        var gut = stubGutFeeling("agent1", "t1",
                                 new GutFeeling(GutValence.AVOID, 0.7, "past negative encounters"));
        var sectionWithGut = new BehavioralPromptSection(store, gut);
        assertThat(sectionWithGut.render(context)).contains("pulling back");
    }

    @Test
    void activatedDriveSortedBeforeInactiveDespiteLowerStrength() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("strong-inactive", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "strong-inactive",
                                       "category", "achievement",
                                       "strength", "0.90",
                                       "agent-id", "agent1",
                                       "source-count", "10")),
                      "t1");
        store.addNode(NodeInput.of("weak-activated", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "weak-activated",
                                       "category", "social",
                                       "strength", "0.30",
                                       "agent-id", "agent1",
                                       "source-count", "3")),
                      "t1");

        var activatedContext = new CognitionRenderContext("agent1", "t1", null,
                                                          List.of("social"));
        var rendered = section.render(activatedContext);
        assertThat(rendered).isNotNull();
        int activatedPos = rendered.indexOf("weak-activated");
        int inactivePos  = rendered.indexOf("strong-inactive");
        assertThat(activatedPos).isLessThan(inactivePos);
    }

    @Test
    void withinActivatedGroupSortedByStrengthDescending() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("weaker-activated", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "weaker-activated",
                                       "category", "social",
                                       "strength", "0.40",
                                       "agent-id", "agent1",
                                       "source-count", "3")),
                      "t1");
        store.addNode(NodeInput.of("stronger-activated", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "stronger-activated",
                                       "category", "achievement",
                                       "strength", "0.70",
                                       "agent-id", "agent1",
                                       "source-count", "7")),
                      "t1");

        var activatedContext = new CognitionRenderContext("agent1", "t1", null,
                                                          List.of("social", "achievement"));
        var rendered = section.render(activatedContext);
        assertThat(rendered).isNotNull();
        int strongerPos = rendered.indexOf("stronger-activated");
        int weakerPos   = rendered.indexOf("weaker-activated");
        assertThat(strongerPos).isLessThan(weakerPos);
    }

    @Test
    void noActivatedDrivesFallsBackToStrengthOrdering() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("weaker", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "weaker",
                                       "category", "social",
                                       "strength", "0.30",
                                       "agent-id", "agent1",
                                       "source-count", "3")),
                      "t1");
        store.addNode(NodeInput.of("stronger", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "stronger",
                                       "category", "achievement",
                                       "strength", "0.80",
                                       "agent-id", "agent1",
                                       "source-count", "8")),
                      "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        int strongerPos = rendered.indexOf("stronger");
        int weakerPos   = rendered.indexOf("weaker");
        assertThat(strongerPos).isLessThan(weakerPos);
    }

    @Test
    void activatedDriveSortsBeforeInactiveRegardlessOfCount() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        for (int i = 1; i <= 6; i++) {
            store.addNode(NodeInput.of("inactive-" + i, sgId)
                                   .withTraits(Set.of("CapsGenerated"))
                                   .withProperties(Map.of(
                                           "caps-node-id", "inactive-" + i,
                                           "category", "achievement",
                                           "strength", String.valueOf(0.3 + i * 0.1),
                                           "agent-id", "agent1",
                                           "source-count", "3")),
                          "t1");
        }
        store.addNode(NodeInput.of("activated-low", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "activated-low",
                                       "category", "social",
                                       "strength", "0.15",
                                       "agent-id", "agent1",
                                       "source-count", "1")),
                      "t1");

        var activatedContext = new CognitionRenderContext("agent1", "t1", null,
                                                          List.of("social"));
        var rendered = section.render(activatedContext);
        assertThat(rendered).isNotNull();
        assertThat(rendered).contains("activated-low");
        int activatedPos = rendered.indexOf("activated-low");
        int firstInactivePos = rendered.indexOf("inactive-");
        assertThat(activatedPos).isLessThan(firstInactivePos);
    }


    @Test
    void rendersMidTierApproachAvoidancePair() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("co_regulation", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "co_regulation",
                                       "category", "social",
                                       "strength", "0.868",
                                       "agent-id", "agent1",
                                       "source-count", "12")),
                      "t1");
        store.addNode(NodeInput.of("cautious_approach", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "cautious_approach",
                                       "category", "social",
                                       "strength", "0.788",
                                       "agent-id", "agent1",
                                       "source-count", "9")),
                      "t1");
        store.addNode(NodeInput.of("proximity_seek", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "proximity_seek",
                                       "category", "social",
                                       "strength", "0.650",
                                       "agent-id", "agent1",
                                       "source-count", "7")),
                      "t1");
        store.addNode(NodeInput.of("withdraw", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw",
                                       "category", "approach_avoidance",
                                       "strength", "0.635",
                                       "agent-id", "agent1",
                                       "source-count", "6")),
                      "t1");
        store.addNode(NodeInput.of("emotional_regulation", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "emotional_regulation",
                                       "category", "coping",
                                       "strength", "0.720",
                                       "agent-id", "agent1",
                                       "source-count", "8")),
                      "t1");
        store.addNode(NodeInput.of("hypervigilance", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "hypervigilance",
                                       "category", "threat",
                                       "strength", "0.710",
                                       "agent-id", "agent1",
                                       "source-count", "8")),
                      "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered)
                .as("Mid-tier approach-avoidance attractors must not be dropped")
                .contains("withdraw")
                .contains("proximity seek");
        assertThat(rendered)
                .as("All six above-threshold attractors should render")
                .contains("co regulation")
                .contains("cautious approach")
                .contains("emotional regulation")
                .contains("hypervigilance");
    }

    @Test
    void rendersOscillationAttractorAsTension() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdrawal-oscillation", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw",
                                       "category", "approach_avoidance",
                                       "strength", "0.65",
                                       "agent-id", "agent1",
                                       "source-count", "5",
                                       "source-names", "social exclusion, public criticism",
                                       "convergence-type", "oscillation")),
                      "t1");

        var rendered = section.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered)
                .as("Oscillation attractor should be framed as tension, not stable tendency")
                .contains("competing")
                .contains("ambivalence");
        assertThat(rendered)
                .as("Should NOT use 'deeply ingrained' or 'noticeable' labels for oscillation")
                .doesNotContain("deeply ingrained")
                .doesNotContain("noticeable")
                .doesNotContain("emerging");
    }


    @Test
    void habitAutomatic_whenHighReliability() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("freeze-physical_threat", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "freeze", "category", "conflict",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "physical_threat",
                                       "situation-fingerprint", "physical_threat:0.80|powerlessness:0.55")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("physical_threat", 0.80, "powerlessness", 0.60)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("without thinking");
        assertThat(rendered).containsIgnoringCase("freeze");
    }

    @Test
    void habitPullToward_whenModerateReliability() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("freeze-physical_threat", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "freeze", "category", "conflict",
                                       "strength", "0.75", "agent-id", "agent1",
                                       "source-count", "8", "dominant-input", "physical_threat",
                                       "situation-fingerprint", "physical_threat:0.80|powerlessness:0.55")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("physical_threat", 0.75, "rejection", 0.40)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("familiar pull");
    }

    @Test
    void noHabit_whenHighArousal() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("freeze-physical_threat", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "freeze", "category", "conflict",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "physical_threat",
                                       "situation-fingerprint", "physical_threat:0.80")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("physical_threat", 0.80)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.9, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        if (rendered != null) {
            assertThat(rendered).doesNotContainIgnoringCase("without thinking");
            assertThat(rendered).doesNotContainIgnoringCase("familiar pull");
        }
    }

    @Test
    void habitDisabled_noHabitRendering() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("freeze-physical_threat", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "freeze", "category", "conflict",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "physical_threat",
                                       "prompt-eligible", "true",
                                       "situation-fingerprint", "physical_threat:0.80")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("physical_threat", 0.80)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       io.casehub.neocortex.cognition.habit.HabitConfig.defaults());

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).doesNotContainIgnoringCase("without thinking");
        assertThat(rendered).containsIgnoringCase("deeply ingrained");
    }

    @Test
    void habitDeduplication_habitFramingTakesPrecedence() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("freeze-physical_threat", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "freeze", "category", "conflict",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "physical_threat",
                                       "prompt-eligible", "true",
                                       "situation-fingerprint", "physical_threat:0.80|powerlessness:0.55")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("physical_threat", 0.80, "powerlessness", 0.60)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("without thinking");
        assertThat(rendered).doesNotContainIgnoringCase("deeply ingrained");
    }

    @Test
    void intentionOfAnotherAgent_orWithNoOwner_doesNotReplaceThisAgentsBehaviour() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "social_evaluation",
                                       "situation-fingerprint", "social_evaluation:0.80|rejection:0.40")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("be-more-assertive", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active", "agent-id", "agent2",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "address the concern directly")),
                      "t1");

        store.addNode(NodeInput.of("be-bolder", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "address the concern directly")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80, "rejection", 0.45)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).doesNotContainIgnoringCase("address the concern directly");
    }

    @Test
    void intentionOverride_automaticBand_replacesHabitFraming() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "social_evaluation",
                                       "situation-fingerprint", "social_evaluation:0.80|rejection:0.40")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("be-more-assertive", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active", "agent-id", "agent1",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "address the concern directly")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80, "rejection", 0.45)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("strong automatic pull");
        assertThat(rendered).containsIgnoringCase("withdraw");
        assertThat(rendered).containsIgnoringCase("address the concern directly");
        assertThat(rendered).containsIgnoringCase("takes effort");
        assertThat(rendered).doesNotContainIgnoringCase("without thinking");
    }

    @Test
    void intentionOverride_pullBand_usesModerateFraming() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.75", "agent-id", "agent1",
                                       "source-count", "8", "dominant-input", "social_evaluation",
                                       "situation-fingerprint", "social_evaluation:0.80|rejection:0.40")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("be-more-assertive", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active", "agent-id", "agent1",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "address the concern directly")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.75, "rejection", 0.40)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("kicks in");
        assertThat(rendered).doesNotContainIgnoringCase("takes effort");
        assertThat(rendered).doesNotContainIgnoringCase("without thinking");
    }

    @Test
    void intentionNotApplied_whenGoalCompleted() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "social_evaluation",
                                       "situation-fingerprint", "social_evaluation:0.80|rejection:0.40")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("be-more-assertive", goalSgId)
                               .withProperties(Map.of(
                                       "status", "completed",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "address the concern directly")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80, "rejection", 0.45)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("without thinking");
        assertThat(rendered).doesNotContainIgnoringCase("committed");
    }

    @Test
    void intentionNotApplied_whenGoalAbandoned() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "social_evaluation",
                                       "situation-fingerprint", "social_evaluation:0.80")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("abandoned-goal", goalSgId)
                               .withProperties(Map.of(
                                       "status", "abandoned",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "address the concern directly")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("without thinking");
        assertThat(rendered).doesNotContainIgnoringCase("committed");
    }


    @Test
    void intentionSkipped_whenReplaceMissing() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "social_evaluation",
                                       "situation-fingerprint", "social_evaluation:0.80")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("incomplete-goal", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active", "agent-id", "agent1",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("without thinking");
        assertThat(rendered).doesNotContainIgnoringCase("committed");
    }

    @Test
    void intentionMatches_withPipeDelimitedTrigger() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("withdraw-rejection", behavioralSgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "withdraw", "category", "approach_avoidance",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "15", "dominant-input", "rejection",
                                       "situation-fingerprint", "rejection:0.80")),
                      "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        store.addNode(NodeInput.of("stay-engaged", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active", "agent-id", "agent1",
                                       "intention-trigger", "social_evaluation|rejection|criticism",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "stay present and listen")),
                      "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("rejection", 0.80)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("stay present and listen");
    }

    @Test
    void intentionDerived_fromBlocksEdge() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        var behavioralNodeId = store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                                                      .withTraits(Set.of("CapsGenerated"))
                                                      .withProperties(Map.of(
                                                              "caps-node-id", "withdraw", "category", "approach_avoidance",
                                                              "strength", "0.85", "agent-id", "agent1",
                                                              "source-count", "15", "dominant-input", "social_evaluation",
                                                              "situation-fingerprint", "social_evaluation:0.80|rejection:0.40")),
                                             "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");
        var goalNodeId = store.addNode(NodeInput.of("respond constructively to criticism", goalSgId)
                                                .withProperties(Map.of("status", "active", "agent-id", "agent1")),
                                       "t1");

        store.addEdge(io.casehub.neocortex.mindmap.EdgeInput.of(goalNodeId, behavioralNodeId, "blocks"), "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80, "rejection", 0.45)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("respond constructively to criticism");
        assertThat(rendered).containsIgnoringCase("withdraw");
        assertThat(rendered).doesNotContainIgnoringCase("without thinking");
    }

    @Test
    void explicitIntention_overridesGraphDerived() {
        var behavioralSgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        var behavioralNodeId = store.addNode(NodeInput.of("withdraw-social_evaluation", behavioralSgId)
                                                      .withTraits(Set.of("CapsGenerated"))
                                                      .withProperties(Map.of(
                                                              "caps-node-id", "withdraw", "category", "approach_avoidance",
                                                              "strength", "0.85", "agent-id", "agent1",
                                                              "source-count", "15", "dominant-input", "social_evaluation",
                                                              "situation-fingerprint", "social_evaluation:0.80")),
                                             "t1");

        var goalSgId = store.createSubgraph(
                new SubgraphInput("Goals", SubgraphTypes.GOAL, null), "t1");

        store.addNode(NodeInput.of("explicit-goal", goalSgId)
                               .withProperties(Map.of(
                                       "status", "active", "agent-id", "agent1",
                                       "intention-trigger", "social_evaluation",
                                       "intention-suppress", "withdraw",
                                       "intention-replace", "speak up clearly")),
                      "t1");

        var blockerGoalId = store.addNode(NodeInput.of("graph-derived goal description", goalSgId)
                                                   .withProperties(Map.of("status", "active", "agent-id", "agent1")),
                                          "t1");
        store.addEdge(io.casehub.neocortex.mindmap.EdgeInput.of(blockerGoalId, behavioralNodeId, "blocks"), "t1");

        var habitSection = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("social_evaluation", 0.80)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15));

        var rendered = habitSection.render(context);
        assertThat(rendered).isNotNull();
        assertThat(rendered).containsIgnoringCase("speak up clearly");
        assertThat(rendered).doesNotContain("graph-derived goal description");
    }


    @Test
    void perAgentHabitDefaults_overridesGlobalConfig() {
        var sgId = store.createSubgraph(
                new SubgraphInput("Behavioral", SubgraphTypes.BEHAVIORAL, null), "t1");
        store.addNode(NodeInput.of("freeze-physical_threat", sgId)
                               .withTraits(Set.of("CapsGenerated"))
                               .withProperties(Map.of(
                                       "caps-node-id", "freeze", "category", "conflict",
                                       "strength", "0.85", "agent-id", "agent1",
                                       "source-count", "4", "dominant-input", "physical_threat",
                                       "situation-fingerprint", "physical_threat:0.80|powerlessness:0.55")),
                      "t1");

        // Global config has threshold 10 — with only 4 sources, reliability is too low for the habit path.
        // Per-agent override lowers threshold to 3, making 4 sources sufficient.
        var globalConfig     = new io.casehub.neocortex.cognition.habit.HabitConfig(true, 10, 0.3, 0.3, 0.7, 0.3, 0.15);
        var perAgentOverride = new io.casehub.neocortex.cognitive.index.HabitDefaults(3, null, null, null);

        var withoutOverride = new BehavioralPromptSection(store, null, null,
                                                          (a, t) -> Optional.of(Map.of("physical_threat", 0.80, "powerlessness", 0.60)),
                                                          (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                          () -> Map.of(),
                                                          globalConfig);

        var withOverride = new BehavioralPromptSection(store, null, null,
                                                       (a, t) -> Optional.of(Map.of("physical_threat", 0.80, "powerlessness", 0.60)),
                                                       (a, t) -> Optional.of(new io.casehub.neocortex.cognition.habit.ArousalContext(0.1, 0.1)),
                                                       () -> Map.of(),
                                                       globalConfig,
                                                       (a, t) -> perAgentOverride);

        var withoutResult = withoutOverride.render(context);
        var withResult    = withOverride.render(context);

        // Without override: 4/10 experience depth too low for automatic framing
        if (withoutResult != null) {
            assertThat(withoutResult).doesNotContainIgnoringCase("without thinking");
        }
        // With override: 4/3 is capped at 1.0, so automatic framing should appear
        assertThat(withResult).isNotNull();
        assertThat(withResult).containsIgnoringCase("without thinking");
    }
}
