package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer;
import io.casehub.neocortex.mindmap.intelligence.InformationGapDetector;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * What {@code CognitionCoreFactory} (and, where named, {@code CognitivePipelineBuilder}) passes on to the core it
 * builds, one host setting at a time: each test gives the host one bean or property and checks its effect on the
 * built core. Scripted model, in-memory stores, simulated clock.
 */
class FactoryWiringTest {

    /** A host with its own curiosity drive, whose deprivation bias is {@code bias} for every agent. */
    private static FlowHost hostWithCuriosityBias(double bias) {
        return new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all(), false, h -> {
            var computer = new CuriosityChannelComputer();
            h.beans.put(CuriosityChannelComputer.class, computer)
                   .put(CuriosityDrive.class, new CuriosityDrive(new InformationGapDetector(h.mindMap), computer, bias));
        }, f -> {});
    }

    /** One half-known, connected node: a gap the curiosity drive finds on every tick. */
    private static void halfKnownConcept(FlowHost h) {
        var sg = h.mindMap.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "concepts", io.casehub.neocortex.mindmap.SubgraphTypes.CONCEPT, null), TENANT);
        var a = h.mindMap.addNode(io.casehub.neocortex.mindmap.NodeInput.of("the sealed room", sg)
                .withConfidence(io.casehub.neocortex.cognitive.Confidence.inferred(0.4, FlowHost.START))
                .withProperty("agent-id", AVA), TENANT);
        var b = h.mindMap.addNode(io.casehub.neocortex.mindmap.NodeInput.of("the east wing", sg)
                .withConfidence(io.casehub.neocortex.cognitive.Confidence.stated(0.9, FlowHost.START))
                .withProperty("agent-id", AVA), TENANT);
        h.mindMap.addEdge(io.casehub.neocortex.mindmap.EdgeInput.of(a, b, "relates-to"), TENANT);
    }

    /** The rendered text of the named section class for the agent (sections are "Class#n: text" blocks), or null. */
    static String section(FlowHost h, String agent, String sectionClass) {
        return java.util.Arrays.stream(PipelineFlowTest.render(h, agent, null).split("\\n(?=\\w+#\\d+: )"))
                               .filter(block -> block.startsWith(sectionClass + "#")).findFirst().orElse(null);
    }

    private static String curiositySection(FlowHost h) {
        return section(h, AVA, "CuriosityPromptSection");
    }

    /**
     * W7: the curiosity section reads the channel the drive computed with its own deprivation bias. A host whose
     * drive is fully deprivation-biased gets the deprivation wording; one whose drive is not gets the interest
     * wording. (The factory used to pass a bias of 0.0 to the section whatever the drive's was.)
     */
    @Test
    void theCuriositySectionUsesTheDrivesOwnDeprivationBias() {
        var deprived = hostWithCuriosityBias(1.0);
        halfKnownConcept(deprived);
        deprived.step(AVA, Duration.ofMinutes(20), null, null, null);
        var interested = hostWithCuriosityBias(0.0);
        halfKnownConcept(interested);
        interested.step(AVA, Duration.ofMinutes(20), null, null, null);

        assertThat(deprived.beans.get(CuriosityDrive.class).lastChannel(AVA).hedonic())
                .isEqualTo(io.casehub.neocortex.cognition.drive.CuriosityChannel.HedonicType.D_TYPE);
        assertThat(curiositySection(deprived)).as("drive bias 1.0").contains("won't leave you alone");
        assertThat(curiositySection(interested)).as("drive bias 0.0").contains("catches your interest");
    }

    /** Forty old experiences for the agent, consolidated, then two months pass: hygiene has memories to score. */
    private static void oldConsolidatedExperiences(FlowHost h, String agent) {
        for (int i = 0; i < 40; i++) {
            h.clock.advance(Duration.ofMinutes(10));
            h.memory.store(io.casehub.neocortex.memory.MemoryInput.of(
                    io.casehub.neocortex.memory.Subject.of("agent", agent),
                    io.casehub.neocortex.memory.experience.ExperienceEvents.DOMAIN, TENANT, "Sam said thing " + i)
                    .withAttributes(java.util.Map.of("event-type", "observation", "subject", "sam")));
        }
        var consolidation = io.casehub.neocortex.mindmap.intelligence.consolidation.CognitionConsolidationAccess
                .experienceConsolidation(h.memory, h.mindMap);
        consolidation.setClock(h.clock);
        consolidation.beginTick();
        consolidation.run(TENANT, java.util.List.of());
        h.clock.advance(Duration.ofDays(60));
    }

    /**
     * W9b: the factory's tenant gap summary (what hygiene adaptation tunes the retention threshold from) is the
     * sum over every pipeline the factory built, each with its own hygiene orchestrator.
     */
    @Test
    void theFactorysGapSummaryAddsUpEveryPipelineItBuilt() {
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all());
        var second = h.beans.factory.create(CognitionConfig.all());
        assertThat(second.memoryHygiene()).isNotNull().isNotSameAs(h.core.memoryHygiene());
        oldConsolidatedExperiences(h, AVA);
        oldConsolidatedExperiences(h, FlowHost.BEN);

        h.core.memoryHygiene().tick(AVA, TENANT);
        second.memoryHygiene().tick(FlowHost.BEN, TENANT);

        int first = h.core.memoryHygiene().tenantGapSummary(TENANT).totalScored();
        int other = second.memoryHygiene().tenantGapSummary(TENANT).totalScored();
        assertThat(first).as("the first pipeline scored memories").isPositive();
        assertThat(other).as("the second pipeline scored memories").isPositive();
        assertThat(h.beans.factory.tenantGapSummary(TENANT).totalScored()).isEqualTo(first + other);
    }

    // ------------------------------------------------------------------ proactive regulation (opt-in)

    /** Sets a configuration-injected field of the factory, as the container does from the property. */
    static void property(io.casehub.neocortex.cognition.core.CognitionCoreFactory factory, String field, Object value) {
        try {
            var f = io.casehub.neocortex.cognition.core.CognitionCoreFactory.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(factory, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A regulation episode of the agent's at {@code location} that did not work at all, recorded just now. */
    private static void failedRegulationAt(FlowHost h, String agent, String location) {
        var sg = h.mindMap.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "cognitive", io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE, null), TENANT);
        h.mindMap.addNode(io.casehub.neocortex.mindmap.NodeInput.of("emotion-regulation", sg)
                .withProvenance("emotion-regulation")
                .withProperties(java.util.Map.of(
                        "cognitiveKind", "emotion-regulation-result", "agent-id", agent,
                        "timestamp", h.clock.instant().toString(), "effectiveness", "0.0",
                        "regulationLocation", location, "dominantEmotionType", "FEAR")), TENANT);
    }

    /** Two ticks at {@code location}; the names of the goals proposed for the agent after them. */
    private static java.util.List<String> goalsAfterTicksAt(FlowHost h, String agent, String location) {
        for (int i = 0; i < 2; i++) {
            h.clock.advance(Duration.ofMinutes(1));
            h.core.tick(agent, TENANT, h.descriptors.get(agent), (a, t) -> java.util.Set.of(), null, null,
                        new io.casehub.neocortex.cognition.regulation.RegulationContext(location, null, null));
        }
        return h.core.goals().currentProposals(agent, TENANT).orElse(java.util.List.of()).stream()
                .map(io.casehub.neocortex.cognition.goal.DriveGoalProposal::goalName).toList();
    }

    private static boolean live(FlowHost h, String capability) {
        return h.core.capabilityManifest().stream().anyMatch(c -> c.name().equals(capability) && c.live());
    }

    /**
     * W10: with {@code casehub.cognition.proactive-regulation.enabled=true} the factory-built core reports
     * proactive regulation live and the participant acts: a tick at a place where regulation failed proposes
     * avoiding it. Without the property (the default) it does neither.
     */
    @Test
    void theFactoryWiresProactiveRegulationWhenThePropertyIsOn() {
        var on = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all(), false, h -> {}, f -> {
            property(f, "proactiveRegulationEnabled", true);
            property(f, "proactiveRegulationMode", "LOCATION_AND_AGENTS");
            property(f, "proactiveRegulationDecay", "PT24H");
        });
        failedRegulationAt(on, AVA, "cellar");
        assertThat(live(on, "proactive-regulation")).as("manifest, property on").isTrue();
        assertThat(goalsAfterTicksAt(on, AVA, "cellar")).as("goals, property on").contains("proactive-avoidance-cellar-fear");

        var off = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all());
        failedRegulationAt(off, AVA, "cellar");
        assertThat(live(off, "proactive-regulation")).as("manifest, property off").isFalse();
        assertThat(goalsAfterTicksAt(off, AVA, "cellar")).as("goals, property off").doesNotContain("proactive-avoidance-cellar-fear");
    }

    /** W10b: a host that calls the builder's {@code proactiveRegulation(...)} gets the participant, and it acts. */
    @Test
    void theBuilderWiresProactiveRegulationWhenTheHostOptsIn() {
        var h = new FlowHost(FlowHost.Path.BUILDER, CognitionConfig.all());
        failedRegulationAt(h, AVA, "cellar");
        assertThat(live(h, "proactive-regulation")).as("manifest").isTrue();
        assertThat(goalsAfterTicksAt(h, AVA, "cellar")).contains("proactive-avoidance-cellar-fear");
    }

    // ------------------------------------------------------------------ per-subsystem switches from configuration

    /**
     * W12: {@code casehub.cognition.subsystem.<name>.enabled} switches a subsystem of the configuration the host
     * starts from, both ways, and the core the factory builds from the result follows it: with appraisal switched
     * off an insult is not appraised, and with only mood switched on over {@code none()} mood is the one subsystem.
     */
    @Test
    void configuredSubsystemSwitchesTakeEffectOnTheFactoryBuiltCore() {
        String off = io.casehub.neocortex.cognition.core.CognitionCoreFactory.SUBSYSTEM_PROPERTY_PREFIX + "appraisal.enabled";
        String on = io.casehub.neocortex.cognition.core.CognitionCoreFactory.SUBSYSTEM_PROPERTY_PREFIX + "mood.enabled";
        assertThat(off).isEqualTo("casehub.cognition.subsystem.appraisal.enabled");
        System.setProperty(off, "false");
        System.setProperty(on, "true");
        try {
            var config = io.casehub.neocortex.cognition.core.CognitionCoreFactory.withConfiguredOverrides(CognitionConfig.all());
            assertThat(config.appraisalEnabled()).as("appraisal switched off").isFalse();
            assertThat(config.regulationEnabled()).as("a subsystem with no property keeps its value").isTrue();
            assertThat(io.casehub.neocortex.cognition.core.CognitionCoreFactory.withConfiguredOverrides(CognitionConfig.none())
                               .enabledSubsystems())
                    .as("mood switched on over none()").containsExactly(CognitionConfig.Subsystem.MOOD);

            var h = new FlowHost(FlowHost.Path.FACTORY, config);
            h.step(AVA, Duration.ofMinutes(20), "aversive", "Mara mocked you in front of everyone", "mara");
            assertThat(live(h, "appraisal")).as("manifest").isFalse();
            assertThat(h.model.prompts("appraisal")).as("appraisal calls to the model").isEmpty();
        } finally {
            System.clearProperty(off);
            System.clearProperty(on);
        }
        // Without the properties the same arc is appraised (the switch, not the harness, silenced it).
        var h = new FlowHost(FlowHost.Path.FACTORY,
                             io.casehub.neocortex.cognition.core.CognitionCoreFactory.withConfiguredOverrides(CognitionConfig.all()));
        h.step(AVA, Duration.ofMinutes(20), "aversive", "Mara mocked you in front of everyone", "mara");
        assertThat(h.model.prompts("appraisal")).as("appraisal calls with no switch set").isNotEmpty();
    }

    // ------------------------------------------------------------------ the journal, turned on after the build

    /**
     * T2: parts the core builds record to whatever journal is configured when the entry is recorded, not the one
     * configured when the part was built. A host that turns tracing on (installs its journal) after the core is
     * built gets the situational-personality entries, as it gets every other part's.
     */
    @Test
    void situationalPersonalityRecordsToAJournalInstalledAfterTheBuild() {
        for (var path : FlowHost.Path.values()) {
            var h = new FlowHost(path, CognitionConfig.all());
            var later = new io.casehub.neocortex.cognition.journal.CognitiveTrace();
            h.core.configureCognitiveJournal(later);
            h.step(AVA, Duration.ofMinutes(20), "aversive", "Mara mocked you in front of everyone", "mara");

            assertThat(later.entriesOfType(io.casehub.neocortex.cognition.journal.CognitiveEntry.SituationalModulation.class))
                    .as(path + ": situational modulation in the journal installed later").isNotEmpty();
            assertThat(h.journal.entriesOfType(io.casehub.neocortex.cognition.journal.CognitiveEntry.SituationalModulation.class))
                    .as(path + ": nothing more goes to the journal it replaced").isEmpty();
        }
    }

    // ------------------------------------------------------------------ CAPS descriptions reach the prompt

    /**
     * A9c: the core hands the topology's descriptions to the behavioural section, so a learned tendency is
     * described in the topology's words ("pulling away") and not printed as its identifiers.
     */
    @Test
    void theBehaviouralSectionDescribesATendencyInTheTopologysWords() {
        for (var path : FlowHost.Path.values()) {
            var h = new FlowHost(path, CognitionConfig.all());
            var nodes = h.beans.get(io.casehub.neocortex.caps.CapsEngine.class).topology().nodes();
            String output = nodes.get("withdraw").description(), input = nodes.get("social_threat").description();
            assertThat(output).as("the shipped topology describes 'withdraw'").isNotBlank();
            assertThat(input).as("the shipped topology describes 'social_threat'").isNotBlank();

            var sg = h.mindMap.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                    "Behavioral", io.casehub.neocortex.mindmap.SubgraphTypes.BEHAVIORAL, null), TENANT);
            h.mindMap.addNode(io.casehub.neocortex.mindmap.NodeInput.of("withdraw-social_threat", sg)
                    .withTraits(java.util.Set.of("CapsGenerated"))
                    .withProperties(java.util.Map.of("caps-node-id", "withdraw", "dominant-input", "social_threat",
                                                     "category", "regulation", "strength", "0.5", "agent-id", AVA,
                                                     "source-count", "3", "source-names", "the insult")), TENANT);
            h.step(AVA, Duration.ofMinutes(20), null, null, null);

            var rendered = section(h, AVA, "BehavioralPromptSection");
            assertThat(rendered).as(path + ": behavioural section").isNotNull();
            assertThat(rendered).as(path + ": behavioural section").containsIgnoringCase(output).containsIgnoringCase(input);
        }
    }

    // ------------------------------------------------------------------ beliefs reach deductive goal formation

    /**
     * A3b: the default goal-proposal orchestrator is given the MindMap store, so deductive goal formation
     * receives the agent's beliefs (Belieflike nodes in its cognitive subgraph) on a host's default beans.
     */
    @Test
    void theDefaultGoalOrchestratorHandsTheAgentsBeliefNodesToTheDeductiveStrategy() {
        var contexts = new java.util.ArrayList<io.casehub.neocortex.cognition.goal.DeductiveFormationContext>();
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all(), false,
                             host -> host.beans.put(io.casehub.neocortex.cognition.goal.DeductiveGoalFormationStrategy.class,
                                                    context -> {
                                                        contexts.add(context);
                                                        return java.util.List.of();
                                                    }),
                             f -> {});
        var sg = h.mindMap.createSubgraph(new io.casehub.neocortex.mindmap.SubgraphInput(
                "cognitive-" + AVA, io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE, null), TENANT);
        h.mindMap.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Mara cannot be trusted", sg)
                .withTraits(java.util.Set.of("Belieflike")).withProperties(java.util.Map.of("agent-id", AVA)), TENANT);
        h.mindMap.addNode(io.casehub.neocortex.mindmap.NodeInput.of("Sam is kind", sg)
                .withTraits(java.util.Set.of("Belieflike")).withProperties(java.util.Map.of("agent-id", FlowHost.BEN)), TENANT);

        h.step(AVA, Duration.ofMinutes(20), "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        h.step(AVA, Duration.ofMinutes(20), "aversive", "Mara mocked you in front of everyone", "mara");

        assertThat(contexts).as("the host's deductive strategy was asked").isNotEmpty();
        assertThat(contexts.get(contexts.size() - 1).beliefs()).containsExactly("Mara cannot be trusted");
    }
}
