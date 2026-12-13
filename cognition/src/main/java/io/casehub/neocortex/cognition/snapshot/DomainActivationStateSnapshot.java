package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.core.DomainActivationSnapshot;
import io.casehub.neocortex.cognitive.index.DomainCorrelation;
import io.casehub.neocortex.cognitive.index.DomainPair;
import io.casehub.neocortex.cognitive.index.DomainSignal;
import io.casehub.neocortex.cognitive.index.EventImpact;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One agent's cross-domain picture (which of its own domains move together) and when it was last
 * computed, as held by {@code DomainActivationParticipant}.
 *
 * <p>It is saved, not recomputed: the picture is computed only after a consolidation, over a window
 * that ends at the moment of computing, so an agent restored later would otherwise either have no
 * picture (no consolidation seen yet in the new pipeline) or a different one (a later window).
 *
 * <p>The live picture keys its maps by a pair of subgraph ids; JSON object keys are strings, so here
 * each pair-keyed map is a list of entries naming the two ids.
 *
 * @param lastComputedAt when the picture was last computed for this agent (the consolidation gate)
 * @param picture        the picture, or null when the agent has none
 */
public record DomainActivationStateSnapshot(@Nullable Instant lastComputedAt, @Nullable Picture picture) {

    public record PairCorrelation(String subgraphIdA, String subgraphIdB, DomainCorrelation correlation) {}

    public record PairMoodCorrelations(String subgraphIdA, String subgraphIdB,
                                       Map<String, DomainCorrelation> correlations) {}

    public record PairExperienceImpacts(String subgraphIdA, String subgraphIdB, Map<String, EventImpact> impacts) {}

    public record Picture(List<PairCorrelation> pairwiseCorrelations,
                          List<PairMoodCorrelations> moodCorrelations,
                          List<PairExperienceImpacts> experienceImpacts,
                          Map<String, DomainSignal> domainSignals,
                          Map<String, String> subgraphNames,
                          Instant computedAt) {}

    /** The saved form of a live picture; null for null. */
    public static @Nullable Picture pictureOf(@Nullable DomainActivationSnapshot live) {
        if (live == null) {return null;}
        var pairs = new ArrayList<PairCorrelation>();
        live.pairwiseCorrelations().forEach((p, c) -> pairs.add(new PairCorrelation(p.subgraphIdA(), p.subgraphIdB(), c)));
        var mood = new ArrayList<PairMoodCorrelations>();
        live.moodCorrelations().forEach((p, m) ->
                mood.add(new PairMoodCorrelations(p.subgraphIdA(), p.subgraphIdB(), new LinkedHashMap<>(m))));
        var impacts = new ArrayList<PairExperienceImpacts>();
        live.experienceImpacts().forEach((p, m) ->
                impacts.add(new PairExperienceImpacts(p.subgraphIdA(), p.subgraphIdB(), new LinkedHashMap<>(m))));
        return new Picture(pairs, mood, impacts, new LinkedHashMap<>(live.domainSignals()),
                           new LinkedHashMap<>(live.subgraphNames()), live.computedAt());
    }

    /** The live picture this saved form stands for; null when there is none. */
    public @Nullable DomainActivationSnapshot livePicture() {
        if (picture == null) {return null;}
        var pairs = new LinkedHashMap<DomainPair, DomainCorrelation>();
        for (var e : picture.pairwiseCorrelations()) {
            pairs.put(new DomainPair(e.subgraphIdA(), e.subgraphIdB()), e.correlation());
        }
        var mood = new LinkedHashMap<DomainPair, Map<String, DomainCorrelation>>();
        for (var e : picture.moodCorrelations()) {
            mood.put(new DomainPair(e.subgraphIdA(), e.subgraphIdB()), new LinkedHashMap<>(e.correlations()));
        }
        var impacts = new LinkedHashMap<DomainPair, Map<String, EventImpact>>();
        for (var e : picture.experienceImpacts()) {
            impacts.put(new DomainPair(e.subgraphIdA(), e.subgraphIdB()), new LinkedHashMap<>(e.impacts()));
        }
        return new DomainActivationSnapshot(pairs, mood, impacts, new LinkedHashMap<>(picture.domainSignals()),
                                            new LinkedHashMap<>(picture.subgraphNames()), picture.computedAt());
    }
}
