package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.CompetitionGroup;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.memory.mood.MoodBaseline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SeedContentPlanner {

    private SeedContentPlanner() {}

    public static List<SeedContentUnit> plan(
            List<ArchetypalSituation> situations,
            CapsEngine engine,
            AgentCapsState state,
            MoodBaseline baseline,
            GenerationConfig config) {

        var units = new ArrayList<SeedContentUnit>();
        var groups = engine.topology().competitionGroups();

        for (var situation : situations) {
            var inputActivations = Map.of(situation.inputNodeId(), situation.activationLevel());
            SettlingResult result = engine.settle(state, inputActivations);

            // PROVENANCE(seed.plan.dominantAttractor): unsourced — only the strongest attractor of a settling becomes seed content; register.
            var dominant = result.attractors().stream()
                    .max(Comparator.comparingDouble(CapsAttractor::strength))
                    .orElse(null);

            if (dominant == null || dominant.strength() < config.attractorStrengthThreshold()) {
                continue;
            }

            var competitionOutcomes = resolveCompetitionOutcomes(result.activations(), groups);
            var pad = AttractorPadMapper.derive(dominant.nodeId(), competitionOutcomes, baseline);
            var tendency = mapActionTendency(dominant.nodeId());

            units.add(new SeedContentUnit(
                    situation.inputNodeId(),
                    situation.category(),
                    dominant.nodeId(),
                    dominant.strength(),
                    competitionOutcomes,
                    pad.pleasure(), pad.arousal(), pad.dominance(),
                    tendency,
                    situation.seedDomain(),
                    null, null
            ));

            if (units.size() >= config.maxSeedMemories()) break;
        }

        return List.copyOf(units);
    }

    // PROVENANCE(seed.plan.competitionOutcomes): engineering choice — winner per competition group; stored on the unit, read by nothing yet (unfinished wiring); register.
    private static Map<String, Double> resolveCompetitionOutcomes(
            Map<String, Double> activations, List<CompetitionGroup> groups) {
        var outcomes = new LinkedHashMap<String, Double>();
        for (var group : groups) {
            String winner = null;
            double best = Double.NEGATIVE_INFINITY;
            for (var member : group.members()) {
                double act = activations.getOrDefault(member, 0.0);
                if (act > best) {
                    best = act;
                    winner = member;
                }
            }
            if (winner != null && best > 0) {
                outcomes.put(winner, best);
            }
        }
        return outcomes;
    }

    // PROVENANCE(seed.plan.actionTendency): unsourced — attractor to action tendency; unlisted attractors give approach; register.
    static String mapActionTendency(String attractor) {
        return switch (attractor) {
            case "approach", "cautious_approach" -> "approach";
            case "withdraw", "distance_maintain" -> "avoidance";
            case "fight", "assert" -> "antagonistic";
            case "flight" -> "escape";
            case "freeze" -> "inhibition";
            case "fawn", "submit" -> "submission";
            case "explore" -> "exploration";
            case "persist" -> "perseverance";
            case "rebel" -> "resistance";
            default -> "approach";
        };
    }
}
