package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.caps.NodeType;
import io.casehub.neocortex.caps.engine.VolatileCapsEngine;
import io.casehub.neocortex.cognition.appraisal.ActionReadiness;
import io.casehub.neocortex.cognition.appraisal.ActionTendency;
import io.casehub.neocortex.cognition.appraisal.AppraisalContext;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.EmotionMapper;
import io.casehub.neocortex.cognition.appraisal.HabituationState;
import io.casehub.neocortex.cognition.appraisal.PerceivedSituation;
import io.casehub.neocortex.cognition.appraisal.ProspectEmotions;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.appraisal.SecResult;
import io.casehub.neocortex.cognition.coping.CopingConfig;
import io.casehub.neocortex.cognition.coping.CopingGenerationPhase;
import io.casehub.neocortex.cognition.coping.CopingMicroLoop;
import io.casehub.neocortex.cognition.coping.CopingStrategy;
import io.casehub.neocortex.cognition.coping.CopingStrategyPredictor;
import io.casehub.neocortex.cognition.regulation.CognitiveLoadLevel;
import io.casehub.neocortex.cognition.regulation.RegulationCascadeConfig;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.cognitive.index.WeightedTerm;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.intelligence.HeuristicGoalAppraisal;
import io.casehub.neocortex.mindmap.intelligence.consolidation.GoalAffectPhase;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Everything the engine declares about a character can be brought out by some input, or is listed here with the
 * issue that tracks it: each trait moves a number of the derived mind, each feeling and readiness has a live
 * producer, and each way of coping is asked for in the message the coping step receives.
 *
 * <p>{@link SignalCensusTest} finds what is derived and never read. This finds what is declared and never used, and
 * what is read and never produced. The lists fail in both directions: a gap that is not listed fails, and so does
 * a listed one that has closed, so whoever closes it takes the line out in the same change.
 *
 * <p>The search is random with a fixed seed, over people and situations of every kind; no model is called. "Not
 * reached" means that this search did not find it. "Reached" shows what the arithmetic can do, not that a model
 * would show it.
 */
class ReachabilityTest {

    private static final long    SEED = 1481;
    private static final Instant NOW  = Instant.parse("2026-12-27T00:00:00Z");

    /** Traits that move no number. Text that a trait selects does not count: nothing downstream can compute with it. */
    private static final Map<String, String> TRAITS_THAT_MOVE_NOTHING = Map.of(
            PersonalityFacet.SUBMISSIVENESS, "#1467: read by nothing",
            PersonalityFacet.UNUSUAL_BELIEFS, "#1468: read by nothing",
            PersonalityFacet.GRANDIOSITY, "#1469: selects expression styles, which nothing reads (#1470), and sizes the response to shame");

    private static final Map<String, String> FEELINGS_WITHOUT_A_PRODUCER = Map.of(
            "HAPPY_FOR", "#1472: nothing appraises what happens to somebody else",
            "RESENTMENT", "#1472: nothing appraises what happens to somebody else",
            "GLOATING", "#1472: nothing appraises what happens to somebody else",
            "PITY", "#1422: no caller passes relationship scores, and the property read is not the one written",
            "LOVE", "#1473: no producer",
            "HATE", "#1473: no producer",
            "GRATIFICATION", "#1473: produced only by HeuristicActionAppraisal, which is not wired");

    private static final Map<String, String> READINESS_WITHOUT_A_PRODUCER = Map.of(
            "REJECTION", "#1474: no producer",
            "INDIFFERENCE", "#1474: no producer");

    private static final Map<String, String> COPING_NEVER_ASKED_FOR = Map.of(
            "SEEK_INFORMATION", "#1471: the first of a family is always taken",
            "SUPPRESS_INFORMATION", "#1471: the first of a family is always taken",
            "SHIFT_RESPONSIBILITY", "#1471: the first of a family is always taken",
            "WISHFUL_THINKING", "#1471: the first of a family is always taken",
            "DENIAL", "#1471: the first of a family is always taken",
            "PROCRASTINATION", "#1471: the first of a family is always taken",
            "RESIGNATION", "#1471: the first of a family is always taken",
            "SUPPRESSION", "#1488: has CAPS connections, and never wins there",
            "SEEK_EMOTIONAL_SUPPORT", "#1488: has CAPS connections, and never wins there");

    // ───────────────────────── the four checks ─────────────────────────

    @Test
    void everyTraitMovesANumberOfTheDerivedMind() {
        assertAccounted(traits(), traitsThatMoveSomething(), TRAITS_THAT_MOVE_NOTHING);
    }

    @Test
    void everyFeelingHasALiveProducer() {
        var up = new TreeSet<String>();
        for (var felt : appraisals()) {felt.emotions().forEach(e -> up.add(e.type().name()));}
        up.addAll(feelingsAboutGoals());
        assertAccounted(names(EmotionType.values()), up, FEELINGS_WITHOUT_A_PRODUCER);
    }

    @Test
    void everyReadinessHasALiveProducer() {
        var up = new TreeSet<String>();
        for (var felt : appraisals()) {
            felt.actionTendencies().stream().map(ActionTendency::readiness).forEach(r -> up.add(r.name()));
        }
        assertAccounted(names(ActionReadiness.values()), up, READINESS_WITHOUT_A_PRODUCER);
    }

    @Test
    void everyWayOfCopingIsAskedForInTheCopingMessage() {
        assertAccounted(names(CopingStrategy.values()), copingAskedFor(), COPING_NEVER_ASKED_FOR);
    }

    // ───────────────────────── the rule itself ─────────────────────────

    @Test
    void aGapThatIsNotListedIsReported() {
        assertThat(problems(Set.of("A", "B"), Set.of("A"), Map.of())).containsExactly("NOT REACHED  B");
    }

    @Test
    void aListedGapThatHasClosedIsReported() {
        assertThat(problems(Set.of("A", "B"), Set.of("A", "B"), Map.of("B", "#1: why")))
                .containsExactly("NOW REACHED  B  — take it off the list (#1: why)");
    }

    @Test
    void aListedNameThatDoesNotExistIsReported() {
        assertThat(problems(Set.of("A"), Set.of("A"), Map.of("C", "#1: why"))).containsExactly("UNKNOWN  C");
    }

    @Test
    void aReasonWithoutAnIssueIsReported() {
        assertThat(problems(Set.of("A"), Set.of(), Map.of("A", "later"))).containsExactly("NO ISSUE NUMBER  A  (later)");
    }

    @Test
    void whatIsReachedOrListedIsNotReported() {
        assertThat(problems(Set.of("A", "B"), Set.of("A"), Map.of("B", "#1: why"))).isEmpty();
    }

    private static List<String> problems(Set<String> declared, Set<String> reached, Map<String, String> listed) {
        var out = new ArrayList<String>();
        for (String name : new TreeSet<>(declared)) {
            if (!reached.contains(name) && !listed.containsKey(name)) {out.add("NOT REACHED  " + name);}
        }
        new TreeMap<>(listed).forEach((name, reason) -> {
            if (!declared.contains(name)) {out.add("UNKNOWN  " + name);}
            if (reached.contains(name)) {out.add("NOW REACHED  " + name + "  — take it off the list (" + reason + ")");}
            if (!reason.matches("#\\d+: .+")) {out.add("NO ISSUE NUMBER  " + name + "  (" + reason + ")");}
        });
        return out;
    }

    private static void assertAccounted(Set<String> declared, Set<String> reached, Map<String, String> listed) {
        assertThat(declared).isNotEmpty();
        assertThat(problems(declared, reached, listed)).as("reachability; reached: %s", new TreeSet<>(reached)).isEmpty();
    }

    // ───────────────────────── traits ─────────────────────────

    private static Set<String> traitsThatMoveSomething() {
        var r     = new SplittableRandom(SEED);
        var moved = new TreeSet<String>();
        for (int person = 0; person < 10; person++) {
            var axes = axes(r);
            var at   = facets(r);
            for (String trait : traits()) {
                var low = new HashMap<>(at);
                low.put(trait, 0.0);
                var high = new HashMap<>(at);
                high.put(trait, 1.0);
                if (!numbers(derive(axes, low)).equals(numbers(derive(axes, high)))) {moved.add(trait);}
            }
        }
        return moved;
    }

    /** Every number of the derived mind, by path; the person's own input (descriptor, facets) is left out. */
    private static Map<String, Double> numbers(CognitiveDefaults mind) {
        var out = new TreeMap<String, Double>();
        flatten("", mind, out);
        return out;
    }

    private static void flatten(String path, Object value, Map<String, Double> out) {
        switch (value) {
            case null -> {}
            case Number n -> out.put(path, n.doubleValue());
            case Boolean b -> out.put(path, b ? 1.0 : 0.0);
            case Duration d -> out.put(path, (double) d.toMillis());
            case Optional<?> o -> o.ifPresent(v -> flatten(path, v, out));
            case Map<?, ?> m -> m.forEach((k, v) -> flatten(path + "[" + k + "]", v, out));
            case Collection<?> c -> {
                int i = 0;
                for (Object v : c) {flatten(path + "#" + i++, v, out);}
            }
            case Record rec -> {
                if (rec instanceof PersonalityFacet || rec instanceof DescriptorView) {return;}
                for (RecordComponent part : rec.getClass().getRecordComponents()) {
                    try {
                        part.getAccessor().setAccessible(true);
                        flatten(path + "." + part.getName(), part.getAccessor().invoke(rec), out);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(path, e);
                    }
                }
            }
            default -> {}
        }
    }

    // ───────────────────────── feelings and readiness ─────────────────────────

    private static final List<String> CHECKS = List.of(
            SecDimensions.RELEVANCE, SecDimensions.NOVELTY, SecDimensions.URGENCY, SecDimensions.CONTROLLABILITY,
            SecDimensions.ADJUSTABILITY, SecDimensions.INTERNAL_STANDARDS, SecDimensions.EXTERNAL_STANDARDS,
            SecDimensions.SELF_AGENCY, SecDimensions.OTHER_AGENCY, SecDimensions.STILL_TO_COME);

    /** Situations of every kind through the mapper and the prospect rules, one check in ten left out. */
    private static List<AppraisalResult> appraisals() {
        var r   = new SplittableRandom(SEED);
        var out = new ArrayList<AppraisalResult>();
        for (int i = 0; i < 20_000; i++) {
            var dims = new HashMap<String, Double>();
            for (String check : CHECKS) {if (r.nextInt(10) > 0) {dims.put(check, anywhere(r));}}
            dims.put(SecDimensions.CONDUCIVENESS, 2 * anywhere(r) - 1);
            var checks = List.of(new SecResult("any", dims));
            var raw = new AppraisalResult(EmotionMapper.mapEmotions(checks, "person", NOW), EmotionMapper.mapTendencies(checks),
                                          HabituationState.empty(), null, dims);
            out.add(ProspectEmotions.resolve(raw, new ProspectEmotions.Prior(anywhere(r), anywhere(r)), NOW));
        }
        return out;
    }

    /** The other live producer: goals of every state, some about another person, through the consolidation phase. */
    private static Set<String> feelingsAboutGoals() {
        var r     = new SplittableRandom(SEED);
        var store = new InMemoryMindMapStore();
        var goals = store.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), "t");
        for (int i = 0; i < 300; i++) {
            store.addNode(NodeInput.of("goal " + i, goals).withProperties(Map.of(
                    "agent-id", "a", "status", List.of("active", "blocked", "completed", "abandoned", "dormant").get(r.nextInt(5)),
                    "importance", String.valueOf(anywhere(r)), "urgency", String.valueOf(anywhere(r)),
                    "feasibility", String.valueOf(anywhere(r)),
                    "affected-entity", "friend", "affected-entity-ids", "friend")), "t");
        }
        var phase = new GoalAffectPhase(store, new HeuristicGoalAppraisal(), null, Clock.fixed(NOW, ZoneOffset.UTC));
        phase.run("t", List.of());
        var felt = phase.signals().stream().map(s -> s.reason().split(" ")[0]).collect(Collectors.toCollection(TreeSet::new));
        assertThat(felt).as("the goal phase takes part in the search").isNotEmpty();
        return felt;
    }

    // ───────────────────────── coping ─────────────────────────

    private static final Pattern ASKED_FOR = Pattern.compile("(?m)^Pinned strategy: (\\w+)");

    /** What the coping step is told to use, for people of every kind, by the predictor alone and with CAPS before it. */
    private static Set<String> copingAskedFor() {
        var quiet = Logger.getLogger("io.casehub.neocortex.caps.engine");
        var level = quiet.getLevel();
        quiet.setLevel(Level.WARNING);
        try {
            var asked = new TreeSet<String>();
            var model = StubPipelines.create(init -> new AgentSession() {
                @Override
                public Multi<AgentEvent> query(String message) {
                    var m = ASKED_FOR.matcher(message);
                    if (m.find()) {asked.add(m.group(1));}
                    return Multi.createFrom().item(new AgentEvent.TextDelta(
                            "{\"strategy\":\"PLANNING\",\"narrative\":\"I will see to it.\"}"));
                }

                @Override public Uni<Void> interrupt() {return Uni.createFrom().voidItem();}

                @Override public void close(Duration wait) {}
            });
            var defaults = CopingConfig.defaults();
            var loop = new CopingMicroLoop(new CopingStrategyPredictor(), new CopingGenerationPhase(model),
                                           context -> new AppraisalResult(List.of(), List.of(), HabituationState.empty(), null, Map.of()),
                                           new CopingConfig(defaults.copingOpportunityThreshold(), 1), RegulationCascadeConfig.defaults());

            var r      = new SplittableRandom(SEED);
            var caps   = new VolatileCapsEngine();
            var inputs = caps.topology().nodes().values().stream().filter(n -> n.type() == NodeType.INPUT).map(n -> n.id()).sorted().toList();
            var loads  = new ArrayList<>(Arrays.asList(CognitiveLoadLevel.values()));
            loads.add(null);
            for (int person = 0; person < 400; person++) {
                var axes   = axes(r);
                var coping = derive(axes, facets(r)).copingDefaults();
                var state  = caps.initializeAgent("t", "p" + person, axes, coping);
                for (int i = 0; i < 8; i++) {
                    var type = EmotionType.values()[r.nextInt(EmotionType.values().length)];
                    double at = r.nextDouble(defaults.copingOpportunityThreshold() + 0.01, 1.0);
                    var felt = new AppraisalResult(
                            List.of(new CognitiveEmotion(type, at, "x", NOW, EmotionSource.INTRINSIC, AlmaPadTable.project(type, at))),
                            List.of(), HabituationState.empty(), null, situation(r));
                    var load = loads.get(r.nextInt(loads.size()));
                    var activated = new HashMap<String, Double>();
                    for (int n = r.nextInt(1, 5); n > 0; n--) {activated.put(inputs.get(r.nextInt(inputs.size())), r.nextDouble(0.3, 1.0));}
                    loop.execute(context(), felt, coping, axes, load);
                    loop.execute(context(), felt, coping, axes, load, "t", caps.settle(state, activated).attractors());
                }
            }
            return asked;
        } finally {
            quiet.setLevel(level);
        }
    }

    private static Map<String, Double> situation(SplittableRandom r) {
        var dims = new HashMap<String, Double>();
        for (String check : CHECKS) {dims.put(check, anywhere(r));}
        dims.put(SecDimensions.CONDUCIVENESS, 2 * anywhere(r) - 1);
        return dims;
    }

    private static AppraisalContext context() {
        return new AppraisalContext("a", PerceivedSituation.passThrough("something happened"), List.of(), null,
                                    HabituationConfig.defaults(), HabituationState.empty(), null);
    }

    // ───────────────────────── people ─────────────────────────

    private static Set<String> traits() {
        return Arrays.stream(PersonalityFacet.class.getDeclaredFields())
                     .filter(f -> f.getType() == String.class && Modifier.isStatic(f.getModifiers()) && Modifier.isPublic(f.getModifiers()))
                     .map(f -> {
                         try {
                             return (String) f.get(null);
                         } catch (IllegalAccessException e) {
                             throw new IllegalStateException(e);
                         }
                     }).collect(Collectors.toCollection(TreeSet::new));
    }

    private static CognitiveDefaults derive(DispositionAxes axes, Map<String, Double> facets) {
        var functions = List.of("Ti", "Te", "Fi", "Fe", "Si", "Se", "Ni", "Ne").stream().map(f -> new WeightedTerm(f, 0.5)).toList();
        var scores    = new TreeMap<>(facets).entrySet().stream().map(e -> new PersonalityFacet(e.getKey(), e.getValue(), "search")).toList();
        return CognitiveDerivationEngine.derive(new DescriptorView("p", axes, functions, List.of(), null, scores));
    }

    private static Map<String, Double> facets(SplittableRandom r) {
        var out = new HashMap<String, Double>();
        for (String trait : traits()) {out.put(trait, anywhere(r));}
        return out;
    }

    private static DispositionAxes axes(SplittableRandom r) {
        return new DispositionAxes(one(r, "independent", "facilitative", "collaborative"), one(r, "flexible", "principled", "strict"),
                                   one(r, "conservative", "measured", "bold"), one(r, "directed", "semi-autonomous", "autonomous"),
                                   one(r, "avoiding", "compromising", "competing"));
    }

    private static String one(SplittableRandom r, String... of) {return of[r.nextInt(of.length)];}

    /** Uniform over [0, 1], with the two ends drawn a quarter of the time. */
    private static double anywhere(SplittableRandom r) {return r.nextInt(4) == 0 ? r.nextInt(2) : r.nextDouble();}

    private static Set<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).collect(Collectors.toCollection(TreeSet::new));
    }
}
