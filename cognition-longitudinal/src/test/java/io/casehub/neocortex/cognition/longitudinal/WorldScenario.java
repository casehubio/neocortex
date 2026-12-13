package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ExperienceConsolidationPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;
import io.casehub.neocortex.social.inference.GameSetup;
import io.casehub.neocortex.social.inference.InferenceParameters;
import io.casehub.neocortex.social.inference.ObserverKnowledge;
import io.casehub.neocortex.social.inference.Role;
import io.casehub.neocortex.social.inference.SocialEvent;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Situations.*;

/**
 * A scripted two-agent world for the save-point tests: a hidden-role game among five players
 * (ava and ben are the agents; sam, mara and cal are people they talk to), a dreaded dated event
 * (the council vote, two days ahead), and every subsystem the pipeline has that keeps state over
 * time: interaction dynamics, anticipation, social inference, experience-memory hygiene, CAPS
 * learning through regulation, and a consolidation pass (experience graduation and behavioural
 * synthesis, then memory hygiene) every twelve simulated hours, on the simulated clock.
 *
 * <p>{@link #step(int)} is a pure function of the step index and the world state: two worlds that
 * start equal and run the same steps stay equal.
 */
public final class WorldScenario {

    public static final String AVA = "ava", BEN = "ben";
    public static final List<String> AGENTS = List.of(AVA, BEN);
    public static final List<String> PLAYERS = List.of(AVA, BEN, "sam", "mara", "cal");
    public static final Duration STEP = Duration.ofMinutes(20);
    /** A consolidation pass every 36 steps (twelve hours). */
    public static final int NIGHT = 36;

    public final LongRunPipeline p;
    public final ExperienceConsolidationPhase experience;
    public final BehavioralSynthesisPhase behavioural;

    private WorldScenario(LongRunPipeline p) {
        this.p = p;
        this.experience = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        this.behavioural = new BehavioralSynthesisPhase(p.mindMap, p.caps,
                new RuleBasedSituationClassifier(p.caps.topology()), 20, p.cbr, p.defaults);
        experience.setClock(p.clock);
        behavioural.setClock(p.clock);
    }

    /** The pipeline and its stores, with nothing in them yet: the "load a saved game" starting point. */
    public static WorldScenario empty(boolean deterministicIds) {
        var model = Situations.register(new ScriptedModel());
        var p = new LongRunPipeline(model, CognitionConfig.all(), LongRunPipeline.Options.all(), deterministicIds);
        p.addAgent(AVA, Profiles.NEUTRAL);
        p.addAgent(BEN, Profiles.ANXIOUS_CAUTIOUS);
        return new WorldScenario(p);
    }

    /** A new world at step 0: agents registered, CAPS initialised, the dated event in the graph. */
    public static WorldScenario fresh(boolean deterministicIds) {
        var w = empty(deterministicIds);
        var p = w.p;
        for (var agent : AGENTS) {p.initialiseCaps(agent);}
        var sg = p.mindMap.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), LongRunPipeline.TENANT);
        p.mindMap.addNode(NodeInput.of("the council vote", sg).withProperties(java.util.Map.of("visibility", "public"))
                                   .withValidFrom(LongRunPipeline.START.plus(Duration.ofDays(2)))
                                   .withPleasure(-0.7).withConfidence(Confidence.stated(1.0, LongRunPipeline.START)),
                          LongRunPipeline.TENANT);
        for (var agent : AGENTS) {
            p.core.socialBeliefs().register(agent, new GameSetup(PLAYERS, 1), ObserverKnowledge.faithful(agent),
                                            InferenceParameters.defaults());
        }
        return w;
    }

    static final String[][] EVENTS = {
            {FRIENDLY, T_FRIENDLY, "sam"}, {AVERSIVE, T_AVERSIVE, "mara"}, {MILD_NEG, T_MILD_NEG, "sam"},
            {null, null, null}, {AVERSIVE, T_AVERSIVE, "mara"}, {MILD_POS, T_MILD_POS, "cal"},
            {null, null, null}, {COLD, T_COLD, "sam"}, {REPAIR, T_REPAIR, "sam"}};

    /** Step {@code i}: social events, one agent's tick (and the experience it leaves), and at night consolidation. */
    public void step(int i) {
        String agent = AGENTS.get(i % 2);
        int round = i / 12 + 1;
        if (i % 6 == 1) {
            p.core.socialBeliefs().witness(agent, SocialEvent.accused(round, i * 10L, "mara", agent), null);
            p.core.socialBeliefs().witness(agent, SocialEvent.defended(round, i * 10L + 1, "sam", agent), null);
        }
        if (i % 24 == 13) {
            p.core.socialBeliefs().witness(agent, SocialEvent.voted(round, i * 10L + 2, "cal", "sam"), null);
        }
        if (i == 50) {
            p.core.socialBeliefs().witness(agent, SocialEvent.banished(round, i * 10L + 3, "cal", Role.TRAITOR), null);
        }
        String key, text, partner;
        if (i == 40) {
            key = BETRAYAL; text = T_BETRAYAL; partner = "sam";
        } else if (i == 44) {
            key = APOLOGY; text = T_APOLOGY; partner = "sam";
        } else {
            var e = EVENTS[(i / 2) % EVENTS.length];
            key = e[0]; text = e[1]; partner = e[2];
        }
        String observation = key == null ? null
                : (key.equals(AVERSIVE) || key.equals(BETRAYAL) || key.equals(APOLOGY) ? same(key, text) : obs(key, text, i));
        p.step(agent, STEP, observation, partner);
        if (observation != null) {
            p.memory.store(MemoryInput.of(Subject.of("agent", agent), ExperienceEvents.DOMAIN, LongRunPipeline.TENANT,
                                          text + " (" + i + ")")
                                      .withAttributes(Map.of("event-type", "observation", "subject", partner)));
        }
        if ((i + 1) % NIGHT == 0) {consolidate();}
    }

    /** One consolidation pass on the simulated clock, then memory hygiene for every agent. */
    public void consolidate() {
        for (var phase : List.of(experience, behavioural)) {
            phase.beginTick();
            phase.run(LongRunPipeline.TENANT, List.of());
            phase.signals();
        }
        for (var agent : AGENTS) {p.core.memoryHygiene().tick(agent, LongRunPipeline.TENANT);}
    }

    public void run(int from, int to) {
        for (int i = from; i < to; i++) {step(i);}
    }
}
