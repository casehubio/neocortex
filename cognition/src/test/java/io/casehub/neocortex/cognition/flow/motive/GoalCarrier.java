package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognition.appraisal.PerceivedSituation;
import io.casehub.neocortex.cognition.appraisal.SalienceContext;
import io.casehub.neocortex.cognition.appraisal.SalienceStrategy;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.ColdStartSeeder;
import io.casehub.neocortex.cognition.core.MotiveCoreAccess;
import io.casehub.neocortex.cognition.core.SeedResult;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.MotiveAccess;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.goal.CognitiveGoalOrchestrator;
import io.casehub.neocortex.cognition.goal.DriveGoalMapper;
import io.casehub.neocortex.cognition.salience.ConcernBasedSalienceStrategy;
import io.casehub.neocortex.cognition.salience.EntityAwareSalienceStrategy;
import io.casehub.neocortex.cognitive.eidos.EidosCognitiveProfileBridge;
import io.casehub.neocortex.cognitive.index.AffinityProfile;
import io.casehub.neocortex.cognitive.index.BehavioralDefaults;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.seeding.synthetic.CognitiveGraphColdStartSeeder;
import io.casehub.neocortex.memory.seeding.synthetic.CognitiveGraphGenerator;
import io.casehub.neocortex.memory.seeding.synthetic.GenerationConfig;
import io.casehub.neocortex.memory.seeding.synthetic.GenerationRequest;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeOwnership;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalPrioritizationPhase;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;

/**
 * The reader stage's carrier (protocol section 13.3): the candidate's level is written to the agent's own goal
 * node, the one the real cold-start seeder wrote from the agent's declared affinity. Lasting strength is read from
 * the agent's affinity profile. Test scope; the pipeline's readers and the seeder are used unchanged. Nothing here
 * writes a word into a goal: the goal text is the seeder's.
 */
public final class GoalCarrier {

    /** S0: status as seeded, level to {@code priority}. S1: status active, {@code priority}. S2: active, {@code urgency}. */
    public enum Arm {
        S0, S1, S2;

        String property() {return this == S2 ? "urgency" : "priority";}
    }

    public static final String ALPHA = "alpha", BRAVO = "bravo", ZULU = "zulu";
    public static final Duration STEP = Duration.ofHours(2);
    public static final String KEY = "note", TEXT = "talk of alpha and bravo", PARTNER = "mara";

    /** An agent of the stage: its descriptor and the affinities its profile declares (null: none declared). */
    public record Agent(String id, AgentDescriptor descriptor, List<SeededAffinity> affinities) {}

    /** One line of the prompt's goal list. */
    public record Line(String text, double number, String drive) {}

    /** What one step showed. {@code nodeRead}: the goal nodes as the tick read them; {@code node}: after the write. */
    public record Seen(List<Line> prompt, List<String> surfaced, List<String> surfacedOwners, Map<String, Double> salience,
                       List<String> concerns, Map<String, Map<String, String>> nodeRead, Map<String, Map<String, String>> node,
                       MotiveState state) {
        /** Index of the affinity goal's line in the prompt list, or -1. */
        public int index(String domain) {
            for (int i = 0; i < prompt.size(); i++) {
                if (prompt.get(i).text().equals(goalText(domain))) {return i;}
            }
            return -1;
        }

        public Double number(String domain) {
            int i = index(domain);
            return i < 0 ? null : prompt.get(i).number();
        }

        /** TRUE when a's line is above b's; null when either line is missing. */
        public Boolean above(String a, String b) {
            int ia = index(a), ib = index(b);
            return ia < 0 || ib < 0 ? null : ia < ib;
        }

        public Double read(String domain, String property) {
            var p = nodeRead.get(domain);
            return p == null || p.get(property) == null ? null : Double.parseDouble(p.get(property));
        }

        public boolean concern(String domain) {return concerns != null && concerns.contains(goalText(domain));}

        /** Everything a reader showed, as one text. */
        public String readers() {return "prompt " + prompt + " surfaced " + surfaced + " salience " + new TreeMap<>(salience) + " concerns " + concerns;}
    }

    /** The seeder's text for an affinity with no content and no subdomain. */
    public static String goalText(String domain) {return "Explore and grow in " + domain;}

    public record Save(Map<String, MotiveState> states, Set<String> activated) {}

    public final FlowHost host;
    public final MotiveCandidate candidate;
    public final Arm arm;
    public final List<String> seedLog;
    private final List<List<String>> concernSink;
    private final GoalPrioritizationPhase phase;
    private final Map<String, MotiveState> states = new TreeMap<>();
    private final Set<String> activated = new TreeSet<>();

    private GoalCarrier(FlowHost host, MotiveCandidate candidate, Arm arm, List<List<String>> concernSink, List<String> seedLog) {
        this.host = host;
        this.candidate = candidate;
        this.arm = arm;
        this.concernSink = concernSink;
        this.seedLog = seedLog;
        this.phase = new GoalPrioritizationPhase(host.mindMap, host.clock);
    }

    /**
     * A host whose agents have a registered profile (descriptor view and declared affinities), the real cold-start
     * seeder, and a recording salience strategy over the default composition.
     */
    public static GoalCarrier create(FlowHost.Path path, MotiveCandidate candidate, Arm arm, List<Agent> agents, DriveGoalMapper mapper) {
        return create(path, candidate, arm, agents, mapper, h -> {});
    }

    /** As above; {@code moreBeans} registers further host beans (they displace the production defaults), protocol 17.4. */
    public static GoalCarrier create(FlowHost.Path path, MotiveCandidate candidate, Arm arm, List<Agent> agents, DriveGoalMapper mapper,
                                     java.util.function.Consumer<FlowHost> moreBeans) {
        return create(path, candidate, arm, agents, mapper, moreBeans, null);
    }

    /**
     * As above; a non-null {@code seedConfig} replaces the real seeder's {@code GenerationConfig.defaults()} (protocol
     * 19.2, candidate Sn; observables 10.1). {@link CognitiveGraphColdStartSeeder} takes no config, so its
     * {@code seed} is followed here step by step around the real generator.
     */
    public static GoalCarrier create(FlowHost.Path path, MotiveCandidate candidate, Arm arm, List<Agent> agents, DriveGoalMapper mapper,
                                     java.util.function.Consumer<FlowHost> moreBeans, GenerationConfig seedConfig) {
        var concernSink = new ArrayList<List<String>>();
        var seedLog = new ArrayList<String>();
        var seeder = new ColdStartSeeder[1];
        var h = new FlowHost(path, CognitionConfig.all(), false, host -> {
            var profiles = new ArrayList<CognitiveDefaults>();
            for (Agent a : agents) {
                var behavioral = a.affinities() == null ? null
                        : new BehavioralDefaults(null, null, null, null, null, new AffinityProfile(a.affinities(), null), null);
                profiles.add(new CognitiveDefaults(a.id(), TENANT, null, EidosCognitiveProfileBridge.toDescriptorView(a.descriptor()),
                                                   null, null, null, behavioral, null));
            }
            host.beans.put(EffectiveCognitiveDefaults.class,
                           EffectiveCognitiveDefaults.forTesting(host.clock, profiles.toArray(CognitiveDefaults[]::new)));
            // The default composition (CognitionDefaultBeans.salienceStrategy with a MindMap store), recorded.
            var inner = new EntityAwareSalienceStrategy(new ConcernBasedSalienceStrategy());
            host.beans.put(SalienceStrategy.class, new SalienceStrategy() {
                @Override public PerceivedSituation perceive(SalienceContext context) {
                    concernSink.add(context.activeConcerns().stream().map(m -> m.text()).toList());
                    return inner.perceive(context);
                }
            });
            seeder[0] = new ColdStartSeeder() {
                private CognitiveGraphColdStartSeeder real;

                @Override public SeedResult seed(String agentId, String tenantId) {
                    if (real == null) {
                        real = new CognitiveGraphColdStartSeeder(host.beans.get(EffectiveCognitiveDefaults.class), host.mindMap,
                                                                 host.memory, host.beans.get(CapsEngine.class), null);
                    }
                    var result = seedConfig == null ? real.seed(agentId, tenantId) : seedWith(host, agentId, tenantId, seedConfig);
                    seedLog.add(agentId + " " + result);
                    return result;
                }
            };
            host.beans.put(ColdStartSeeder.class, seeder[0]);
            if (mapper != null) {host.beans.put(DriveGoalMapper.class, mapper);}
            moreBeans.accept(host);
        }, MotiveCoreAccess::enableColdStart);
        if (path == FlowHost.Path.BUILDER) {MotiveCoreAccess.configureColdStart(h.core, seeder[0]);}
        for (Agent a : agents) {h.descriptors.put(a.id(), a.descriptor());}
        return new GoalCarrier(h, candidate, arm, concernSink, seedLog);
    }

    /** {@code CognitiveGraphColdStartSeeder.seed} as read on 2026-12-15, with the given config in place of the defaults. */
    private static SeedResult seedWith(FlowHost host, String agentId, String tenantId, GenerationConfig config) {
        if (!host.memory.query(MemoryQuery.forSubject(Subject.of("agent", agentId), new MemoryDomain("experience"), tenantId).withLimit(1)).isEmpty()) {
            return SeedResult.ALREADY_SEEDED;
        }
        var defaults = host.beans.get(EffectiveCognitiveDefaults.class).forAgentOrDefaults(tenantId, agentId);
        var disposition = defaults.descriptor() != null ? defaults.descriptor().disposition() : null;
        if (disposition == null) {return SeedResult.NOTHING_TO_SEED;}
        var result = new CognitiveGraphGenerator().generate(new GenerationRequest(agentId, tenantId, defaults, disposition, host.mindMap, host.memory,
                                                                                  host.beans.get(CapsEngine.class), null, config));
        return new SeedResult(result.memoriesCreated() + result.affectPointsCreated(),
                              result.cognitiveNodesCreated() + result.behaviouralNodesCreated() + result.affinityGoalsCreated(), false);
    }

    /** How many appraisal calls the recording salience strategy has seen. */
    int concernCalls() {return concernSink.size();}

    /** The concern texts of the appraisal calls from index {@code from} on, in order. */
    List<List<String>> concernsSince(int from) {return List.copyOf(concernSink.subList(from, concernSink.size()));}

    /** Seats the agent with the strengths its profile declares. */
    public GoalCarrier seat(String agent) {
        var s = new MotiveState();
        for (var a : declared(agent)) {s.with(a.domain(), a.strength(), 1.0);}
        states.put(agent, s);
        return this;
    }

    public List<SeededAffinity> declared(String agent) {
        var profile = host.beans.get(EffectiveCognitiveDefaults.class).forAgentOrDefaults(TENANT, agent).affinityProfile();
        return profile == null ? List.of() : profile.seeded();
    }

    public GoalCarrier clock(String agent, String motive, int stepsSinceMet) {
        states.get(agent).clock(motive, stepsSinceMet);
        return this;
    }

    public MotiveState state(String agent) {return states.get(agent);}

    /** One host step, then (S1, S2) the status on the first step, then the candidate's update and the node write. */
    public Seen step(String agent, Marks marks) {
        var nodeRead = nodes(agent);
        int before = concernSink.size();
        host.step(agent, STEP, KEY, TEXT, PARTNER);
        var concerns = concernSink.size() > before ? concernSink.get(concernSink.size() - 1) : null;
        // What the tick showed is read here, before anything is written for this step: the prompt of tick k must
        // not show a level that the events of step k produced.
        var prompt = promptGoals(agent);
        var surfaced = new ArrayList<String>();
        var owners = new ArrayList<String>();
        host.beans.get(CognitiveGoalOrchestrator.class).currentState(agent, TENANT).ifPresent(state -> state.goals().forEach(ge -> {
            surfaced.add(ge.goal().name());
            owners.add(String.valueOf(NodeOwnership.owner(ge.goal())));
        }));
        var salience = Map.copyOf(host.core.appraisalParticipant().currentConcernSalience(agent, TENANT));
        if (arm != Arm.S0 && activated.add(agent)) {
            for (var n : affinityGoals(agent)) {
                host.mindMap.updateNode(n.id(), NodeUpdate.empty().withPropertiesToSet(Map.of("status", "active")), TENANT);
            }
        }
        var s = states.get(agent);
        if (s != null) {
            candidate.afterStep(s, marks);
            for (var e : candidate.levels(s).entrySet()) {
                var node = affinityGoal(agent, e.getKey());
                if (node == null) {continue;}
                String value = Double.toString(e.getValue());
                if (!value.equals(node.properties().get(arm.property()))) {
                    host.mindMap.updateNode(node.id(), NodeUpdate.empty().withPropertiesToSet(Map.of(arm.property(), value)), TENANT);
                }
            }
        }
        return new Seen(prompt, surfaced, owners, salience, concerns, nodeRead, nodes(agent), s == null ? null : s.copy());
    }

    /** A consolidation pass: the candidate's boundary, then the real goal-prioritisation phase. */
    public void pass() {
        states.values().forEach(candidate::atBoundary);
        phase.beginTick();
        phase.run(TENANT, List.of());
    }

    public Save save() {
        var out = new TreeMap<String, MotiveState>();
        states.forEach((a, s) -> out.put(a, s.copy()));
        return new Save(out, new TreeSet<>(activated));
    }

    public void restore(Save saved) {
        states.clear();
        saved.states().forEach((a, s) -> states.put(a, s.copy()));
        activated.clear();
        activated.addAll(saved.activated());
    }

    // ------------------------------------------------------------------ what a test reads

    public List<MindMapNode> goalNodes(String agent) {
        return host.mindMap.search(MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.GOAL).withPropertyFilter("agent-id", agent));
    }

    public List<MindMapNode> affinityGoals(String agent) {
        return goalNodes(agent).stream().filter(n -> n.properties().get("source-affinity") != null).toList();
    }

    public MindMapNode affinityGoal(String agent, String domain) {
        return affinityGoals(agent).stream().filter(n -> domain.equals(n.properties().get("source-affinity"))).findFirst().orElse(null);
    }

    /** Domain to the affinity goal's priority, urgency, status, importance and name (absent ones left out). */
    public Map<String, Map<String, String>> nodes(String agent) {
        var out = new TreeMap<String, Map<String, String>>();
        for (var n : affinityGoals(agent)) {
            var p = new TreeMap<String, String>();
            for (String key : List.of("priority", "urgency", "status", "importance")) {
                if (n.properties().get(key) != null) {p.put(key, n.properties().get(key));}
            }
            p.put("name", n.name());
            out.put(n.properties().get("source-affinity"), p);
        }
        return out;
    }

    /** Every goal node of the agent: name to priority, urgency and status, in name order. */
    public String allGoals(String agent) {
        var out = new TreeMap<String, String>();
        int i = 0;
        for (var n : goalNodes(agent)) {
            out.put(n.name() + "#" + (out.containsKey(n.name() + "#0") ? ++i : 0),
                    "p=" + n.properties().get("priority") + " u=" + n.properties().get("urgency") + " s=" + n.properties().get("status"));
        }
        return goalNodes(agent).size() + " " + out;
    }

    private static final Pattern LINE = Pattern.compile("^- (?:\\[[^\\]]*\\] )?(.*?)(?: \\(reminded \\d+ times\\))? \\[priority: (-?[0-9.]+)(?:, drive: (\\w+))?\\]$");

    /** The lines of the {@code Your current goals:} block of the agent's prompt, in order. */
    public List<Line> promptGoals(String agent) {
        var out = new ArrayList<Line>();
        boolean in = false;
        for (String line : MotiveAccess.render(host, agent, PARTNER).lines().toList()) {
            if (line.endsWith("Your current goals:")) {
                in = true;
            } else if (in) {
                var m = LINE.matcher(line);
                if (!m.matches()) {break;}
                out.add(new Line(m.group(1), Double.parseDouble(m.group(2)), m.group(3)));
            }
        }
        return out;
    }

    public String render(String agent) {return MotiveAccess.render(host, agent, PARTNER);}
}
