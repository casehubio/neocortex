package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveEntry.SignalHop;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognition.mood.EmotionCentre;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.social.inference.SocialEvent;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.NEU;
import static io.casehub.neocortex.cognition.flow.FlowHost.OMI;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Follows signals hop by hop through the pipeline as a host assembles it, from the per-tick cognitive
 * journal ({@link CognitiveEntry.SignalHop} and the journal's other entries), and checks the values at
 * each hop, not only that something arrives downstream.
 *
 * <p>One scripted arc (the flow harness's host, scripted model and in-memory stores on a simulated clock)
 * is run per assembly path. Each case is one chain × one invariant:
 * <ul>
 *   <li><b>bounds</b>: intensities in [0, 1], PAD in [-1, 1], factors within their documented clamp;</li>
 *   <li><b>sign</b>: a stage keeps the sign of what it passes on unless it is documented to invert it;</li>
 *   <li><b>conservation</b>: what one stage records as emitted is what the next records as received
 *       (same value, same agent, same tick);</li>
 *   <li><b>once</b>: each modulation factor is applied exactly once (output recomputed from the recorded
 *       input and factor, within 1e-9);</li>
 *   <li><b>absent</b>: a field a sub-model reply leaves out is recorded as absent, not as 0.0;</li>
 *   <li><b>neutral</b>: a profile with every facet at the midpoint gives every personality factor exactly 1.0;</li>
 *   <li><b>isolation</b>: one agent's trace carries nothing from another agent's inputs;</li>
 *   <li><b>determinism</b>: two runs give byte-identical traces.</li>
 * </ul>
 * Runs in a few seconds; no real model.
 */
class SignalTraceTest {

    static final double EPS = 1e-9;
    static final Pattern SAM = Pattern.compile("\\bsam\\b");

    record Case(String name, Function<Run, String> check) {}

    /** One run of the arc: the host and the entries its journal recorded. */
    record Run(FlowHost host, List<CognitiveEntry> entries, Map<String, Object> seen) {

        List<SignalHop> hops(String agent, String name) {
            return entries.stream().filter(e -> e instanceof SignalHop h && h.agentId().equals(agent) && h.hop().equals(name))
                          .map(SignalHop.class::cast).toList();
        }

        List<SignalHop> hops(String name) {
            return entries.stream().filter(e -> e instanceof SignalHop h && h.hop().equals(name))
                          .map(SignalHop.class::cast).toList();
        }

        List<SignalHop> allHops() {
            return entries.stream().filter(SignalHop.class::isInstance).map(SignalHop.class::cast).toList();
        }

        SignalHop at(String agent, String name, EventRef ref) {
            return hops(agent, name).stream().filter(h -> h.eventRef().equals(ref)).findFirst().orElse(null);
        }

        <T extends CognitiveEntry> List<T> of(Class<T> type) {
            return entries.stream().filter(type::isInstance).map(type::cast).toList();
        }
    }

    @TestFactory
    Stream<DynamicNode> signalTrace() {
        var nodes = new ArrayList<DynamicNode>();
        for (var path : FlowHost.Path.values()) {
            var run = arc(path, true);
            dump(run, path.name());
            var tests = new ArrayList<DynamicTest>();
            for (var c : cases()) {tests.add(test(path + " " + c.name(), KNOWN.get(c.name()), () -> c.check().apply(run)));}
            nodes.add(DynamicContainer.dynamicContainer(path.name(), tests));
        }
        nodes.add(test("all chains x determinism: two runs give byte-identical traces", null, () -> {
            String a = canonical(arc(FlowHost.Path.FACTORY, true).entries());
            String b = canonical(arc(FlowHost.Path.FACTORY, true).entries());
            return a.equals(b) ? null : "traces differ " + PipelineFlowTest.firstDifference(a, b);
        }));
        nodes.add(test("all chains x isolation: ben's trace is the same with and without ava's inputs", null, () -> {
            var with = arc(FlowHost.Path.FACTORY, true);
            var without = arc(FlowHost.Path.FACTORY, false);
            String a = agentHops(with, BEN), b = agentHops(without, BEN);
            dumpText("ben-with.txt", a);
            dumpText("ben-without.txt", b);
            if (a.isEmpty()) {return "ben recorded no hops";}
            return a.equals(b) ? null : "ben's hops changed with ava's inputs " + PipelineFlowTest.firstDifference(a, b);
        }));
        return nodes.stream();
    }

    /**
     * Findings this trace exposes that are left for the owner to decide (a modelling question, not a plain
     * defect), with the reason. A known case that fails is reported as skipped with its finding; one that
     * passes fails, so the entry is removed once the behaviour changes.
     */
    static final Map<String, String> KNOWN = Map.of();

    private static DynamicTest test(String name, String known, java.util.function.Supplier<String> check) {
        return DynamicTest.dynamicTest(name, () -> {
            String failure;
            try {
                failure = check.get();
            } catch (RuntimeException e) {
                failure = "threw " + e;
            }
            if (known != null) {
                if (failure == null) {fail(name + ": listed as a known finding but passes; remove it from KNOWN");}
                org.junit.jupiter.api.Assumptions.abort("known finding: " + known + " | " + failure);
            }
            if (failure != null) {fail(name + ": " + failure);}
        });
    }

    // ------------------------------------------------------------------ the arc

    /**
     * The arc. With {@code withAva} false, ava's steps are replaced by the same advances of the clock, so the
     * other agents see the same times without ava's inputs.
     */
    static Run arc(FlowHost.Path path, boolean withAva) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        var seen = new LinkedHashMap<String, Object>();
        var core = h.core;
        if (core.socialBeliefs() != null) {h.registerSocial();}
        h.datedEvent();
        // A goal ava holds, for the goal-emotion chain.
        var goals = h.mindMap.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), TENANT);
        h.mindMap.addNode(NodeInput.of("win the council vote", goals)
                                   .withProperties(Map.of("agent-id", AVA, "status", "active", "priority", "0.9",
                                                          "surfaced-count", "3")), TENANT);
        var step = Duration.ofMinutes(20);
        // ava's step, or (without ava) the same advance of the clock
        interface AvaStep {void step(Duration advance, String key, String text, String partner);}
        AvaStep ava = (advance, key, text, partner) -> {
            if (withAva) {h.step(AVA, advance, key, text, partner);} else {h.clock.advance(advance);}
        };

        ava.step(step, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        h.step(BEN, step, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        h.step(NEU, step, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        ava.step(step, "aversive", "Mara mocked you in front of everyone", "mara");
        if (core.socialBeliefs() != null) {
            core.socialBeliefs().witness(BEN, SocialEvent.accused(1, 10L, "mara", BEN), null);
            core.socialBeliefs().witness(BEN, SocialEvent.accused(1, 11L, "cal", BEN), null);
        }
        h.step(BEN, step, "cold", "Sam ignored your greeting", "sam");
        ava.step(step, "aversive", "Mara mocked you in front of everyone", "mara");
        // Repeated insults from one partner, so irritation builds past the anger-floor threshold.
        for (int i = 0; i < 4; i++) {ava.step(step, "aversive", "Mara mocked you in front of everyone", "mara");}
        h.step(NEU, step, "aversive", "Mara mocked you in front of everyone", "mara");
        ava.step(step, "betrayal", "Sam betrayed you and lied to the group", "sam");
        h.step(BEN, step, "aversive", "Mara mocked you in front of everyone", "mara");
        h.model.sparse = true;
        // Strong enough for the safety gate (ordinary regulation), then moderate (coping), so both parsers see a sparse reply.
        h.step(OMI, step, "sparse", "Mara laughed at the plan", "mara");
        h.model.sparseStrength = 0.8;
        h.step(OMI, step, "sparse", "Mara laughed at the plan again", "mara");
        h.model.sparse = false;
        for (int i = 0; i < 2; i++) {
            ava.step(Duration.ofHours(1), null, null, null);
            h.step(BEN, Duration.ofHours(1), null, null, null);
        }
        ava.step(step, "apology", "Sam apologised and was understanding", "sam");
        // Goal proposals are offered for one tick (a host registers the ones it keeps), and the behavioural
        // section reads this tick's settlement, so both are read straight after an appraised tick.
        if (withAva) {
            seen.put("promptAvaAppraised", PipelineFlowTest.render(h, AVA, "sam"));
            seen.put("goalProposalsAva", core.goals() != null
                                         ? core.goals().currentProposals(AVA, TENANT).orElse(List.of()) : List.of());
        }
        seen.put("calls", h.model.callCounts());

        // Consolidation on the simulated clock, then a tick, then the prompt.
        var experience = io.casehub.neocortex.mindmap.intelligence.consolidation.CognitionConsolidationAccess
                .experienceConsolidation(h.memory, h.mindMap);
        experience.setClock(h.clock);
        experience.beginTick();
        experience.run(TENANT, List.of());
        seen.put("graduated", h.mindMap.search(MindMapQuery.of(TENANT, 1000)).stream()
                                       .filter(n -> "experience-consolidation".equals(n.provenance()))
                                       .map(n -> n.name()).toList());
        // Behavioural synthesis (a consolidation phase a host runs): the graduated experiences are classified
        // and settled through CAPS, and the attractors become the tendency nodes the behavioural section reads.
        var caps = h.beans.has(io.casehub.neocortex.caps.CapsEngine.class) ? h.beans.get(io.casehub.neocortex.caps.CapsEngine.class) : null;
        if (caps != null) {
            var synthesis = new io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase(
                    h.mindMap, caps, h.beans.get(io.casehub.neocortex.caps.SituationClassifier.class), 20, null,
                    h.beans.get(io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults.class));
            synthesis.setClock(h.clock);
            synthesis.run(TENANT, List.of());
            seen.put("tendencies", h.mindMap.search(MindMapQuery.of(TENANT, 1000).withType(SubgraphTypes.BEHAVIORAL)).stream()
                                            .filter(n -> AVA.equals(n.property("agent-id").orElse(null)))
                                            .map(n -> n.name() + " " + n.properties()).toList());
        }
        ava.step(step, "friendly", "Sam asked how your work was going", "sam");
        if (withAva) {seen.put("promptAva", PipelineFlowTest.render(h, AVA, "sam"));}
        seen.put("promptBen", PipelineFlowTest.render(h, BEN, "mara"));
        seen.put("appraisalPrompts", h.model.prompts("appraisal"));
        return new Run(h, List.copyOf(h.journal.entries()), seen);
    }

    // ------------------------------------------------------------------ cases

    /** The appraisal stages in pipeline order; each records the emotions it emits. */
    static final List<String> APPRAISAL_STAGES = List.of("appraisal.raw", "appraisal.prospect", "appraisal.interaction-shift",
                                                         "appraisal.habituation", "appraisal.reactivity",
                                                         "appraisal.interaction-amplify", "appraisal.felt");

    static List<Case> cases() {
        var out = new ArrayList<Case>();

        // --- the journal itself
        out.add(new Case("journal x wired: derivation is traced on this path", r ->
                r.of(CognitiveEntry.DerivationStarted.class).stream().anyMatch(e -> e.agentId().equals(AVA))
                ? null : "no DerivationStarted for ava: the derivation observer is not wired on this path"));
        out.add(new Case("journal x wired: every appraisal stage is traced", r -> {
            var missing = APPRAISAL_STAGES.stream().filter(s -> r.hops(AVA, s).isEmpty()).toList();
            return missing.isEmpty() ? null : "no hop recorded for " + missing;
        }));

        // --- chain 1: observation -> appraisal -> ... -> felt -> mood push -> mood state -> mood prompt text
        out.add(new Case("emotion->mood x bounds", r -> bounds(r.allHops())));
        out.add(new Case("emotion->mood x sign: each appraisal stage keeps each emotion's pleasure sign", r -> {
            var problems = new ArrayList<String>();
            forEachStagePair(r, (agent, ref, from, to, a, b) -> {
                for (var k : padKeys(a, ".p")) {
                    if (b.values().containsKey(k) && Math.signum(a.values().get(k)) * Math.signum(b.values().get(k)) < 0) {
                        problems.add(agent + " " + ref + " " + from + "->" + to + " " + k + " " + a.values().get(k) + " -> " + b.values().get(k));
                    }
                }
            });
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("emotion->mood x once: habituation output = input x remaining fraction", r ->
                stageOnce(r, "appraisal.habituation", (h, in, key) -> {
                    double reps = h.values().getOrDefault("repetitions", 0.0), rate = h.values().getOrDefault("rate", 0.0);
                    var type = EmotionType.valueOf(key.replaceAll("#.*", ""));
                    return in * io.casehub.neocortex.cognition.appraisal.HabituationResponse.remainingFraction(type, reps, rate);
                })));
        out.add(new Case("emotion->mood x once: reactivity output = 1 - (1 - input)^gain", r ->
                stageOnce(r, "appraisal.reactivity", (h, in, key) -> {
                    Double g = h.values().get("gain." + key);
                    if (g == null) {return Double.NaN;}
                    if (g == 1.0 || !(in > 0)) {return in;}
                    return Math.max(0, Math.min(1, 1 - Math.pow(1 - Math.max(0, Math.min(1, in)), g)));
                })));
        out.add(new Case("emotion->mood x once: anger gain raised once, floor applied once", r ->
                stageOnce(r, "appraisal.interaction-amplify", (h, in, key) -> {
                    var type = EmotionType.valueOf(key.replaceAll("#.*", ""));
                    double gain = h.values().getOrDefault("anger.gain", 1.0);
                    double damp = 1 - 0.5 * h.values().getOrDefault("boredom", 0.0);
                    double out1;
                    if (io.casehub.neocortex.cognition.interaction.InteractionDynamics.ANGER_FAMILY.contains(type)) {
                        double i = Math.max(0, Math.min(1, in));
                        out1 = gain <= 1 ? i : Math.min(0.999, 1 - Math.pow(1 - i, gain));
                    } else if ((type == EmotionType.INTEREST || type == EmotionType.JOY) && damp < 1) {
                        out1 = in * damp;
                    } else {
                        out1 = in;
                    }
                    double floor = h.values().getOrDefault("floor", 0.0);
                    return type == EmotionType.ANGER && floor > out1 ? floor : out1;
                })));
        out.add(new Case("emotion->mood x conservation: felt emotion is what the mood bridge received", r ->
                sameEmotions(r, "appraisal.felt", "mood.push")));
        out.add(new Case("emotion->mood x once: mood push = intensity-weighted centre of the felt emotions", r -> {
            var problems = new ArrayList<String>();
            for (var push : r.hops("mood.push")) {
                var centre = EmotionCentre.signal(emotions(push));
                if (centre == null) {problems.add(push.agentId() + " " + push.eventRef() + " push with no centre"); continue;}
                String[] ax = {"p", "a", "d"};
                for (int i = 0; i < 3; i++) {
                    double want = Math.max(-2, Math.min(2, centre[i]));
                    Double got = push.values().get("push." + ax[i]);
                    if (got == null || Math.abs(got - want) > EPS) {
                        problems.add(push.agentId() + " " + push.eventRef() + " push." + ax[i] + " " + got + " != " + want);
                    }
                }
            }
            return r.hops("mood.push").isEmpty() ? "no mood push recorded" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("emotion->mood x conservation: the push is the signal the mood received", r -> {
            var problems = new ArrayList<String>();
            for (var push : r.hops("mood.push")) {
                var signal = r.hops(push.agentId(), "mood.signal").stream()
                              .filter(s -> s.eventRef().equals(push.eventRef()) && "appraisal-emotions".equals(s.notes().get("cause")))
                              .findFirst().orElse(null);
                if (signal == null) {problems.add(push.agentId() + " " + push.eventRef() + " no mood.signal for the push"); continue;}
                for (var ax : List.of("p", "a", "d")) {
                    if (!Double.valueOf(push.values().get("push." + ax)).equals(signal.values().get(ax))) {
                        problems.add(push.agentId() + " " + push.eventRef() + " " + ax + " pushed " + push.values().get("push." + ax)
                                     + " received " + signal.values().get(ax));
                    }
                }
            }
            return r.hops("mood.push").isEmpty() ? "no mood push recorded" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("emotion->mood x conservation: the mood tick applies the sum of the signals since the last tick", r -> {
            var problems = new ArrayList<String>();
            for (var agent : List.of(AVA, BEN, NEU, OMI)) {
                double[] pending = new double[3];
                for (var e : r.entries()) {
                    if (!(e instanceof SignalHop h) || !h.agentId().equals(agent)) {continue;}
                    if (h.hop().equals("mood.signal")) {
                        pending[0] += h.values().get("p"); pending[1] += h.values().get("a"); pending[2] += h.values().get("d");
                    } else if (h.hop().equals("mood.tick")) {
                        String[] ax = {"p", "a", "d"};
                        for (int i = 0; i < 3; i++) {
                            double got = h.values().getOrDefault("delta." + ax[i], Double.NaN);
                            if (Math.abs(got - pending[i]) > EPS) {
                                problems.add(agent + " " + h.eventRef() + " delta." + ax[i] + " " + got + " != signals " + pending[i]);
                            }
                        }
                        pending = new double[3];
                    }
                }
            }
            return r.hops("mood.tick").isEmpty() ? "no mood tick recorded" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("emotion->mood x sign: a mood tick moves each axis only the way its net signal points", r -> {
            var problems = new ArrayList<String>();
            for (var t : r.hops("mood.tick")) {
                for (var ax : List.of("p", "a", "d")) {
                    double delta = t.values().get("delta." + ax);
                    double moved = t.values().get("after." + ax) - t.values().get("decayed." + ax);
                    if (moved != 0 && Math.signum(moved) != Math.signum(delta)) {
                        problems.add(t.agentId() + " " + t.eventRef() + " " + ax + " net signal " + delta + " moved " + moved);
                    }
                }
            }
            return r.hops("mood.tick").isEmpty() ? "no mood tick recorded" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("emotion->mood x conservation: the mood an appraisal is given is the mood state", r -> {
            var problems = new ArrayList<String>();
            for (var c : r.hops("appraisal.context")) {
                var last = lastBefore(r, c, "mood.tick");
                if (last == null || !c.values().containsKey("mood.p")) {continue;}
                for (var ax : List.of("p", "a", "d")) {
                    if (!last.values().get("after." + ax).equals(c.values().get("mood." + ax))) {
                        problems.add(c.agentId() + " " + c.eventRef() + " mood." + ax + " " + c.values().get("mood." + ax)
                                     + " != state " + last.values().get("after." + ax));
                    }
                }
            }
            return r.hops("appraisal.context").isEmpty() ? "no appraisal context recorded"
                   : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("emotion->mood x conservation: the mood line of the appraisal prompt is the mood state", r -> {
            @SuppressWarnings("unchecked") var prompts = (List<String>) r.seen().get("appraisalPrompts");
            var contexts = r.hops("appraisal.context");
            var problems = new ArrayList<String>();
            var line = Pattern.compile("pleasure=(-?[0-9.]+), arousal=(-?[0-9.]+), dominance=(-?[0-9.]+)");
            // Prompts in the order they were sent; other appraisals (coping's re-appraisal) are skipped over.
            int next = 0;
            for (var c : contexts) {
                String situation = c.notes().get("situation");
                if (situation == null) {problems.add(c.agentId() + " " + c.eventRef() + " context names no situation"); continue;}
                while (next < prompts.size() && !prompts.get(next).contains(situation)) {next++;}
                if (next == prompts.size()) {problems.add(c.agentId() + " " + c.eventRef() + " no prompt for '" + situation + "'"); break;}
                var m = line.matcher(prompts.get(next++));
                boolean has = m.find();
                if (!c.values().containsKey("mood.p")) {
                    if (has) {problems.add(c.agentId() + " " + c.eventRef() + " prompt has a mood line, context had no mood");}
                    continue;
                }
                if (!has) {problems.add(c.agentId() + " " + c.eventRef() + " no mood line in the prompt"); continue;}
                String want = num(c.values().get("mood.p")) + "/" + num(c.values().get("mood.a")) + "/" + num(c.values().get("mood.d"));
                String got = m.group(1) + "/" + m.group(2) + "/" + m.group(3);
                if (!want.equals(got)) {problems.add(c.agentId() + " " + c.eventRef() + " prompt " + got + " state " + want);}
            }
            if (contexts.isEmpty()) {return "no appraisal context recorded";}
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));

        // --- chain 2: repeated insult -> irritation -> anger floor -> felt
        out.add(new Case("irritation->anger x bounds: irritation, provocation in [0,1], anger gain in [1,2]", r -> {
            var amp = r.hops(AVA, "appraisal.interaction-amplify");
            if (amp.stream().noneMatch(h -> h.values().containsKey("irritation"))) {return "no amplification with irritation recorded for ava";}
            var problems = new ArrayList<String>();
            for (var h : amp) {
                check(problems, h, "irritation", 0, 1);
                check(problems, h, "provocation", 0, 1);
                check(problems, h, "anger.gain", 1, 2);
                check(problems, h, "floor", 0, 1);
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("irritation->anger x conservation: the irritation amplified is the irritation the dynamics committed", r -> {
            var problems = new ArrayList<String>();
            var updates = r.of(CognitiveEntry.InteractionDynamicsUpdated.class);
            if (updates.isEmpty()) {return "no InteractionDynamicsUpdated recorded";}
            for (var h : r.hops("appraisal.interaction-amplify")) {
                if (!h.values().containsKey("irritation")) {continue;}
                var u = updates.stream().filter(x -> x.agentId().equals(h.agentId()) && x.eventRef().equals(h.eventRef()))
                               .findFirst().orElse(null);
                if (u == null) {problems.add(h.agentId() + " " + h.eventRef() + " no dynamics update on the amplified tick");}
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("irritation->anger x sign: the repeated insult is felt as anger no weaker than the floor", r -> {
            var amp = r.hops(AVA, "appraisal.interaction-amplify").stream().filter(h -> h.values().getOrDefault("floor", 0.0) > 0).toList();
            if (amp.isEmpty()) {return "no anger floor on any of ava's ticks";}
            var problems = new ArrayList<String>();
            for (var h : amp) {
                var felt = r.at(AVA, "appraisal.felt", h.eventRef());
                double anger = felt == null ? 0 : felt.values().getOrDefault("emotion.ANGER", 0.0);
                if (anger + EPS < h.values().get("floor")) {problems.add(h.eventRef() + " anger " + anger + " < floor " + h.values().get("floor"));}
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));

        // --- chain 3: exchange -> user-model trust -> relational schema -> appraisal context
        out.add(new Case("trust->schema x bounds", r -> {
            var hs = r.hops(AVA, "relational.schema");
            if (hs.isEmpty()) {return "no relational schema write recorded for ava";}
            var problems = new ArrayList<String>();
            for (var h : hs) {
                check(problems, h, "usermodel.trust", 0, 1);
                check(problems, h, "usermodel.signed", -1, 1);
                check(problems, h, "schema.trust", -1, 1);
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("trust->schema x conservation: the schema holds the user model's trust (signed)", r -> {
            var problems = new ArrayList<String>();
            for (var h : r.hops("relational.schema")) {
                Double signed = h.values().get("usermodel.signed"), schema = h.values().get("schema.trust");
                if (signed == null || !signed.equals(schema)) {problems.add(h.agentId() + " " + h.eventRef() + " " + signed + " vs schema " + schema);}
                double want = 2 * h.values().get("usermodel.trust") - 1;
                if (Math.abs(want - signed) > EPS) {problems.add(h.agentId() + " signed " + signed + " != 2t-1 " + want);}
            }
            return r.hops("relational.schema").isEmpty() ? "no relational schema write recorded" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("trust->schema x conservation: the appraisal context reads the trust written on its tick", r -> {
            var problems = new ArrayList<String>();
            int compared = 0;
            for (var c : r.hops("appraisal.context")) {
                var w = r.at(c.agentId(), "relational.schema", c.eventRef());
                if (w == null) {continue;}
                compared++;
                if (!w.values().get("usermodel.signed").equals(c.values().get("standing.signed"))) {
                    problems.add(c.agentId() + " " + c.eventRef() + " standing " + c.values().get("standing.signed") + " != written " + w.values().get("usermodel.signed"));
                }
                if (c.values().containsKey("schema.trust") && !w.values().get("schema.trust").equals(c.values().get("schema.trust"))) {
                    problems.add(c.agentId() + " " + c.eventRef() + " schema read " + c.values().get("schema.trust") + " != written " + w.values().get("schema.trust"));
                }
            }
            if (compared == 0) {return "no appraisal on a tick whose schema was written";}
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("trust->schema x sign: trust falls after the betrayal and the schema follows", r -> {
            var hs = r.hops(AVA, "relational.schema").stream().filter(h -> "sam".equals(h.notes().get("partner"))).toList();
            if (hs.size() < 2) {return "fewer than two schema writes for ava -> sam";}
            double first = hs.get(0).values().get("schema.trust"), lastV = hs.get(hs.size() - 1).values().get("schema.trust");
            return lastV < first ? null : "schema trust did not fall: " + first + " -> " + lastV;
        }));

        // --- chain 4: felt -> regulation -> pool charge -> CAPS learning; appraisal -> settlement -> behaviour
        out.add(new Case("regulation x conservation: regulation receives the felt emotion of its tick", r ->
                sameEmotions(r, "appraisal.felt", "regulation.input")));
        out.add(new Case("regulation x bounds", r -> {
            var hs = r.hops("regulation.outcome");
            if (hs.isEmpty()) {return "no regulation outcome recorded";}
            var problems = new ArrayList<String>();
            for (var h : hs) {
                check(problems, h, "peak", 0, 1);
                check(problems, h, "regulated", 0, 1);
                check(problems, h, "effectiveness", 0, 1);
                check(problems, h, "pool.before", 0, 1);
                check(problems, h, "pool.after", 0, 1);
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("regulation x conservation: the pool is charged the regulation's effort share", r -> {
            var problems = new ArrayList<String>();
            for (var h : r.hops("regulation.outcome")) {
                if (!h.values().containsKey("pool.charge")) {problems.add(h.agentId() + " no pool charge"); continue;}
                double moved = h.values().get("pool.after") - h.values().get("pool.before");
                if (moved < -EPS) {problems.add(h.agentId() + " " + h.eventRef() + " pool fell after a charge: " + moved);}
                if (h.values().get("pool.charge") > 0 && moved <= 0 && h.values().get("pool.before") < 1) {
                    problems.add(h.agentId() + " " + h.eventRef() + " charge " + h.values().get("pool.charge") + " did not move the pool");
                }
            }
            return r.hops("regulation.outcome").isEmpty() ? "no regulation outcome" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        // B1: a coping episode without regulation teaches CAPS from its own outcome (coping.outcome hop), with the
        // same effectiveness definition: (peak − after) / peak.
        out.add(new Case("regulation x conservation: CAPS learns from the outcome regulation or coping reported", r -> {
            var problems = new ArrayList<String>();
            var learning = r.hops("caps.learning");
            if (learning.isEmpty()) {return "no CAPS learning step recorded";}
            for (var l : learning) {
                var o = r.at(l.agentId(), "regulation.outcome", l.eventRef());
                if (o == null) {o = r.at(l.agentId(), "coping.outcome", l.eventRef());}
                if (o == null) {problems.add(l.agentId() + " " + l.eventRef() + " learning without a regulation or coping outcome"); continue;}
                if (!o.values().get("effectiveness").equals(l.values().get("effectiveness"))) {
                    problems.add(l.agentId() + " effectiveness " + l.values().get("effectiveness") + " != outcome " + o.values().get("effectiveness"));
                }
                double want = Math.abs(o.values().get("peak") - o.values().get("regulated"));
                if (Math.abs(want - l.values().get("outcomeIntensity")) > EPS) {
                    problems.add(l.agentId() + " outcome intensity " + l.values().get("outcomeIntensity") + " != |peak-regulated| " + want);
                }
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("regulation x sign: regulating a negative emotion does not push mood further down", r -> {
            var problems = new ArrayList<String>();
            for (var s : r.hops("mood.signal")) {
                if (!"RegulatedShift".equals(s.notes().get("kind"))) {continue;}
                // B2: coping's shift is applied by the tick after the one it was felt on; its felt emotion is on the
                // tick that deferred it (the agent's last mood.deferred hop before the one applying it; the applied
                // shift is sized to what mood kept, so its values are not the deferred ones).
                var feltRef = s.eventRef();
                if ("deferred".equals(s.notes().get("applied"))) {
                    SignalHop last = null;
                    for (var e : r.entries()) {
                        if (e == s) {break;}
                        if (e instanceof SignalHop h && h.agentId().equals(s.agentId()) && h.hop().equals("mood.deferred")) {last = h;}
                    }
                    if (last != null) {feltRef = last.eventRef();}
                }
                var felt = r.at(s.agentId(), "appraisal.felt", feltRef);
                if (felt == null) {problems.add(s.agentId() + " " + s.eventRef() + " regulated shift with no felt emotion"); continue;}
                double centre = EmotionCentre.signal(emotions(felt))[0];
                if (centre < 0 && s.values().get("p") < 0) {problems.add(s.agentId() + " " + s.eventRef() + " centre " + centre + " shift " + s.values().get("p"));}
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("settlement x wired: the insult tick is settled and journalled", r ->
                r.of(CognitiveEntry.CapsSettled.class).stream().anyMatch(e -> e.agentId().equals(AVA))
                ? null : "no CapsSettled entry for ava"));
        out.add(new Case("settlement x bounds: inputs in [0,1], activations in [-1,1] (bipolar clamp, CapsSettler)", r -> {
            var problems = new ArrayList<String>();
            for (var e : r.of(CognitiveEntry.CapsSettled.class)) {
                e.inputActivations().forEach((k, v) -> {if (!(v >= 0 && v <= 1)) {problems.add(e.agentId() + " input " + k + "=" + v);}});
                if (e.settling() != null) {
                    e.settling().activations().forEach((k, v) -> {if (!(v >= -1 - EPS && v <= 1 + EPS)) {problems.add(e.agentId() + " activation " + k + "=" + v);}});
                }
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("settlement x conservation: CAPS learns on the inputs the tick was settled with", r -> {
            var problems = new ArrayList<String>();
            for (var l : r.hops("caps.learning")) {
                var settled = r.of(CognitiveEntry.CapsSettled.class).stream()
                               .filter(e -> e.agentId().equals(l.agentId()) && e.eventRef().equals(l.eventRef())).findFirst().orElse(null);
                if (settled == null) {problems.add(l.agentId() + " " + l.eventRef() + " learning with no settlement on its tick"); continue;}
                var inputs = new TreeMap<String, Double>();
                l.values().forEach((k, v) -> {if (k.startsWith("input.")) {inputs.put(k.substring(6), v);}});
                if (!inputs.equals(new TreeMap<>(settled.inputActivations()))) {
                    problems.add(l.agentId() + " learned on " + inputs + " settled on " + settled.inputActivations());
                }
            }
            return r.hops("caps.learning").isEmpty() ? "no CAPS learning recorded" : problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("settlement x flows: synthesised tendencies reach the behavioural section", r ->
                PipelineFlowTest.contains((String) r.seen().get("promptAva"), "BehavioralPromptSection") ? null
                : "no behavioural section in ava's prompt; tendencies " + r.seen().get("tendencies")));

        // --- chain 5: drives -> goal proposals -> goal section; cognitive goal -> goal emotion -> mood bias
        out.add(new Case("drives->goals x bounds: drive intensities in [0,1]", r -> {
            var drives = r.of(CognitiveEntry.DriveActivated.class);
            if (drives.isEmpty()) {return "no DriveActivated recorded";}
            var problems = new ArrayList<String>();
            for (var d : drives) {
                d.intensities().forEach((k, v) -> {if (!(v >= 0 && v <= 1)) {problems.add(d.agentId() + " " + k + "=" + v);}});
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("drives->goals x conservation: each goal proposed reaches the goal section", r -> {
            var proposals = (List<?>) r.seen().get("goalProposalsAva");
            if (proposals.isEmpty()) {return "no goal proposals for ava";}
            String prompt = (String) r.seen().get("promptAvaAppraised");
            var missing = proposals.stream().map(p -> ((io.casehub.neocortex.cognition.goal.DriveGoalProposal) p).goalDescription())
                                   .filter(n -> !prompt.contains(n)).toList();
            return missing.isEmpty() ? null : "goals proposed but not in the prompt: " + missing;
        }));
        out.add(new Case("goal emotion->mood x conservation: the goal-emotion pull is the bias mood holds", r ->
                biasMatches(r, AVA, "goal-emotion", "goal-emotions")));

        // --- chain 6: dated node -> prospect -> standing mood bias; social event -> exposure -> mood bias -> prompt
        out.add(new Case("anticipation x conservation: pull x share is the bias mood holds", r ->
                biasMatches(r, AVA, "anticipation.pull", "anticipation")));
        out.add(new Case("anticipation x sign: a dreaded event pulls pleasure down", r -> {
            var hs = r.hops(AVA, "anticipation.pull");
            if (hs.isEmpty()) {return "no anticipation pull recorded";}
            return hs.stream().allMatch(h -> h.values().get("p") < 0) ? null : "pleasure pull not negative: " + hs.get(0).values();
        }));
        out.add(new Case("social x conservation: exposure x share as fear is the bias mood holds", r ->
                biasMatches(r, BEN, "social.exposure", io.casehub.neocortex.cognition.social.SocialBeliefs.MOOD_BIAS)));
        out.add(new Case("social x once: the exposure bias is the fear projection of exposure x share", r -> {
            var hs = r.hops(BEN, "social.exposure");
            if (hs.isEmpty()) {return "no exposure hop for ben";}
            var problems = new ArrayList<String>();
            for (var h : hs) {
                var fear = AlmaPadTable.project(EmotionType.FEAR, h.values().get("exposureFelt") * h.values().get("share"));
                if (Math.abs(fear.pleasure() - h.values().get("p")) > EPS) {problems.add(h.eventRef() + " p " + h.values().get("p") + " != " + fear.pleasure());}
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("social x bounds: exposure in [0,1], bias PAD in [-1,1]", r -> bounds(r.hops(BEN, "social.exposure"))));
        out.add(new Case("social x flows: the social-beliefs section reaches ben's prompt", r ->
                PipelineFlowTest.contains((String) r.seen().get("promptBen"), "SocialBeliefsPromptSection") ? null : "no social-beliefs section"));

        // --- chain 7: experience -> consolidation graduation -> node -> prompt
        out.add(new Case("consolidation x conservation: a graduated experience reaches the behavioural section", r -> {
            @SuppressWarnings("unchecked") var graduated = (List<String>) r.seen().get("graduated");
            if (graduated.isEmpty()) {return "no experience graduated";}
            // The graduated experiences reach the prompt through behavioural synthesis: each tendency names
            // the experiences it is rooted in. (No other section in this assembly reads graduated nodes.)
            String behavioural = section((String) r.seen().get("promptAva"), "BehavioralPromptSection");
            return graduated.stream().filter(n -> !n.startsWith("_")).anyMatch(behavioural::contains) ? null
                   : "graduated " + graduated + " but none is in ava's behavioural section: " + behavioural;
        }));

        // --- absent is not zero
        out.add(new Case("appraisal reply x absent: checks left out are recorded absent", r -> {
            var raw = r.hops(OMI, "appraisal.raw");
            if (raw.isEmpty()) {return "no raw appraisal for omi";}
            var h = raw.get(0);
            var problems = new ArrayList<String>();
            String absent = h.notes().getOrDefault("absent", "");
            for (var dim : io.casehub.neocortex.cognition.appraisal.SecDimensions.class.getDeclaredFields()) {
                if (dim.getType() != String.class) {continue;}
                String name;
                try {name = (String) dim.get(null);} catch (IllegalAccessException e) {continue;}
                if (!Set.of("relevance", "conduciveness", "controllability", "novelty", "urgency", "internal-standards",
                            "external-standards", "self-agency", "other-agency").contains(name)) {continue;}
                boolean sent = FlowModel.SPARSE_DIMENSIONS.contains(name);
                if (sent != h.values().containsKey("sec." + name)) {problems.add(name + (sent ? " sent but not recorded" : " left out but recorded as " + h.values().get("sec." + name)));}
                if (!sent && !List.of(absent.split(",")).contains(name)) {problems.add(name + " left out but not noted absent");}
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("regulation reply x absent: the intensities left out are recorded absent", r ->
                absentNoted(r, "reply.regulation", Set.of("peakOriginalIntensity", "regulatedIntensity"))));
        out.add(new Case("coping reply x absent: the lists left out are recorded absent", r ->
                absentNoted(r, "reply.coping", Set.of("goalOperations", "driveModulations", "attentionDirectives"))));
        out.add(new Case("goal-formation reply x absent: drive contributions left out are recorded absent", r ->
                absentNoted(r, "reply.goal-formation", Set.of("driveContributions"))));

        // --- neutral profile
        out.add(new Case("personality x neutral: every facet effect at the midpoint is exactly zero", r -> {
            var stages = r.of(CognitiveEntry.StageComputed.class).stream().filter(s -> s.agentId().equals(NEU)).toList();
            if (stages.isEmpty()) {return "no derivation stages traced for neu";}
            var problems = new TreeSet<String>();
            for (var s : stages) {
                for (var fe : s.facetEffects()) {
                    if (fe.facetScore() == 0.5 && fe.after() != fe.before()) {
                        problems.add(s.method() + "." + fe.field() + " " + fe.facet() + " " + fe.before() + " -> " + fe.after());
                    }
                }
            }
            return problems.isEmpty() ? null : "midpoint facets changed values: " + problems;
        }));
        out.add(new Case("personality x neutral: reaction gains are exactly 1.0", r -> {
            var hs = r.hops(NEU, "appraisal.reactivity");
            if (hs.isEmpty()) {return "no reactivity hop for neu";}
            var problems = new ArrayList<String>();
            for (var h : hs) {
                h.values().forEach((k, v) -> {if (k.startsWith("gain.") && v != 1.0) {problems.add(h.eventRef() + " " + k + "=" + v);}});
                if (!h.values().containsKey("gain.negative")) {problems.add(h.eventRef() + " no gain recorded");}
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));
        out.add(new Case("personality x neutral: a neutral agent's derived factors are 1.0", r -> {
            var defaults = r.host().beans.get(io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults.class)
                                     .forAgentOrDefaults(TENANT, NEU);
            var w = defaults.appraisalWeights();
            var problems = new ArrayList<String>();
            if (w.negativeReactivity() != 1.0) {problems.add("negativeReactivity " + w.negativeReactivity());}
            if (w.positiveReactivity() != 1.0) {problems.add("positiveReactivity " + w.positiveReactivity());}
            return problems.isEmpty() ? null : String.join("; ", problems);
        }));

        // --- isolation within one run
        out.add(new Case("all chains x isolation: no agent's hops carry another agent's partner or event", r -> {
            var problems = new ArrayList<String>();
            for (var e : r.entries()) {
                // The scripted goal-formation reply names the same goal for every agent (a harness artefact).
                String s = e.toString().toLowerCase(Locale.ROOT).replace(FlowModel.SCRIPTED_GOAL, "");
                // ava's events by their text (CAPS has a node named "betrayal" in every agent's network)
                if (!e.agentId().equals(AVA) && (s.contains("betrayed you") || s.contains("apologised"))) {problems.add(e.agentId() + " " + e.getClass().getSimpleName());}
                if (e.agentId().equals(OMI) && SAM.matcher(s).find()) {problems.add("omi " + e.getClass().getSimpleName() + " mentions sam");}
            }
            return problems.isEmpty() ? null : String.join("; ", problems.stream().distinct().toList());
        }));
        return out;
    }

    // ------------------------------------------------------------------ helpers

    /** With {@code -Dtrace.dump=<dir>}, writes the run's trace there, one entry per line, for reading by hand. */
    static void dump(Run run, String name) {
        String dir = System.getProperty("trace.dump");
        if (dir == null || dir.isBlank()) {return;}
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Path.of(dir));
            java.nio.file.Files.writeString(java.nio.file.Path.of(dir, "trace-" + name + ".txt"), canonical(run.entries())
                    + "\n\n=== calls " + run.seen().get("calls") + "\n=== promptAvaAppraised\n" + run.seen().get("promptAvaAppraised")
                    + "\n=== promptAva\n" + run.seen().get("promptAva") + "\n=== graduated " + run.seen().get("graduated")
                    + "\n=== tendencies " + run.seen().get("tendencies"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static void dumpText(String file, String text) {
        String dir = System.getProperty("trace.dump");
        if (dir == null || dir.isBlank()) {return;}
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Path.of(dir));
            java.nio.file.Files.writeString(java.nio.file.Path.of(dir, file), text);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    interface StagePair {void accept(String agent, EventRef ref, String from, String to, SignalHop a, SignalHop b);}

    /** Every pair of consecutive appraisal stages recorded on one agent's tick. */
    static void forEachStagePair(Run r, StagePair pair) {
        for (var agent : List.of(AVA, BEN, NEU, OMI)) {
            for (var raw : r.hops(agent, "appraisal.raw")) {
                SignalHop prev = raw;
                String prevName = "appraisal.raw";
                for (var stage : APPRAISAL_STAGES.subList(1, APPRAISAL_STAGES.size())) {
                    var h = r.at(agent, stage, raw.eventRef());
                    if (h == null) {continue;}
                    pair.accept(agent, raw.eventRef(), prevName, stage, prev, h);
                    prev = h;
                    prevName = stage;
                }
            }
        }
    }

    interface Expected {double of(SignalHop stage, double input, String key);}

    /** Each emotion a stage emits, recomputed from what the previous stage emitted and the stage's recorded factor. */
    static String stageOnce(Run r, String stage, Expected expected) {
        var problems = new ArrayList<String>();
        int[] compared = {0};
        forEachStagePair(r, (agent, ref, from, to, a, b) -> {
            if (!to.equals(stage)) {return;}
            for (var e : a.values().entrySet()) {
                if (!e.getKey().startsWith("emotion.")) {continue;}
                String key = e.getKey().substring(8);
                Double got = b.values().get(e.getKey());
                if (got == null) {problems.add(agent + " " + ref + " " + key + " dropped by " + stage); continue;}
                double want = expected.of(b, e.getValue(), key);
                compared[0]++;
                if (Double.isNaN(want)) {problems.add(agent + " " + ref + " " + key + " no factor recorded"); continue;}
                if (Math.abs(want - got) > EPS) {problems.add(agent + " " + ref + " " + key + " " + e.getValue() + " -> " + got + ", expected " + want);}
            }
        });
        if (compared[0] == 0 && problems.isEmpty()) {return "no emotion passed through " + stage;}
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    /** The emotions {@code receiver} recorded equal those {@code sender} emitted on the same agent's tick. */
    static String sameEmotions(Run r, String sender, String receiver) {
        var received = r.hops(receiver);
        if (received.isEmpty()) {return "no " + receiver + " recorded";}
        var problems = new ArrayList<String>();
        for (var h : received) {
            var s = r.at(h.agentId(), sender, h.eventRef());
            if (s == null) {problems.add(h.agentId() + " " + h.eventRef() + " " + receiver + " with no " + sender + " on its tick"); continue;}
            var a = emotionValues(s);
            var b = emotionValues(h);
            if (!a.equals(b)) {problems.add(h.agentId() + " " + h.eventRef() + " sent " + a + " received " + b);}
        }
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    static String biasMatches(Run r, String agent, String sourceHop, String biasSource) {
        var src = r.hops(agent, sourceHop);
        if (src.isEmpty()) {return "no " + sourceHop + " recorded for " + agent;}
        var problems = new ArrayList<String>();
        for (var h : src) {
            var bias = r.hops(agent, "mood.bias").stream()
                        .filter(b -> b.eventRef().equals(h.eventRef()) && biasSource.equals(b.notes().get("source")))
                        .findFirst().orElse(null);
            if (bias == null) {problems.add(h.eventRef() + " no mood bias '" + biasSource + "' on the tick"); continue;}
            for (var ax : List.of("p", "a", "d")) {
                if (Math.abs(h.values().get(ax) - bias.values().get(ax)) > EPS) {
                    problems.add(h.eventRef() + " " + ax + " " + h.values().get(ax) + " != bias " + bias.values().get(ax));
                }
            }
        }
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    static String absentNoted(Run r, String hop, Set<String> fields) {
        @SuppressWarnings("unchecked") var calls = (Map<String, Integer>) r.seen().get("calls");
        String category = hop.substring("reply.".length());
        var hs = r.hops(OMI, hop);
        if (hs.isEmpty()) {
            return calls.getOrDefault(category, 0) == 0 ? "the arc made no " + category + " call (parser not exercised)"
                   : "no " + hop + " recorded for omi's sparse reply";
        }
        var problems = new ArrayList<String>();
        for (var h : hs) {
            var absent = Set.of(h.notes().getOrDefault("absent", "").split(","));
            for (var f : fields) {
                if (!absent.contains(f)) {problems.add(f + " not noted absent (notes " + h.notes() + ")");}
                if (h.values().containsKey(f)) {problems.add(f + " recorded as " + h.values().get(f));}
            }
        }
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    static SignalHop lastBefore(Run r, SignalHop target, String name) {
        SignalHop last = null;
        for (var e : r.entries()) {
            if (e == target) {return last;}
            if (e instanceof SignalHop h && h.agentId().equals(target.agentId()) && h.hop().equals(name)) {last = h;}
        }
        return last;
    }

    static Map<String, Double> emotionValues(SignalHop h) {
        var out = new TreeMap<String, Double>();
        h.values().forEach((k, v) -> {if (k.startsWith("emotion.") || k.startsWith("pad.")) {out.put(k, v);}});
        return out;
    }

    static Set<String> padKeys(SignalHop h, String axis) {
        return h.values().keySet().stream().filter(k -> k.startsWith("pad.") && k.endsWith(axis)).collect(Collectors.toCollection(TreeSet::new));
    }

    /** The emotions a hop recorded, rebuilt. */
    static List<CognitiveEmotion> emotions(SignalHop h) {
        var out = new ArrayList<CognitiveEmotion>();
        for (var e : h.values().entrySet()) {
            if (!e.getKey().startsWith("emotion.")) {continue;}
            String key = e.getKey().substring(8);
            var type = EmotionType.valueOf(key.replaceAll("#.*", ""));
            Double p = h.values().get("pad." + key + ".p"), a = h.values().get("pad." + key + ".a"), d = h.values().get("pad." + key + ".d");
            out.add(new CognitiveEmotion(type, e.getValue(), "trace", FlowHost.START, EmotionSource.INTRINSIC,
                                         p == null ? null : new PadProjection(p, a, d)));
        }
        return out;
    }

    /** Bounds every applicable value of {@code hops}. */
    static String bounds(List<SignalHop> hops) {
        if (hops.isEmpty()) {return "no hops recorded";}
        var problems = new ArrayList<String>();
        for (var h : hops) {
            for (var e : h.values().entrySet()) {
                String k = e.getKey();
                double v = e.getValue();
                if (!Double.isFinite(v)) {problems.add(h.hop() + " " + k + "=" + v); continue;}
                boolean unit = k.startsWith("emotion.") || k.equals("exposureFelt") || k.equals("share");
                boolean pad = k.startsWith("pad.") || k.matches("(mood|after|decayed|before|settling)\\.[pad]") || k.matches("[pad]")
                              || k.startsWith("sec.");
                boolean gain = k.startsWith("gain.");
                if (unit && (v < 0 || v > 1)) {problems.add(h.agentId() + " " + h.eventRef() + " " + h.hop() + " " + k + "=" + v);}
                if (pad && (v < -1 || v > 1)) {problems.add(h.agentId() + " " + h.eventRef() + " " + h.hop() + " " + k + "=" + v);}
                if (gain && (v < 0.5 || v > 1.5)) {problems.add(h.agentId() + " " + h.eventRef() + " " + h.hop() + " " + k + "=" + v);}
            }
        }
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    static void check(List<String> problems, SignalHop h, String key, double lo, double hi) {
        Double v = h.values().get(key);
        if (v != null && !(v >= lo && v <= hi)) {problems.add(h.agentId() + " " + h.eventRef() + " " + h.hop() + " " + key + "=" + v + " outside [" + lo + "," + hi + "]");}
    }

    /** One section of a rendered prompt (by renderer class), or "" when it is absent. */
    static String section(String prompt, String renderer) {
        if (prompt == null) {return "";}
        int at = prompt.indexOf(renderer + "#");
        if (at < 0) {return "";}
        var next = Pattern.compile("\n[A-Za-z]+Section#").matcher(prompt);
        int end = next.find(at + 1) ? next.start() : prompt.length();
        return prompt.substring(at, end);
    }

    static String num(double v) {return String.format(Locale.ROOT, "%.2f", v);}

    static String canonical(List<CognitiveEntry> entries) {
        return entries.stream().map(SignalTraceTest::describe).collect(Collectors.joining("\n"));
    }

    /** An entry as text with map keys sorted, so the text depends only on the values. */
    static String describe(Object o) {
        if (o instanceof Map<?, ?> m) {
            var sorted = new TreeMap<String, String>();
            m.forEach((k, v) -> sorted.put(String.valueOf(k), describe(v)));
            return sorted.toString();
        }
        if (o instanceof java.util.Collection<?> c) {return c.stream().map(SignalTraceTest::describe).toList().toString();}
        if (o instanceof Record rec) {
            var sb = new StringBuilder(rec.getClass().getSimpleName()).append('[');
            for (var comp : rec.getClass().getRecordComponents()) {
                try {
                    var acc = comp.getAccessor();
                    acc.setAccessible(true);
                    sb.append(comp.getName()).append('=').append(describe(acc.invoke(rec))).append(',');
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
            return sb.append(']').toString();
        }
        return String.valueOf(o);
    }

    /** One agent's hops, without event references (tick numbers count every agent's ticks). */
    static String agentHops(Run r, String agent) {
        return r.allHops().stream().filter(h -> h.agentId().equals(agent))
                .map(h -> h.hop() + " " + describe(h.values()) + " " + describe(h.notes()))
                .collect(Collectors.joining("\n"));
    }

    @SuppressWarnings("unused")
    private static String join(Object... xs) {return Arrays.toString(xs);}
}
