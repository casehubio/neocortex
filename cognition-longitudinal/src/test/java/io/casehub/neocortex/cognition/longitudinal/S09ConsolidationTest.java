package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 9, the part that can be driven without CDI: 210 experiences over seven simulated days, about eight
 * recurring subjects, with experience consolidation (graduation into the knowledge graph) and behavioural
 * synthesis (CAPS settling, attractor crystallisation) run once a day.
 *
 * <p>Not driven: confidence decay ({@code ConfidenceDecayCdiDecorator} is a CDI decorator and the in-memory
 * store does not apply it), goal lifecycle phases, recurring-thought positions over days (their inputs are
 * the tick-time appraisals and memories written by host recorders), memory hygiene (nothing constructs it).
 */
class S09ConsolidationTest {

    static final String[][] SUBJECTS = {
            {"mara", "Mara mocked me at the market"}, {"sam", "Sam helped me with the harvest"},
            {"storm", "The storm left me helpless and trapped"}, {"guild", "The guild praised my work"},
            {"rent", "The landlord threatened me about the rent"}, {"lena", "Lena welcomed me to her table"},
            {"exam", "I failed the certification exam"}, {"river", "We shared bread by the river"}};
    static final int DAYS = 7, PER_DAY = 30;
    static Recorder rec;
    static LongRunPipeline p;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        var experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        var behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        // As ConsolidationScheduler.setClock does for the phases it runs.
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);
        rec = new Recorder("s09-consolidation");
        int n = 0;
        for (int day = 0; day < DAYS; day++) {
            for (int k = 0; k < PER_DAY; k++, n++) {
                var subject = SUBJECTS[(n * 3 + day) % SUBJECTS.length];
                p.clock.advance(Duration.ofMinutes(30));
                p.memory.store(MemoryInput.of(Subject.of("agent", AGENT), ExperienceEvents.DOMAIN,
                                              LongRunPipeline.TENANT, subject[1] + " (" + n + ")")
                                          .withAttributes(Map.of("event-type", "observation", "subject", subject[0])));
            }
            for (var phase : List.of(experience, behavioural)) {
                phase.beginTick();
                phase.run(LongRunPipeline.TENANT, List.of());
            }
            var row = new LinkedHashMap<String, Object>();
            row.put("day", day);
            row.put("experiences", p.memory.scan(new MemoryScanRequest(LongRunPipeline.TENANT, ExperienceEvents.DOMAIN.name(),
null, null, 100_000, null)).size());
            row.put("cognitive_nodes", count(SubgraphTypes.COGNITIVE));
            row.put("behavioral_nodes", count(SubgraphTypes.BEHAVIORAL));
            row.put("all_nodes", p.mindMapNodeCount());
            row.putAll(capsSummary(p));
            behavioural.lastSettlingResult(LongRunPipeline.TENANT, AGENT).ifPresent(r -> {
                row.put("attractors", r.attractors().size());
                row.put("convergence", r.convergence().name());
            });
            rec.add(row);
        }
        rec.write();
        Report.println("S09\n" + rec.csv(0, DAYS, 1));
    }

    static int count(String type) {
        return p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 100_000).withType(type)).size();
    }

    @Test
    void corroboratedExperiencesGraduate() {
        assertThat(rec.lastD("cognitive_nodes")).isGreaterThan(0);
    }

    @Test
    void attractorsCrystalliseAndStayBounded() {
        assertThat(rec.lastD("behavioral_nodes")).isGreaterThan(0);
        // BehavioralSynthesisPhase keys an attractor node by (CAPS output node, agent, dominant input), so the
        // bound is outputs x inputs, not outputs. Which attractors appear, and on which day, varies from run to
        // run: the phase takes 20 graduated nodes a pass out of 30 new ones, in the store's iteration order over
        // random UUID ids.
        long outputs = p.caps.topology().nodes().values().stream()
                             .filter(n -> n.type() == io.casehub.neocortex.caps.NodeType.OUTPUT).count();
        long inputs = p.caps.topology().nodes().values().stream()
                            .filter(n -> n.type() == io.casehub.neocortex.caps.NodeType.INPUT).count();
        var behavioral = p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 100_000).withType(SubgraphTypes.BEHAVIORAL));
        long distinctOutputs = behavioral.stream().map(n -> n.property("caps-node-id").orElse("")).distinct().count();
        long distinctInputs = behavioral.stream().map(n -> n.property("dominant-input").orElse("")).distinct().count();
        Report.println("S09 behavioral nodes " + behavioral.size() + ", distinct CAPS outputs " + distinctOutputs
                       + " of " + outputs + ", distinct dominant inputs " + distinctInputs + " of " + inputs);
        assertThat(distinctOutputs).isLessThanOrEqualTo(outputs);
        assertThat(rec.lastD("behavioral_nodes")).isLessThanOrEqualTo(outputs * (inputs + 1));
    }

    // Was finding 14 of the audit (all 210 experiences graduated, one COGNITIVE node each, 30 -> 210 over the
    // seven days). Fixed by storage by kind: a node is a proposition (agent, subject, kind, valence sign), further
    // evidence strengthens it, and the corroborated cluster becomes one node counting its memories. Eight subjects,
    // one neutral observation kind each: eight nodes.
    @Test
    void consolidationMergesInsteadOfCopying() {
        var nodes = p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 100_000).withType(SubgraphTypes.COGNITIVE))
                             .stream().filter(n -> n.property("source-memory-id").isPresent()).toList();
        Report.println("S09 graduated nodes " + nodes.size() + " for " + rec.lastD("experiences") + " experiences; "
                       + "observation counts " + nodes.stream()
                               .map(n -> n.property(io.casehub.neocortex.mindmap.NodeActivity.OBSERVATION_COUNT).orElse("?"))
                               .toList());
        assertThat(rec.lastD("cognitive_nodes")).as("graduated nodes").isLessThan(SUBJECTS.length * 4);
        assertThat(nodes).hasSize(SUBJECTS.length);
        assertThat(nodes.stream().mapToInt(n -> Integer.parseInt(
                n.property(io.casehub.neocortex.mindmap.NodeActivity.OBSERVATION_COUNT).orElse("0"))).sum())
                .as("every experience counted once").isEqualTo(DAYS * PER_DAY);
    }

    @Disabled("FINDING 14 (remaining part): the experience store itself keeps all 210 episodes. Experiences are "
            + "evidence: their bound is how far back anything still reads them. Graduation reads them through the "
            + "cursor and a bounded per-subject evidence window, recurring-thought and gut-feeling probes read them "
            + "by recency, and no memory hygiene orchestrator is constructed in this pipeline, so nothing retires "
            + "old episodes. Retiring them needs the horizon of every reader, which is outside storage by kind.")
    @Test
    void theExperienceStoreDoesNotGrowWithoutBound() {
        assertThat(rec.lastD("experiences")).as("experiences kept").isLessThan(DAYS * PER_DAY);
    }
}
