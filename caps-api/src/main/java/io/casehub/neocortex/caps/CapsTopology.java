package io.casehub.neocortex.caps;

import java.util.List;
import java.util.Map;

/**
 * The species-level CAPS network.
 *
 * @param competitionGroups sets of incompatible output tendencies that inhibit each other while
 *                          settling; empty for a purely additive network
 */
public record CapsTopology(
    int version,
    Map<String, CapsNode> nodes,
    List<CapsConnection> connections,
    Map<String, DispositionModifier> dispositionModifiers,
    List<DistortionDefinition> distortions,
    WeightUpdateParameters weightUpdate,
    List<CompetitionGroup> competitionGroups
) {
    public CapsTopology {
        competitionGroups = competitionGroups == null ? List.of() : List.copyOf(competitionGroups);
    }

    /** A topology without response competition (the form used before competition groups existed). */
    public CapsTopology(int version,
                        Map<String, CapsNode> nodes,
                        List<CapsConnection> connections,
                        Map<String, DispositionModifier> dispositionModifiers,
                        List<DistortionDefinition> distortions,
                        WeightUpdateParameters weightUpdate) {
        this(version, nodes, connections, dispositionModifiers, distortions, weightUpdate, List.of());
    }
}
