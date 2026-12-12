package io.casehub.neocortex.cognition.social;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.mindmap.intelligence.tom.BehaviorType;
import io.casehub.neocortex.mindmap.intelligence.tom.ThreatLevel;
import io.casehub.neocortex.social.inference.AllianceReport;
import io.casehub.neocortex.social.inference.Betrayal;
import io.casehub.neocortex.social.inference.CharacterStateSignal;
import io.casehub.neocortex.social.inference.ExposureEntry;
import io.casehub.neocortex.social.inference.ExposureReport;
import io.casehub.neocortex.social.inference.GameSetup;
import io.casehub.neocortex.social.inference.InferenceParameters;
import io.casehub.neocortex.social.inference.ObservationOutcome;
import io.casehub.neocortex.social.inference.ObserverKnowledge;
import io.casehub.neocortex.social.inference.RoleBeliefs;
import io.casehub.neocortex.social.inference.SocialEvent;
import io.casehub.neocortex.social.inference.SocialInference;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Connects what an agent has worked out about the people around it — who it suspects, who it
 * thinks suspects it, whom it trusts, who has turned on it — to the rest of its cognition.
 *
 * <p>The host reports each thing an agent sees or is told through {@link #witness} and
 * {@link #hear}. One call updates the agent's beliefs about roles and, through the supplied
 * {@link CharacterReadings}, its reading of how the people involved are feeling. On each tick
 * the agent's current position is read once and used in four places:
 *
 * <ul>
 *   <li><b>Mood.</b> Being suspected is held as a standing fear, for as long as it lasts.</li>
 *   <li><b>Situation.</b> Being suspected and being betrayed are situation inputs
 *       ({@code social_threat}, {@code betrayal}) to the personality network.</li>
 *   <li><b>Trust.</b> Trust earned or lost by what a person has done is the trust used when
 *       the agent deals with that person.</li>
 *   <li><b>Prompt.</b> {@link SocialBeliefsPromptSection} describes the position.</li>
 * </ul>
 *
 * <p>One {@link SocialInference} serves one group of people; an agent is known to it by its
 * agent id. Acts only while the {@code socialInference} flag is on and the agent is registered.
 */
public final class SocialBeliefs implements CognitionTickParticipant {

    /** Name of the standing mood bias this participant owns. */
    public static final String MOOD_BIAS = "exposure";
    /**
     * Share of a full fear that standing suspicion puts on mood. Half, as for anticipation:
     * a threat that has not yet come to anything is felt, and less than the event. Design choice.
     */
    static final double MOOD_SHARE = 0.5;
    /** Below this, being suspected is not felt at all. Design choice. */
    static final double FELT_FLOOR = 0.05;
    /**
     * A betrayal is felt as a situation in the round it happens and the one after. Design
     * choice; after that it lives on in trust and in belief.
     */
    static final int BETRAYAL_ROUNDS = 1;

    /** Receives the agent's reading of a person from something that person did. */
    @FunctionalInterface
    public interface CharacterReadings {
        void observe(String characterId, BehaviorType behavior, ThreatLevel threat);
    }

    /**
     * An agent's social position as of its last tick.
     *
     * @param exposureFelt how suspected the agent is, above what anyone would be, in [0, 1]
     * @param betrayalFelt how sharply it has just been betrayed, in [0, 1]
     * @param recentBetrayals betrayals of this agent that are still fresh
     */
    public record Position(RoleBeliefs beliefs, ExposureReport exposure, AllianceReport alliances,
                           double exposureFelt, double betrayalFelt, List<Betrayal> recentBetrayals,
                           int round) {}

    private record Registration(GameSetup setup, ObserverKnowledge knowledge) {}

    private final SocialInference inference;
    private final @Nullable MoodOrchestrator mood;
    private final CognitionConfig config;
    private final Map<String, Registration> registered = new ConcurrentHashMap<>();
    private final Map<String, Integer> rounds = new ConcurrentHashMap<>();
    private final Map<String, Position> positions = new ConcurrentHashMap<>();

    public SocialBeliefs(SocialInference inference, @Nullable MoodOrchestrator mood, CognitionConfig config) {
        this.inference = inference;
        this.mood = mood;
        this.config = config;
    }

    /** Starts an agent's beliefs about a group. The agent must be one of the players. */
    public void register(String agentId, GameSetup setup, ObserverKnowledge knowledge, InferenceParameters parameters) {
        inference.register(agentId, setup, knowledge, parameters);
        registered.put(agentId, new Registration(setup, knowledge));
        rounds.put(agentId, 0);
        positions.remove(agentId);
    }

    public boolean isRegistered(String agentId) {
        return registered.containsKey(agentId);
    }

    /** The agent saw this happen. */
    public ObservationOutcome witness(String agentId, SocialEvent event, @Nullable CharacterReadings readings) {
        return applied(agentId, event, inference.witness(agentId, event), readings);
    }

    /** The agent was told this happened; how far it believes it depends on who told it. */
    public ObservationOutcome hear(String agentId, String tellerId, SocialEvent event,
                                   @Nullable CharacterReadings readings) {
        return applied(agentId, event, inference.hear(agentId, tellerId, event), readings);
    }

    private ObservationOutcome applied(String agentId, SocialEvent event, ObservationOutcome outcome,
                                       @Nullable CharacterReadings readings) {
        rounds.merge(agentId, event.round(), Math::max);
        if (readings != null) {
            for (CharacterStateSignal signal : outcome.characterStates()) {
                if (signal.characterId().equals(agentId)) {continue;}
                readings.observe(signal.characterId(),
                                 BehaviorType.valueOf(signal.behavior().name()),
                                 ThreatLevel.valueOf(signal.threat().name()));
            }
        }
        return outcome;
    }

    @Override
    public void tick(CognitionTickContext context) {
        String agentId = context.agentId();
        if (!config.socialInferenceEnabled() || !isRegistered(agentId)) {return;}
        Position position = read(agentId);
        positions.put(agentId, position);
        if (mood == null) {return;}
        if (position.exposureFelt() < FELT_FLOOR) {
            mood.clearStandingBias(MOOD_BIAS, agentId, context.tenantId());
        } else {
            var fear = AlmaPadTable.project(EmotionType.FEAR, position.exposureFelt() * MOOD_SHARE);
            if (io.casehub.neocortex.cognition.core.SignalTracer.tracing()) {
                io.casehub.neocortex.cognition.core.SignalTracer.hop(context.tenantId(), agentId, "social.exposure", java.util.Map.of(
                        "exposureFelt", position.exposureFelt(), "share", MOOD_SHARE,
                        "p", fear.pleasure(), "a", fear.arousal(), "d", fear.dominance()));
            }
            mood.setStandingBias(MOOD_BIAS, agentId, context.tenantId(),
                                 fear.pleasure(), fear.arousal(), fear.dominance());
        }
    }

    private Position read(String agentId) {
        var setup = registered.get(agentId).setup();
        int round = rounds.getOrDefault(agentId, 0);
        var beliefs = inference.roleBeliefs(agentId);
        var exposure = inference.exposure(agentId);
        var alliances = inference.alliances(agentId);
        var fresh = alliances.betrayals().stream()
                             .filter(b -> b.betrayed().equals(agentId) && b.round() >= round - BETRAYAL_ROUNDS)
                             .toList();
        double betrayal = fresh.stream().mapToDouble(b -> b.trustBefore() - b.trustAfter()).max().orElse(0.0);
        return new Position(beliefs, exposure, alliances, exposureFelt(exposure, beliefs, setup),
                            clamp01(betrayal), fresh, round);
    }

    /**
     * How suspected the agent is. Suspicion at the rate anyone would be suspected counts as
     * none; certainty counts as one. The person who suspects it most and the room as a whole
     * count equally: one accuser is a worry, a room of them is a vote. Only the living count.
     * The equal weighting is a design choice.
     */
    static double exposureFelt(ExposureReport exposure, RoleBeliefs beliefs, GameSetup setup) {
        double base = (double) setup.traitorCount() / setup.players().size();
        double max = 0.0, sum = 0.0;
        int n = 0;
        for (ExposureEntry e : exposure.entries()) {
            if (!alive(beliefs, e.holder())) {continue;}
            double excess = clamp01((e.suspicionOfMe() - base) / (1.0 - base));
            max = Math.max(max, excess);
            sum += excess;
            n++;
        }
        return n == 0 ? 0.0 : 0.5 * max + 0.5 * (sum / n);
    }

    private static boolean alive(RoleBeliefs beliefs, String player) {
        return beliefs.players().stream().filter(b -> b.player().equals(player)).findFirst()
                      .map(b -> b.alive()).orElse(true);
    }

    /** The agent's social position as of its last tick, if it has one. */
    public @Nullable Position position(String agentId) {
        return config.socialInferenceEnabled() ? positions.get(agentId) : null;
    }

    /** Situation inputs for the personality network: being suspected and being betrayed. */
    public Map<String, Double> capsInputs(String agentId) {
        Position p = position(agentId);
        if (p == null) {return Map.of();}
        var inputs = new java.util.HashMap<String, Double>();
        if (p.exposureFelt() >= FELT_FLOOR) {inputs.put("social_threat", p.exposureFelt());}
        if (p.betrayalFelt() >= FELT_FLOOR) {inputs.put("betrayal", p.betrayalFelt());}
        return inputs;
    }

    /**
     * How far the agent trusts someone on the evidence of what they have done, in [0, 1], or
     * empty when it has no evidence-based view of them.
     */
    public OptionalDouble trust(String agentId, String otherId) {
        Position p = position(agentId);
        if (p == null) {return OptionalDouble.empty();}
        double t = p.alliances().trust(agentId, otherId);
        return Double.isNaN(t) ? OptionalDouble.empty() : OptionalDouble.of(t);
    }

    /**
     * A save point for an agent's beliefs about the group.
     *
     * @param round the latest round the agent has seen anything from
     */
    public record Saved(GameSetup setup, io.casehub.neocortex.social.inference.SocialMindSnapshot mind, int round) {}

    /** The agent's beliefs as plain values, or null when it is not registered. */
    public @Nullable Saved snapshot(String agentId) {
        var r = registered.get(agentId);
        if (r == null) {return null;}
        return new Saved(r.setup(), inference.snapshot(agentId), rounds.getOrDefault(agentId, 0));
    }

    /**
     * Replaces the agent's beliefs with saved ones. Its position is read afresh on its next
     * tick; until then it has none.
     */
    public void restore(String agentId, Saved saved) {
        inference.restore(agentId, saved.mind());
        registered.put(agentId, new Registration(saved.setup(), saved.mind().knowledge()));
        rounds.put(agentId, saved.round());
        positions.remove(agentId);
    }

    /**
     * Stops acting for the agent: its registration, round and position are dropped. The inference
     * engine has no way to drop an observer, so what it holds for the agent stays there unused
     * until the agent is registered or restored again.
     */
    public void forget(String agentId) {
        registered.remove(agentId);
        rounds.remove(agentId);
        positions.remove(agentId);
    }

    /** The agent's own role and what it began knowing. */
    public @Nullable ObserverKnowledge knowledge(String agentId) {
        var r = registered.get(agentId);
        return r == null ? null : r.knowledge();
    }

    public SocialInference inference() {
        return inference;
    }

    private static double clamp01(double x) {
        return Math.max(0.0, Math.min(1.0, x));
    }
}
