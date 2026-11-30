package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeActivity;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * S09's seven days of consolidation (210 experiences, eight subjects, a pass a day, then hygiene) on a
 * pipeline whose stores count their ids, for the replay check of the two kinds of run-to-run noise the
 * audit recorded: the order of the graduated nodes' observation counts and the CAPS weight sum.
 */
final class S09Replay {

    record Result(List<String> observationCounts, double capsWeightSum, String world) {}

    private S09Replay() {}

    static Result run() {
        var model = Situations.register(new ScriptedModel());
        var p = new LongRunPipeline(model, CognitionConfig.all(), new LongRunPipeline.Options(false, true, false, false, null), true);
        p.addAgent(Scenarios.AGENT, Profiles.NEUTRAL);
        p.initialiseCaps(Scenarios.AGENT);
        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);
        int n = 0;
        for (int day = 0; day < S09ConsolidationTest.DAYS; day++) {
            for (int k = 0; k < S09ConsolidationTest.PER_DAY; k++, n++) {
                var subject = S09ConsolidationTest.SUBJECTS[(n * 3 + day) % S09ConsolidationTest.SUBJECTS.length];
                p.clock.advance(Duration.ofMinutes(30));
                p.memory.store(MemoryInput.of(Subject.of("agent", Scenarios.AGENT), ExperienceEvents.DOMAIN,
                                              LongRunPipeline.TENANT, subject[1] + " (" + n + ")")
                                          .withAttributes(Map.of("event-type", "observation", "subject", subject[0])));
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
            p.core.memoryHygiene().tick(Scenarios.AGENT, LongRunPipeline.TENANT);
        }
        var counts = p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 100_000).withType(SubgraphTypes.COGNITIVE))
                              .stream().filter(node -> node.property("source-memory-id").isPresent())
                              .map(node -> node.property(NodeActivity.OBSERVATION_COUNT).orElse("?")).toList();
        double sum = (double) Scenarios.capsSummary(p).get("caps_sum_w");
        return new Result(counts, sum, p.world().with("behavioural-synthesis", behavioural).canonicalJson());
    }
}
