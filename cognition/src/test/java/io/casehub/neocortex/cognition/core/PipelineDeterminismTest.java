package io.casehub.neocortex.cognition.core;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy;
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
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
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
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.reflection.ReflectionOrchestrator;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.CuriosityChannelComputer;
import io.casehub.neocortex.mindmap.intelligence.InformationGapDetector;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.session.SessionPipeline;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pipeline tells time only by its clock: two identical pipelines on two clocks that start at
 * the same instant and advance by the same steps end every tick in the same observable state, and
 * with the clock stopped an idle tick changes nothing.
 */
class PipelineDeterminismTest {

    static final Instant START = Instant.parse("2026-03-02T09:00:00Z");
    static final String TENANT = "tenant-det";
    static final String AGENT = "ada";
    static final String PARTNER = "ben";

    /** A clock moved by hand. */
    static final class StepClock extends Clock {
        private volatile Instant now;

        StepClock(Instant start) {this.now = start;}

        void advance(Duration d) {now = now.plus(d);}

        @Override public ZoneId getZone() {return ZoneOffset.UTC;}

        @Override public Clock withZone(ZoneId zone) {return this;}

        @Override public Instant instant() {return now;}
    }

    /** Answers every model call from the text it is given, never from time or call order. */
    static SessionPipeline scriptedModel() {
        return StubPipelines.create(init -> {
            String system = init.systemPrompt() != null ? init.systemPrompt() : "";
            return new AgentSession() {
                @Override
                public Multi<AgentEvent> query(String prompt) {
                    return Multi.createFrom().item(new AgentEvent.TextDelta(answer(system, prompt)));
                }

                @Override public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

                @Override public void close(Duration timeout) {}
            };
        });
    }

    static final java.util.regex.Pattern SITUATION = java.util.regex.Pattern.compile("Situation:\\n([^\\n]*)");

    static String answer(String system, String prompt) {
        if (!system.contains("subconscious")) {return "{}";}
        var m = SITUATION.matcher(prompt);
        String situation = m.find() ? m.group(1) : "";
        if (situation.startsWith("insult")) {
            return dims(0.8, -0.7, 0.3, 0.6, 0.5, 0.2, 0.1, 0.0, 0.9);
        }
        if (situation.startsWith("praise")) {
            return dims(0.7, 0.7, 0.6, 0.4, 0.2, 0.8, 0.8, 0.3, 0.7);
        }
        if (situation.startsWith("deadline")) {
            return dims(0.9, -0.4, 0.4, 0.3, 0.9, 0.5, 0.5, 0.6, 0.1);
        }
        return dims(0.1, 0.0, 0.5, 0.1, 0.0, 1.0, 1.0, 0.0, 0.0);
    }

    static String dims(double relevance, double conduciveness, double controllability, double novelty,
                       double urgency, double internal, double external, double self, double other) {
        return String.format(java.util.Locale.ROOT,
                "{\"narrative\":\"scripted\",\"dimensions\":{\"relevance\":%.3f,\"conduciveness\":%.3f,"
                + "\"controllability\":%.3f,\"novelty\":%.3f,\"urgency\":%.3f,\"internal-standards\":%.3f,"
                + "\"external-standards\":%.3f,\"self-agency\":%.3f,\"other-agency\":%.3f}}",
                relevance, conduciveness, controllability, novelty, urgency, internal, external, self, other);
    }

    /** The pipeline as CognitionCoreFactory assembles it, over in-memory stores, on one clock. */
    static final class Pipeline {
        final StepClock clock = new StepClock(START);
        final MoodOrchestrator mood;
        final DriveOrchestrator drives;
        final UserModelOrchestrator userModel;
        final DefaultCognitiveResourcePool pool;
        final CognitionCore core;
        final AgentDescriptor descriptor = AgentDescriptor.builder()
                .agentId(AGENT).name("Ada").slot("s").tenancyId(TENANT).build();

        Pipeline() {
            var model = scriptedModel();
            var principal = new CurrentPrincipal() {
                @Override public String actorId() {return "determinism";}
                @Override public Set<String> groups() {return Set.of();}
                @Override public String tenancyId() {return TENANT;}
                @Override public boolean isCrossTenantAdmin() {return true;}
            };
            var memory = new InMemoryMemoryStore(principal, clock);
            var mindMap = new InMemoryMindMapStore();
            var cbr = new InMemoryCbrRecordStore();
            var defaults = EffectiveCognitiveDefaults.forTesting(clock);
            ReflectionOrchestrator noReflections = (agentId, tenantId, since, max) -> List.of();

            mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
            var narrative = new NarrativeOrchestrator(new NarrativeMemory(cbr, NarrativeConfig.defaults()), clock);
            var userMemory = new UserProfileMemory(cbr, UserModelConfig.defaults());
            userMemory.setClock(clock);
            userModel = new UserModelOrchestrator(userMemory, UserModelConfig.defaults(), model, null, clock);
            var mentalMemory = new MentalModelMemory(cbr, MentalModelConfig.defaults());
            mentalMemory.setClock(clock);
            var mentalModel = new MentalModelOrchestrator(mentalMemory, MentalModelConfig.defaults(), clock, model);
            var strategyMemory = new StrategyMemory(cbr, StrategyLearningConfig.defaults());
            strategyMemory.setClock(clock);
            var strategy = new StrategyLearningOrchestrator(strategyMemory, noReflections,
                    StrategyLearningConfig.defaults(), clock, model, null, defaults);
            var channels = new CuriosityChannelComputer();
            var curiosity = new CuriosityDrive(new InformationGapDetector(mindMap), channels, 0.5);
            var driveConfig = DriveConfig.defaults();
            drives = new DriveOrchestrator(curiosity, new CompetenceDrive(strategy),
                    new AffiliationDrive(userModel, driveConfig.affiliationDecayThreshold(),
                                         driveConfig.affiliationStaleDuration(), clock),
                    new AutonomyDrive(mentalModel, driveConfig.autonomyConfidenceFloor()),
                    mood, new DriveComposer(), driveConfig, clock, narrative);
            var goals = new GoalProposalOrchestrator(drives, List.of(), null, null, Optional.empty(), narrative,
                    null, null, GoalProposalConfig.defaults(), GoalEscalationConfig.defaults(), clock, null,
                    mood, memory);
            var innerLife = new InnerLifeOrchestrator(noReflections, List.of(), InnerLifeConfig.defaults(),
                                                      drives, model, clock);
            MemoryHygieneOrchestrator noHygiene = new MemoryHygieneOrchestrator() {
                @Override public void tick(String agentId, String tenantId) {}

                @Override public KnowledgeGapSummary knowledgeGaps(String agentId, String tenantId) {
                    return KnowledgeGapSummary.empty();
                }
            };
            pool = new DefaultCognitiveResourcePool(defaults, clock);
            var mediator = new ConsolidationMediator();
            mediator.setClock(clock);

            core = CognitivePipelineBuilder.create(mood, drives)
                    .userModel(userModel).mentalModel(mentalModel).strategy(strategy).narrative(narrative)
                    .goals(goals).memoryHygiene(noHygiene).innerLife(innerLife)
                    .config(CognitionConfig.all())
                    .mindMapStore(mindMap)
                    .attentionMediator(new CognitiveAttentionMediator())
                    .temporalFocus(new DefaultTemporalFocusOrchestrator(q -> List.of(), defaults, clock))
                    .reflectionOrchestrator(new DefaultReflectionRetrievalOrchestrator(memory))
                    .consolidationMediator(mediator)
                    .sessionPipeline(model)
                    .effectiveDefaults(defaults)
                    .appraisal(new LlmAppraisalStrategy(model),
                               new EntityAwareSalienceStrategy(new ConcernBasedSalienceStrategy()))
                    .gutFeeling(memory)
                    .cognitiveResourcePool(pool)
                    .searchBudget(curiosity, pool)
                    .curiosity(curiosity, channels, 0.0, 0.4)
                    .interactionDynamics(new InteractionDynamics(InteractionDynamicsConfig.defaults(), clock))
                    .clock(clock)
                    .build();
            core.setMoodPersister(state -> memory.store(io.casehub.neocortex.memory.mood.MoodEvents.toMemoryInput(state)));
        }

        void exchange(String text) {
            core.tick(AGENT, TENANT, descriptor, (a, t) -> Set.of(PARTNER), text, PARTNER,
                      new io.casehub.neocortex.cognition.regulation.RegulationContext(null, List.of(PARTNER), null));
            core.recordInteraction(AGENT, TENANT, PARTNER, text, "I hear you.");
        }

        void idle() {
            core.tick(AGENT, TENANT, descriptor, (a, t) -> Set.of(), null, null, null);
        }

        /** Everything a host can observe after a tick. */
        String observe() {
            var sb = new StringBuilder();
            sb.append("clock=").append(clock.instant()).append('\n');
            sb.append("mood=").append(mood.currentMood(AGENT, TENANT).orElse(null)).append('\n');
            sb.append("drives=").append(drives.currentDrives(AGENT, TENANT).orElse(null)).append('\n');
            sb.append("evaluations=").append(drives.lastDriveEvaluations(AGENT, TENANT)).append('\n');
            var appraisal = core.appraisalParticipant();
            sb.append("fresh=").append(appraisal.freshResult(AGENT, TENANT).orElse(null)).append('\n');
            sb.append("current=").append(appraisal.currentResult(AGENT, TENANT).orElse(null)).append('\n');
            sb.append("profile=").append(userModel.currentProfile(AGENT, PARTNER, TENANT)).append('\n');
            sb.append("depletion=").append(pool.currentDepletion(AGENT, TENANT)).append('\n');
            var budget = core.searchBudgetParticipant();
            if (budget != null) {sb.append("budget=").append(budget.currentBudget(AGENT, TENANT).orElse(null)).append('\n');}
            var ctx = new CognitionRenderContext(AGENT, TENANT, PARTNER, core.activatedDriveCategories(AGENT, TENANT));
            // The search-budget wording on its own: it follows the drives (per-tick smoothing, by
            // design) and is merged into the section of its source drive's block tag, so the
            // stopped-clock test removes its lines wherever they appear.
            if (budget != null) {
                String budgetText = new io.casehub.neocortex.cognition.search.SearchBudgetPromptSection(budget, null, null,
                        () -> appraisal.currentResult(AGENT, TENANT).orElse(null)).render(ctx);
                if (budgetText != null) {sb.append("budgettext=").append(budgetText.replace('\n', '|')).append('\n');}
            }
            for (CognitionPromptRenderer section : core.promptSections(AGENT, TENANT)) {
                String text;
                try {
                    text = section.render(ctx);
                } catch (RuntimeException e) {
                    text = "[render failed: " + e + "]";
                }
                if (text != null && !text.isBlank()) {sb.append("section:").append(text).append('\n');}
            }
            return sb.toString();
        }
    }

    /** The same script for every run: exchanges and quiet ticks, with the clock moving between them. */
    static List<String> run(Pipeline p) {
        var states = new ArrayList<String>();
        String[] script = {"insult: you are useless", "praise: that was well done", "deadline: due in an hour",
                           null, "insult: you are useless", null, null, "praise: that was well done"};
        Duration[] gaps = {Duration.ofSeconds(20), Duration.ofMinutes(2), Duration.ofMinutes(7),
                           Duration.ofMinutes(31), Duration.ofHours(3)};
        for (int i = 0; i < 50; i++) {
            String text = script[i % script.length];
            if (text == null) {p.idle();} else {p.exchange(text);}
            states.add(p.observe());
            p.clock.advance(gaps[i % gaps.length]);
        }
        return states;
    }

    @Test
    void twoPipelinesOnClocksStartedAtTheSameInstantEndEveryTickInTheSameState() {
        var first = run(new Pipeline());
        var second = run(new Pipeline());

        assertThat(first).hasSize(50);
        for (int i = 0; i < first.size(); i++) {
            var a = first.get(i).lines().toList();
            var b = second.get(i).lines().toList();
            for (int line = 0; line < Math.max(a.size(), b.size()); line++) {
                String x = line < a.size() ? a.get(line) : "<missing>";
                String y = line < b.size() ? b.get(line) : "<missing>";
                assertThat(y).as("tick %d, line %d", i, line).isEqualTo(x);
            }
        }
        // The script reached the parts that tell time: felt emotion, mood and a drive profile.
        // Was contains("ANGER"). The anger this script produced came out of the interaction
        // amplification and injection, which are now bounded and read provocation from the act
        // as appraised; the script now feels fear, shame and reproach. Any felt emotion shows
        // the parts that tell time were reached.
        assertThat(String.join("", first)).contains("REPROACH").contains("mood=MoodState");
    }

    /**
     * The state that depends on time. Drive intensities are left out: their downward smoothing
     * moves a fixed share per tick by design (DriveConfig.smoothingAlpha), not per unit of time,
     * and the search budget and drive section follow them.
     */
    static String timeDependent(Pipeline p) {
        String observed = p.observe();
        var budgetLines = observed.lines().filter(l -> l.startsWith("budgettext="))
                .flatMap(l -> java.util.Arrays.stream(l.substring("budgettext=".length()).split("\\|")))
                .toList();
        return observed.lines()
                .filter(l -> !l.startsWith("drives=") && !l.startsWith("evaluations=") && !l.startsWith("budget="))
                .filter(l -> !l.startsWith("section:[DRIVES]") && !l.startsWith("section:[SEARCH_BUDGET]"))
                // Was only "section:[SEARCH_BUDGET]": the section is merged into the block of its
                // source drive (here [SOCIAL] once affiliation became graded), so its wording is
                // removed wherever it appears.
                .filter(l -> budgetLines.stream().noneMatch(b -> !b.isBlank() && l.trim().equals(b.trim())))
                .filter(l -> !l.startsWith("budgettext="))
                .filter(l -> !l.matches("^- (Curiosity|Competence|Affiliation|Autonomy): .*"))
                .filter(l -> !l.startsWith("== Motivational State =="))
                // The drive section's empty form, reached as smoothing brings the drives down tick by tick.
                .filter(l -> !l.equals("No active drives."))
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    @Test
    void withTheClockStoppedIdleTicksChangeNothingTimeDependent() {
        var p = new Pipeline();
        run(p);
        p.idle();
        String settled = timeDependent(p);
        for (int i = 0; i < 10; i++) {
            p.idle();
            assertThat(timeDependent(p)).as("idle tick %d on a stopped clock", i).isEqualTo(settled);
            assertThat(p.drives.currentDrives(AGENT, TENANT).orElseThrow().evaluatedAt()).isEqualTo(p.clock.instant());
        }
    }
}
