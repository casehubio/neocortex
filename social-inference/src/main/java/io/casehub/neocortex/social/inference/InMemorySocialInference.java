package io.casehub.neocortex.social.inference;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Holds one {@link SocialMind} per observer in memory. Not thread-safe; callers serialise per game. */
public final class InMemorySocialInference implements SocialInference {

    private final Map<String, SocialMind> minds = new LinkedHashMap<>();

    @Override
    public void register(String observerId, GameSetup setup, ObserverKnowledge knowledge, InferenceParameters parameters) {
        if (!observerId.equals(knowledge.self())) {
            throw new IllegalArgumentException("observer id must match knowledge.self()");
        }
        minds.put(observerId, new SocialMind(setup, knowledge, parameters));
    }

    private SocialMind mind(String observerId) {
        SocialMind m = minds.get(observerId);
        if (m == null) {
            throw new IllegalArgumentException("no belief state for observer " + observerId);
        }
        return m;
    }

    @Override
    public ObservationOutcome witness(String observerId, SocialEvent event) {
        return mind(observerId).witness(event);
    }

    @Override
    public ObservationOutcome hear(String observerId, String tellerId, SocialEvent event) {
        return mind(observerId).hear(tellerId, event);
    }

    @Override
    public RoleBeliefs roleBeliefs(String observerId) {
        return mind(observerId).roleBeliefs();
    }

    @Override
    public SecondOrderBeliefs secondOrderBeliefs(String observerId) {
        return mind(observerId).secondOrderBeliefs();
    }

    @Override
    public ExposureReport exposure(String observerId) {
        return mind(observerId).exposure();
    }

    @Override
    public AllianceReport alliances(String observerId) {
        return mind(observerId).alliances();
    }

    @Override
    public BeliefExplanation explain(String observerId, String subject, int topN) {
        return mind(observerId).explain(subject, topN);
    }

    @Override
    public List<BeliefExplanation> explainAll(String observerId, int topN) {
        SocialMind m = mind(observerId);
        RoleBeliefs rb = m.roleBeliefs();
        return rb.players().stream()
                 .filter(b -> !b.player().equals(m.self()) && b.alive() && !b.certain()
                              && Math.abs(b.pTraitor() - b.prior()) > 1e-6)
                 .sorted(Comparator.comparingDouble(PlayerBelief::pTraitor).reversed()
                                   .thenComparing(PlayerBelief::player))
                 .map(b -> m.explain(b.player(), topN))
                 .toList();
    }

    @Override
    public SocialMindSnapshot snapshot(String observerId) {
        return mind(observerId).snapshot();
    }

    @Override
    public void restore(String observerId, SocialMindSnapshot snapshot) {
        if (!observerId.equals(snapshot.knowledge().self())) {
            throw new IllegalArgumentException("snapshot belongs to " + snapshot.knowledge().self());
        }
        minds.put(observerId, SocialMind.restore(snapshot));
    }
}
