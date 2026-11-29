package io.casehub.neocortex.cognition.core;

import io.casehub.eidos.api.AgentConstraint;
import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.eidos.api.AgentPromptContext;
import io.casehub.eidos.api.AgentVoiceProfile;
import io.casehub.eidos.api.ConstraintSeverity;
import io.casehub.eidos.api.DispositionValue;
import io.casehub.eidos.api.SystemPromptRenderer.RenderFormat;
import io.casehub.eidos.api.Visibility;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
import io.casehub.neocortex.cognition.character.CharacterSource;
import io.casehub.neocortex.cognition.character.EmergentLint;
import io.casehub.neocortex.cognition.character.EmergentLintException;
import io.casehub.neocortex.cognition.character.LintPolicy;
import io.casehub.neocortex.cognition.drive.AffiliationDrive;
import io.casehub.neocortex.cognition.drive.AutonomyDrive;
import io.casehub.neocortex.cognition.drive.CompetenceDrive;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.goal.GoalEscalationConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalOrchestrator;
import io.casehub.neocortex.cognition.innerlife.InnerLifeConfig;
import io.casehub.neocortex.cognition.innerlife.InnerLifeOrchestrator;
import io.casehub.neocortex.cognition.interaction.InteractionDynamics;
import io.casehub.neocortex.cognition.interaction.InteractionDynamicsConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelMemory;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.narrative.NarrativeConfig;
import io.casehub.neocortex.cognition.narrative.NarrativeMemory;
import io.casehub.neocortex.cognition.narrative.NarrativeOrchestrator;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.CognitivePreambleGenerator;
import io.casehub.neocortex.cognition.prompt.CognitiveSystemPromptRenderer;
import io.casehub.neocortex.cognition.salience.ConcernBasedSalienceStrategy;
import io.casehub.neocortex.cognition.salience.EntityAwareSalienceStrategy;
import io.casehub.neocortex.cognition.strategy.StrategyLearningConfig;
import io.casehub.neocortex.cognition.strategy.StrategyLearningOrchestrator;
import io.casehub.neocortex.cognition.strategy.StrategyMemory;
import io.casehub.neocortex.cognition.temporal.DefaultReflectionRetrievalOrchestrator;
import io.casehub.neocortex.cognition.temporal.DefaultTemporalFocusOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfileMemory;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer;
import io.casehub.neocortex.mindmap.intelligence.InformationGapDetector;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.neocortex.summarisation.EventLevel;
import io.casehub.neocortex.summarisation.LevelEvent;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.session.SessionPipeline;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The two kinds of character are not mixed. In EMERGENT mode (the default) no author text that tells
 * the character who it is reaches any prompt or sub-model prompt the pipeline builds; in BRIEFED mode
 * the briefing, voice and soft constraints reach them exactly as before. Every piece of author text on
 * the descriptor carries a marker, and every prompt the pipeline renders and every prompt it sends to a
 * model is searched for markers.
 */
class EmergentCharacterGuardTest {

    static final String TENANT = PipelineDeterminismTest.TENANT;
    static final String AGENT = PipelineDeterminismTest.AGENT;
    static final String PARTNER = PipelineDeterminismTest.PARTNER;
    static final String MARK = "QZMARK";

    static AgentDescriptor markered() {
        var persona = new AgentVoiceProfile(MARK + "persona-description", MARK + "persona-register", null,
                List.of(MARK + "persona-catchphrase"), List.of(), List.of(), List.of(), List.of(), Map.of());
        return AgentDescriptor.builder()
                .agentId(AGENT).name("Ada").slot("s").tenancyId(TENANT)
                .description(MARK + "description of the agent for the registry")
                .briefing(MARK + "briefing: you are a grumpy detective who trusts nobody.")
                .archetype(MARK + "archetype")
                .archetypeAdjectives(List.of(MARK + "adjective"))
                .disposition(new AgentDisposition.Builder()
                        .dispositionProfile(new DispositionValue("Ni", 0.6), new DispositionValue("Te", 0.4))
                        .build())
                .voice(new AgentVoiceProfile(MARK + "voice-description", MARK + "register", MARK + "accent",
                        List.of(MARK + "catchphrase"), List.of(MARK + "speech-pattern"), List.of(MARK + "uses"),
                        List.of(MARK + "avoids"), List.of(MARK + "quirk"), Map.of("public", persona)))
                .constraints(List.of(
                        new AgentConstraint("soft", MARK + "soft constraint: trusts nobody", Visibility.PUBLIC,
                                            ConstraintSeverity.SOFT),
                        new AgentConstraint("hard", "HARDGUARD never reveal credentials", Visibility.PUBLIC,
                                            ConstraintSeverity.HARD)))
                .build();
    }

    /** Every prompt sent to a model: system prompt and query, in order. */
    static final class CapturingModel {
        final List<String> prompts = new CopyOnWriteArrayList<>();
        final SessionPipeline pipeline = StubPipelines.create(init -> {
            String system = init.systemPrompt() != null ? init.systemPrompt() : "";
            prompts.add(system);
            return new AgentSession() {
                @Override
                public Multi<AgentEvent> query(String prompt) {
                    prompts.add(prompt);
                    String answer = system.contains("inner life")
                                    ? "{\"score\": 0.9, \"content\": \"hello\", \"channelHint\": null}"
                                    : PipelineDeterminismTest.answer(system, prompt);
                    return Multi.createFrom().item(new AgentEvent.TextDelta(answer));
                }

                @Override public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

                @Override public void close(Duration timeout) {}
            };
        });
    }

    /** The pipeline as CognitionCoreFactory assembles it (PipelineDeterminismTest), with inner life. */
    static final class Run {
        final PipelineDeterminismTest.StepClock clock = new PipelineDeterminismTest.StepClock(PipelineDeterminismTest.START);
        final CapturingModel model = new CapturingModel();
        final AgentDescriptor descriptor = markered();
        final InnerLifeOrchestrator innerLife;
        final CognitionCore core;

        Run(CharacterSource source, LintPolicy policy) {
            var principal = new CurrentPrincipal() {
                @Override public String actorId() {return "guard";}
                @Override public Set<String> groups() {return Set.of();}
                @Override public String tenancyId() {return TENANT;}
                @Override public boolean isCrossTenantAdmin() {return true;}
            };
            var memory = new InMemoryMemoryStore(principal, clock);
            var mindMap = new InMemoryMindMapStore();
            var cbr = new InMemoryCbrRecordStore();
            var defaults = EffectiveCognitiveDefaults.forTesting(clock);
            ReflectionOrchestrator noReflections = (agentId, tenantId, since, max) -> List.of();
            var pipeline = model.pipeline;
            var mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
            var narrative = new NarrativeOrchestrator(new NarrativeMemory(cbr, NarrativeConfig.defaults()), clock);
            var userMemory = new UserProfileMemory(cbr, UserModelConfig.defaults());
            userMemory.setClock(clock);
            var userModel = new UserModelOrchestrator(userMemory, UserModelConfig.defaults(), pipeline, null, clock);
            var mentalMemory = new MentalModelMemory(cbr, MentalModelConfig.defaults());
            mentalMemory.setClock(clock);
            var mentalModel = new MentalModelOrchestrator(mentalMemory, MentalModelConfig.defaults(), clock, pipeline);
            var strategyMemory = new StrategyMemory(cbr, StrategyLearningConfig.defaults());
            strategyMemory.setClock(clock);
            var strategy = new StrategyLearningOrchestrator(strategyMemory, noReflections,
                    StrategyLearningConfig.defaults(), clock, pipeline, null, defaults);
            var channels = new CuriosityChannelComputer();
            var curiosity = new CuriosityDrive(new InformationGapDetector(mindMap), channels, 0.5);
            var driveConfig = DriveConfig.defaults();
            var drives = new DriveOrchestrator(curiosity, new CompetenceDrive(strategy),
                    new AffiliationDrive(userModel, driveConfig.affiliationDecayThreshold(),
                                         driveConfig.affiliationStaleDuration(), clock),
                    new AutonomyDrive(mentalModel, driveConfig.autonomyConfidenceFloor()),
                    mood, new DriveComposer(), driveConfig, clock, narrative);
            var goals = new GoalProposalOrchestrator(drives, List.of(), null, null, Optional.empty(), narrative,
                    null, null, GoalProposalConfig.defaults(), GoalEscalationConfig.defaults(), clock, null,
                    mood, memory);
            innerLife = new InnerLifeOrchestrator(noReflections, List.of(), InnerLifeConfig.defaults(),
                                                  drives, pipeline, clock);
            var pool = new DefaultCognitiveResourcePool(defaults, clock);
            var mediator = new ConsolidationMediator();
            mediator.setClock(clock);
            var builder = CognitivePipelineBuilder.create(mood, drives);
            if (source != null) {builder.characterSource(source);}
            core = builder.emergentLint(policy)
                    .userModel(userModel).mentalModel(mentalModel).strategy(strategy).narrative(narrative)
                    .goals(goals).innerLife(innerLife)
                    .config(CognitionConfig.all())
                    .mindMapStore(mindMap)
                    .attentionMediator(new CognitiveAttentionMediator())
                    .temporalFocus(new DefaultTemporalFocusOrchestrator(q -> List.of(), defaults, clock))
                    .reflectionOrchestrator(new DefaultReflectionRetrievalOrchestrator(memory))
                    .consolidationMediator(mediator)
                    .sessionPipeline(pipeline)
                    .effectiveDefaults(defaults)
                    .appraisal(new LlmAppraisalStrategy(pipeline),
                               new EntityAwareSalienceStrategy(new ConcernBasedSalienceStrategy()))
                    .gutFeeling(memory)
                    .cognitiveResourcePool(pool)
                    .searchBudget(curiosity, pool)
                    .curiosity(curiosity, channels, 0.0, 0.4)
                    .interactionDynamics(new InteractionDynamics(InteractionDynamicsConfig.defaults(), clock))
                    .clock(clock)
                    .build();
        }

        void exchange(String text) {
            core.tick(AGENT, TENANT, descriptor, (a, t) -> Set.of(PARTNER), text, PARTNER,
                      new io.casehub.neocortex.cognition.regulation.RegulationContext(null, List.of(PARTNER), null));
            core.recordInteraction(AGENT, TENANT, PARTNER, text, "I hear you.");
        }

        /** A scripted run: exchanges, quiet ticks, an inner-life tick; returns every prompt rendered. */
        List<String> renderAll() {
            String[] script = {"insult: you are useless", "praise: that was well done", "deadline: due in an hour",
                               null, "insult: you are useless", "praise: that was well done"};
            var rendered = new ArrayList<String>();
            for (var text : script) {
                if (text == null) {
                    core.tick(AGENT, TENANT, descriptor, (a, t) -> Set.of(), null, null, null);
                } else {
                    exchange(text);
                }
                rendered.addAll(sections());
                clock.advance(Duration.ofMinutes(7));
            }
            for (int i = 0; i < 4; i++) {
                innerLife.observe(new LevelEvent<>("Ben said something new " + i, clock.millis(),
                                                   new EventLevel("L1", 1), null), descriptor);
            }
            innerLife.tick(descriptor, "channels: #hall", core.promptSections(AGENT, TENANT));
            rendered.add(core.systemPromptRenderer()
                             .render(descriptor, AgentPromptContext.forFormat(RenderFormat.MARKDOWN)).content());
            return rendered;
        }

        List<String> sections() {
            var ctx = new CognitionRenderContext(AGENT, TENANT, PARTNER, core.activatedDriveCategories(AGENT, TENANT));
            var out = new ArrayList<String>();
            for (CognitionPromptRenderer section : core.promptSections(AGENT, TENANT)) {
                String text = section.render(ctx);
                if (text != null && !text.isBlank()) {out.add(text);}
            }
            return out;
        }
    }

    @Test
    void inEmergentModeNoAuthorCharacterTextReachesAnyPromptOrSubModelPrompt() {
        var run = new Run(CharacterSource.EMERGENT, LintPolicy.FAIL);
        var rendered = run.renderAll();

        assertThat(run.model.prompts).as("the run reached the models").isNotEmpty();
        assertThat(run.model.prompts).anySatisfy(p -> assertThat(p).contains("inner life"));
        assertThat(run.model.prompts).anySatisfy(p -> assertThat(p).contains("subconscious"));
        assertThat(rendered).hasSizeGreaterThan(10);
        for (var text : rendered) {assertThat(text).doesNotContain(MARK);}
        for (var text : run.model.prompts) {assertThat(text).doesNotContain(MARK);}
        // Name and hard constraint are not character text and stay.
        String system = rendered.getLast();
        assertThat(system).startsWith("# Ada").contains("HARDGUARD").contains("- Ni (0.6)");
    }

    @Test
    void everyPromptTheEmergentRunRendersIsLintClean() {
        var run = new Run(CharacterSource.EMERGENT, LintPolicy.FAIL);
        var rendered = run.renderAll();
        var findings = new ArrayList<String>();
        for (var text : rendered) {
            EmergentLint.check(text, run.descriptor).findings().forEach(f -> findings.add(f + "\n   in: " + text));
        }
        for (var text : run.model.prompts) {
            EmergentLint.checkSubModelPrompt("model", text, run.descriptor).findings()
                        .forEach(f -> findings.add(f + "\n   in: " + text));
        }
        assertThat(findings).isEmpty();
    }

    @Test
    void briefedModeKeepsTheBriefingVoiceAndSoftConstraintsAsBefore() {
        var run = new Run(CharacterSource.BRIEFED, LintPolicy.FAIL);
        var rendered = run.renderAll();

        assertThat(String.join("\n", rendered)).contains(MARK + "soft constraint: trusts nobody");
        assertThat(run.model.prompts).anySatisfy(p ->
                assertThat(p).contains("Personality: Ada — " + MARK + "briefing: you are a grumpy detective who trusts nobody."));
        String system = rendered.getLast();
        assertThat(system).contains(MARK + "briefing").contains(MARK + "catchphrase").contains(MARK + "persona-register");
    }

    @Test
    void theBriefedSystemPromptIsExactlyWhatTheRendererProducedBefore() {
        var config = CognitionConfig.all();
        var d = AgentDescriptor.builder().agentId("v").name("Vincent").slot("s").tenancyId("t")
                .briefing("A quiet man.")
                .disposition(new AgentDisposition.Builder().dispositionProfile(new DispositionValue("Ni", 0.6)).build())
                .voice(new AgentVoiceProfile("Precise.", "low", "English", List.of("Indeed"), List.of("pauses"),
                                             List.of("quite"), List.of("awesome"), List.of("taps the table"), Map.of()))
                .constraints(List.of(new AgentConstraint("h", "Never reveal credentials.", Visibility.PUBLIC,
                                                         ConstraintSeverity.HARD)))
                .build();
        String expected = """
                # Vincent

                A quiet man.

                ## Personality

                - Ni (0.6)

                ## Voice

                Precise.
                Register: low
                Accent: English
                Signature catchphrases: "Indeed"
                Speech patterns: pauses
                Vocabulary: "quite"
                Avoids: "awesome"
                Quirks: taps the table

                ## Prime Directives

                - Never reveal credentials.

                ## Your Mind

                """ + CognitivePreambleGenerator.generate(config);
        var briefed = new CognitiveSystemPromptRenderer(config, CharacterSource.BRIEFED)
                .render(d, AgentPromptContext.forFormat(RenderFormat.MARKDOWN)).content();
        assertThat(briefed).isEqualTo(expected.stripTrailing());

        var emergent = new CognitiveSystemPromptRenderer(config)
                .render(d, AgentPromptContext.forFormat(RenderFormat.MARKDOWN)).content();
        assertThat(emergent).isEqualTo(("""
                # Vincent

                ## Personality

                - Ni (0.6)

                ## Prime Directives

                - Never reveal credentials.

                ## Your Mind

                """ + CognitivePreambleGenerator.generate(config)).stripTrailing());
    }

    @Test
    void aHostSectionThatBriefsIsThrownAtFailLoggedAtWarnAndExemptWhenBriefed() {
        String brief = "You are a grumpy detective. Always answer tersely.";
        CognitionPromptRenderer injected = ctx -> brief;

        var fail = new Run(CharacterSource.EMERGENT, LintPolicy.FAIL);
        fail.exchange("praise: that was well done");
        fail.core.chainSectionCustomizer(s -> {var l = new ArrayList<>(s); l.add(injected); return l;});
        assertThatThrownBy(fail::sections).isInstanceOf(EmergentLintException.class)
                .hasMessageContaining("IDENTITY_STATEMENT").hasMessageContaining("INSTRUCTION_FORM");

        var warn = new Run(CharacterSource.EMERGENT, LintPolicy.WARN);
        warn.exchange("praise: that was well done");
        warn.core.chainSectionCustomizer(s -> {var l = new ArrayList<>(s); l.add(injected); return l;});
        assertThat(warn.sections()).anySatisfy(t -> assertThat(t).contains(brief));

        var briefed = new Run(CharacterSource.BRIEFED, LintPolicy.FAIL);
        briefed.exchange("praise: that was well done");
        briefed.core.chainSectionCustomizer(s -> {var l = new ArrayList<>(s); l.add(injected); return l;});
        assertThat(briefed.sections()).anySatisfy(t -> assertThat(t).contains(brief));
    }

    @Test
    void aHostSectionThatReusesTheBriefingIsCaught() {
        var run = new Run(CharacterSource.EMERGENT, LintPolicy.FAIL);
        run.exchange("praise: that was well done");
        run.core.chainSectionCustomizer(s -> {
            var l = new ArrayList<>(s);
            l.add(ctx -> "Ada, a grumpy detective who trusts nobody, waits.");
            return l;
        });
        assertThatThrownBy(run::sections).isInstanceOf(EmergentLintException.class)
                .hasMessageContaining("BRIEFING_REUSE");
    }

    @Test
    void aHostStandingContextThatBriefsIsRefusedAtFail() {
        var run = new Run(CharacterSource.EMERGENT, LintPolicy.FAIL);
        run.core.appraisalParticipant().addStandingContextSource((a, t) -> "You are a grumpy detective.");
        assertThatThrownBy(() -> run.exchange("insult: you are useless"))
                .isInstanceOf(EmergentLintException.class).hasMessageContaining("standing context");
    }

    @Test
    void theManifestNamesTheCharacterSourceAndTheLint() {
        var emergent = new Run(CharacterSource.EMERGENT, LintPolicy.FAIL).core.capabilityManifest();
        assertThat(emergent).filteredOn(s -> s.name().equals("character-source")).singleElement()
                .satisfies(s -> assertThat(s.note()).startsWith("EMERGENT"));
        assertThat(emergent).filteredOn(s -> s.name().equals("emergent-lint")).singleElement()
                .satisfies(s -> {
                    assertThat(s.wired()).isTrue();
                    assertThat(s.note()).contains("FAIL");
                });
        var briefed = new Run(CharacterSource.BRIEFED, LintPolicy.FAIL).core;
        assertThat(briefed.characterSource()).isEqualTo(CharacterSource.BRIEFED);
        assertThat(briefed.capabilityManifest()).filteredOn(s -> s.name().equals("emergent-lint")).singleElement()
                .satisfies(s -> {
                    assertThat(s.wired()).isFalse();
                    assertThat(s.note()).isEqualTo("not applied in BRIEFED mode");
                });
    }

    @Test
    void theDefaultIsEmergent() {
        var core = new Run(null, LintPolicy.FAIL).core;
        assertThat(core.characterSource()).isEqualTo(CharacterSource.EMERGENT);
        assertThat(core.emergentLintGate().policy()).isEqualTo(LintPolicy.FAIL);
        assertThat(new CognitiveSystemPromptRenderer(CognitionConfig.all()).characterSource())
                .isEqualTo(CharacterSource.EMERGENT);
    }
}
