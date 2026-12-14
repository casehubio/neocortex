package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Agent;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Arm;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Seen;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.IntFunction;

import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.ALPHA;
import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.BRAVO;
import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.goalText;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reader-stage predictions N1 to N5 of {@code docs/research/2026-12-13-motive-system-protocol.md}, section 13.4,
 * in the scripted pipeline: the candidate's level on the agent's own seeded goal node, in the arms S0, S1 and S2.
 * Observables: {@code docs/research/2026-12-14-motive-scripted-observables.md}, section 6. A test asserts what the
 * run showed; a prediction that did not hold is marked {@code PREDICTION Nx FAILED}.
 */
// An experiment, not a regression test: the grid takes minutes, more than the build's 300 s fork limit
// leaves room for. Run one class at a time: mvn -o test -pl cognition -Dmotive.experiment=true -Dtest=MotiveReaderPredictionsTest
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveReaderPredictionsTest {

    static final List<Grid> GRID = Grid.all();
    static final Grid CORNER = new Grid(0.5, FAST, false, MotiveCandidate.Form.LINEAR);
    static final List<Grid> ONCE = List.of(CORNER);
    static final Marks BOTH = Marks.cue(ALPHA, BRAVO);

    // ------------------------------------------------------------------ profiles and runs

    /** hi and lo of 6.1: the stage-one form at facet 0.8 and 0.2, times the residual draws, capped at 1. */
    static double[] strengths(Grid g) {
        double[][] r = g.residual() ? residuals(SEED, 1, 2) : new double[][]{{1, 1}};
        return new double[]{Math.min(1.0, strength(BASE, g.c(), HIGH) * r[0][0]), Math.min(1.0, strength(BASE, g.c(), LOW) * r[0][1])};
    }

    static Agent agent(String id, double alpha, double bravo) {
        return new Agent(id, descriptor(id, 0.5), List.of(new SeededAffinity(ALPHA, null, alpha, null), new SeededAffinity(BRAVO, null, bravo, null)));
    }

    static List<Agent> pq(Grid g) {
        double[] s = strengths(g);
        return List.of(agent("P", s[0], s[1]), agent("Q", s[1], s[0]));
    }

    record Run(GoalCarrier carrier, Map<String, List<Seen>> seen) {
        /** Ticks are 1-based. */
        Seen at(String agent, int tick) {return seen.get(agent).get(tick - 1);}
    }

    static Run play(Named c, Grid g, Arm arm, FlowHost.Path path, List<Agent> agents, int steps, IntFunction<Marks> marks,
                    Set<Integer> passAfter, Consumer<GoalCarrier> setup) {
        var carrier = GoalCarrier.create(path, c.at(g), arm, agents, null);
        var seen = new LinkedHashMap<String, List<Seen>>();
        for (Agent a : agents) {
            carrier.seat(a.id());
            seen.put(a.id(), new ArrayList<>());
        }
        setup.accept(carrier);
        for (int k = 1; k <= steps; k++) {
            for (Agent a : agents) {seen.get(a.id()).add(carrier.step(a.id(), marks.apply(k)));}
            if (passAfter.contains(k)) {carrier.pass();}
        }
        return new Run(carrier, seen);
    }

    /** The section's number for a goal node: {@code priority x (1 - driveWeight)}, with the weight of the default config. */
    static String fmt(double priority) {
        return String.format("%.2f", priority * (1 - io.casehub.neocortex.cognition.goal.CognitiveGoalConfig.defaults().driveWeight()));
    }

    static String orders(Run r, String agent, String a, String b) {
        var sb = new StringBuilder();
        for (Seen s : r.seen().get(agent)) {
            Boolean above = s.above(a, b);
            sb.append(above == null ? (s.index(a) >= 0 ? "a" : s.index(b) >= 0 ? "b" : "-") : above ? "A" : "B");
        }
        return sb.toString();
    }

    static String numbers(Run r, String agent, String domain) {
        var sb = new StringBuilder();
        for (Seen s : r.seen().get(agent)) {sb.append(s.number(domain) == null ? "  - " : String.format(Locale.ROOT, "%.2f", s.number(domain))).append(' ');}
        return sb.toString().trim();
    }

    static List<String> names(List<Named> candidates) {return candidates.stream().map(Named::name).toList();}

    static void report(String what, Object value) {System.out.println("MOTIVE-REPORT|" + what + "|" + value);}

    /** Why an affinity goal's line is missing from the prompt, from the node the tick read. */
    static String why(Seen t, String domain) {
        var n = t.nodeRead().get(domain);
        if (n == null) {return "NOGOAL";}
        if (n.get("status") != null && !"active".equals(n.get("status"))) {return n.get("status").toUpperCase(Locale.ROOT);}
        if (n.get("priority") != null && Double.parseDouble(n.get("priority")) < 0.1) {return "UNDERMIN";}
        return "ABSENT";
    }

    static String point(Grid g) {
        return (g.c() == 0.1 ? "a" : g.c() == 0.5 ? "b" : "c") + (g.rate() == SLOW ? "s" : "f") + (g.residual() ? "1" : "0") + (g.form() == MotiveCandidate.Form.LINEAR ? "L" : "S");
    }

    /**
     * One line per candidate: how many points held and, per miss tag (the word before the first colon of each
     * reason), the points. A point is c (a 0.1, b 0.5, c 1.0), rate (s slow, f fast), residual (0 off, 1 on), form (L, S).
     */
    static List<String> sum(String prediction, Verdicts v, List<Named> candidates) {
        var out = new ArrayList<String>();
        for (Named c : candidates) {
            var tags = new java.util.TreeMap<String, List<String>>();
            for (var miss : v.misses(c)) {
                var seen = new TreeSet<String>();
                for (String part : miss.reason().split(" ;; ")) {seen.add(part.substring(0, part.indexOf(':')));}
                for (String tag : seen) {tags.computeIfAbsent(tag, t -> new ArrayList<>()).add(point(miss.grid()));}
            }
            var sb = new StringBuilder("MOTIVE-SUM|" + prediction + "|" + c.name() + "|held " + (v.points() - v.misses(c).size()) + "/" + v.points());
            tags.forEach((tag, points) -> sb.append("|").append(tag).append(" ").append(points.size()).append(": ").append(String.join(",", points)));
            out.add(sb.toString());
        }
        out.forEach(System.out::println);
        return out;
    }

    /** Asserts the summary lines against the recorded result; with {@code -Dmotive.reader.record=true} only prints. */
    static void same(List<String> lines, List<String> recorded) {
        if (recorded != null) {assertThat(lines).isEqualTo(recorded);}
    }

    /** The lines of the recorded result ({@code motive/reader-stage-observed.txt}) for one prediction. */
    static List<String> recorded(String prediction) {
        if (Boolean.getBoolean("motive.reader.record")) {return null;}
        try (var in = MotiveReaderPredictionsTest.class.getResourceAsStream("/motive/reader-stage-observed.txt")) {
            if (in == null) {return List.of("(no recorded result)");}
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().filter(l -> l.startsWith("MOTIVE-SUM|" + prediction + "|")).toList();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ N1

    static String n1(Grid g, FlowHost.Path path) {
        double[] s = strengths(g);
        var r = play(C0, g, Arm.S0, path, List.of(agent("P", s[0], s[1])), 6, k -> BOTH, Set.of(3), c -> {});
        var seeded = r.carrier().nodes("P");
        for (String d : List.of(ALPHA, BRAVO)) {
            if (seeded.get(d) == null) {return "NOGOAL: no goal node for " + d + " (strengths " + s[0] + ", " + s[1] + "; seed log " + r.carrier().seedLog + ")";}
        }
        // Since the goal status rule (protocol 15.2) a seeded goal with no status is an appraisal concern, so N1's
        // clause "not in the concern list" fails by design (T5). That clause and its salience-map twin are tagged
        // CONCERN and SALIENCE (first tick seen) and no longer end the check, so the other clauses of N1 are still
        // judged: any other miss is tagged MISS as before.
        String concern = null, salience = null;
        for (int k = 1; k <= 6; k++) {
            Seen t = r.at("P", k);
            for (int i = 0; i < 2; i++) {
                String d = i == 0 ? ALPHA : BRAVO;
                if (!t.surfaced().contains(goalText(d))) {return "MISS: tick " + k + ": " + d + " goal not surfaced (" + t.surfaced() + ")";}
                if (t.number(d) == null) {return "MISS: tick " + k + ": " + d + " goal not in the prompt list " + t.prompt();}
                if (!fmt(s[i]).equals(String.format("%.2f", t.number(d)))) {return "MISS: tick " + k + ": " + d + " printed " + t.number(d) + ", (1 - driveWeight) x strength is " + fmt(s[i]);}
                if (concern == null && t.concern(d)) {concern = "CONCERN: tick " + k + ": " + d + " goal is an appraisal concern";}
                if (salience == null && t.salience().containsKey(goalText(d))) {salience = "SALIENCE: tick " + k + ": " + d + " goal has a salience entry " + t.salience().get(goalText(d));}
                var node = t.node().get(d);
                if (!String.valueOf(s[i]).equals(node.get("priority"))) {return "MISS: tick " + k + ": " + d + " priority is " + node.get("priority") + ", seeded " + s[i];}
                if (node.get("status") != null) {return "MISS: tick " + k + ": " + d + " has status " + node.get("status");}
            }
            if (!Boolean.TRUE.equals(t.above(ALPHA, BRAVO))) {return "MISS: tick " + k + ": the stronger want's goal is not above the other " + t.prompt();}
            if (t.concerns() == null) {return "MISS: tick " + k + ": no appraisal call was seen";}
        }
        if (concern != null || salience != null) {return concern == null ? salience : salience == null ? concern : concern + " ;; " + salience;}
        return null;
    }

    @Test
    void n1_todaysCode_seededAffinityGoal() {
        var points = GRID.stream().filter(g -> g.rate() == FAST && g.form() == MotiveCandidate.Form.LINEAR).toList();
        var v = Verdicts.of("N1|S0", List.of(C0), points, (c, g) -> n1(g, FlowHost.Path.FACTORY));
        var b = Verdicts.of("N1|S0 (builder corner)", List.of(C0), ONCE, (c, g) -> n1(g, FlowHost.Path.BUILDER));
        double[] s = strengths(CORNER);
        var r = play(C0, CORNER, Arm.S0, FlowHost.Path.FACTORY, List.of(agent("P", s[0], s[1])), 4, k -> BOTH, Set.of(3), c -> {});
        report("N1 corner, seed log", r.carrier().seedLog);
        report("N1 corner, tick 1 prompt goal list", r.at("P", 1).prompt());
        report("N1 corner, tick 4 prompt goal list (after the pass)", r.at("P", 4).prompt());
        report("N1 corner, tick 1 concern list", r.at("P", 1).concerns());
        report("N1 corner, tick 1 salience", r.at("P", 1).salience());
        report("N1 corner, every goal node of P after 4 steps", r.carrier().allGoals("P"));
        for (Grid g : points) {report("strengths hi/lo at c=" + g.c() + " residual " + g.residual(), strengths(g)[0] + " / " + strengths(g)[1]);}
        var lines = concat(sum("N1|S0", v, List.of(C0)), sum("N1|S0 builder", b, List.of(C0)));
        // PREDICTION N1 FAILED (2 of the 6 profiles): a seeded affinity goal is surfaced and printed / with the
        // residual on at c = 0.5 and c = 1.0 the lower declared strength is under 0.3 (0.293, 0.241) and
        // SyntheticGraphWriter.writeAffinityGoals writes no goal node for it.
        // PREDICTION N1 FAILED (the other 4 profiles and the builder corner, since the goal status rule of protocol
        // 15.2; by design, T5): it is not in the appraisal concern list / from tick 1 both seeded goals are in the
        // concern list and have a salience entry (0.33 each): AppraisalTickParticipant.buildActiveConcerns now counts
        // a goal with no status as active. Before that change this clause held at these 4 profiles (recorded
        // "held 4/6"). The other clauses of N1 still hold there: surfaced, printed in order of strength with
        // (1 - driveWeight) x strength, priority as seeded and no status at every tick, the pass after step 3 included.
        same(lines, recorded("N1"));
    }

    // ------------------------------------------------------------------ T4 (protocol 15.3)

    /** Every goal node of the agent: name to priority, status and confidence. */
    static Map<String, String> goalState(GoalCarrier carrier, String agent) {
        var out = new java.util.TreeMap<String, String>();
        for (var n : carrier.goalNodes(agent)) {
            out.put(n.name(), "priority=" + n.properties().get("priority") + " status=" + n.properties().get("status") + " confidence=" + n.confidence());
        }
        return out;
    }

    /**
     * T4: a consolidation pass leaves the priority, status and confidence of a seeded goal with no status unchanged.
     * The control shows the pass is live: the same goal, once the host gives it status active, is rewritten.
     */
    @Test
    void t4_consolidationPassLeavesANoStatusSeededGoalUnchanged() {
        for (FlowHost.Path path : FlowHost.Path.values()) {
            double[] s = strengths(CORNER);
            var carrier = GoalCarrier.create(path, C0.at(CORNER), Arm.S0, List.of(agent("P", s[0], s[1])), null);
            carrier.step("P", BOTH);
            var seeded = goalState(carrier, "P");
            report("T4 " + path + " seeded goals before any pass", seeded);
            assertThat(seeded).containsKeys(goalText(ALPHA), goalText(BRAVO));
            assertThat(seeded.values()).allSatisfy(v -> assertThat(v).contains(" status=null "));
            assertThat(seeded.get(goalText(ALPHA))).startsWith("priority=" + s[0] + " ");
            carrier.pass();
            assertThat(goalState(carrier, "P")).as("after the first pass").isEqualTo(seeded);
            carrier.step("P", BOTH);
            carrier.pass();
            assertThat(goalState(carrier, "P")).as("after a tick and a second pass").isEqualTo(seeded);
            // Control: the phase does act on a goal it sees.
            var alpha = carrier.affinityGoal("P", ALPHA);
            carrier.host.mindMap.updateNode(alpha.id(), io.casehub.neocortex.mindmap.NodeUpdate.empty().withPropertiesToSet(Map.of("status", "active")), FlowHost.TENANT);
            carrier.pass();
            var after = goalState(carrier, "P");
            report("T4 " + path + " control, alpha made active, after a pass", after.get(goalText(ALPHA)));
            assertThat(after.get(goalText(ALPHA))).doesNotStartWith("priority=" + s[0] + " ");
            assertThat(after.get(goalText(BRAVO))).isEqualTo(seeded.get(goalText(BRAVO)));
        }
    }

    // ------------------------------------------------------------------ N2 (and N4 from the same run)

    /** The N2 run is read by N2, its later ticks and N4: played once per candidate, point, arm and path. */
    static final Map<String, Run> N2_RUNS = new java.util.concurrent.ConcurrentHashMap<>();

    static Run n2run(Named c, Grid g, Arm arm, FlowHost.Path path) {
        return N2_RUNS.computeIfAbsent(c.name() + "|" + g + "|" + arm + "|" + path, key -> {
            var r = play(c, g, arm, path, pq(g), 4, k -> BOTH, Set.of(2), x -> {});
            return new Run(null, r.seen());
        });
    }

    static String order(Run r, int tick) {
        Seen p = r.at("P", tick), q = r.at("Q", tick);
        for (String d : List.of(ALPHA, BRAVO)) {
            if (p.index(d) < 0) {return why(p, d) + ": tick " + tick + " P has no " + d + " line; node read " + p.nodeRead().get(d);}
            if (q.index(d) < 0) {return why(q, d) + ": tick " + tick + " Q has no " + d + " line; node read " + q.nodeRead().get(d);}
        }
        boolean pa = p.above(ALPHA, BRAVO), qa = q.above(BRAVO, ALPHA);
        if (pa && qa) {return null;}
        boolean tie = (!pa && Objects.equals(p.read(ALPHA, "priority"), p.read(BRAVO, "priority"))) || (!qa && Objects.equals(q.read(ALPHA, "priority"), q.read(BRAVO, "priority")));
        return (tie ? "TIE" : "ORDER") + ": tick " + tick + ": P alpha above " + pa + " (priorities " + p.read(ALPHA, "priority") + " / " + p.read(BRAVO, "priority")
               + "), Q bravo above " + qa + " (priorities alpha " + q.read(ALPHA, "priority") + " / bravo " + q.read(BRAVO, "priority") + ")";
    }

    static String n2(Named c, Grid g, Arm arm, FlowHost.Path path) {
        return order(n2run(c, g, arm, path), arm == Arm.S2 ? 3 : 1);
    }

    static String n2later(Named c, Grid g, Arm arm, FlowHost.Path path) {
        var r = n2run(c, g, arm, path);
        var out = new ArrayList<String>();
        for (int k = 2; k <= 4; k++) {
            if (arm == Arm.S2 && k == 3) {continue;}
            String miss = order(r, k);
            if (miss != null) {out.add(miss);}
        }
        return out.isEmpty() ? null : String.join(" ;; ", out);
    }

    static final Map<String, Verdicts> N2 = new LinkedHashMap<>(), N2_LATER = new LinkedHashMap<>(), N4 = new LinkedHashMap<>();

    @Test
    void n2_strongerWantListedFirst_swapSwapsTheOrder() {
        for (Arm arm : Arm.values()) {
            N2.put(arm.name(), Verdicts.of("N2|" + arm, LISTED, GRID, (c, g) -> n2(c, g, arm, FlowHost.Path.FACTORY)));
            N2.put(arm + " builder", Verdicts.of("N2|" + arm + " (builder corner)", LISTED, ONCE, (c, g) -> n2(c, g, arm, FlowHost.Path.BUILDER)));
            N2_LATER.put(arm.name(), Verdicts.of("N2 later ticks (reported)|" + arm, LISTED, GRID, (c, g) -> n2later(c, g, arm, FlowHost.Path.FACTORY)));
        }
        for (Arm arm : Arm.values()) {
            for (Named c : List.of(C1, C2A, C2B_02)) {
                var r = n2run(c, CORNER, arm, FlowHost.Path.FACTORY);
                report("N2 corner " + arm + " " + c + " order per tick (A: own stronger above)", "P " + orders(r, "P", ALPHA, BRAVO) + " Q " + orders(r, "Q", BRAVO, ALPHA)
                        + " | P alpha " + numbers(r, "P", ALPHA) + " | P bravo " + numbers(r, "P", BRAVO) + " | Q alpha " + numbers(r, "Q", ALPHA) + " | Q bravo " + numbers(r, "Q", BRAVO));
            }
        }
        var lines = new ArrayList<String>();
        N2.forEach((key, v) -> lines.addAll(sum("N2|" + key, v, LISTED)));
        N2_LATER.forEach((key, v) -> lines.addAll(sum("N2 later ticks|" + key, v, LISTED)));
        // PREDICTION N2 FAILED: the goal of the stronger want is listed above the other, and swapping swaps the order /
        // S0 and S1 at tick 1 (the seeded strength; no candidate value has been read yet): held at 16 of 24, at 8 the
        // lower strength is under 0.3 and has no goal node. S2 after the first pass: 8 of 24 (C1, C2a and their C3),
        // 6 of 24 (C2b and its C3: two clamp ties); at 8 the lower goal (confidence under 0.4) is made dormant by
        // GoalPrioritizationPhase, at 8 there is no goal node.
        same(lines, recorded("N2") == null ? null : concat(recorded("N2"), recorded("N2 later ticks")));
    }

    // ------------------------------------------------------------------ N4

    static String n4(Named c, Grid g, Arm arm, FlowHost.Path path) {
        var r = n2run(c, g, arm, path);
        var out = new ArrayList<String>();
        for (int k : new int[]{3, 4}) {
            Seen p = r.at("P", k), q = r.at("Q", k);
            Double lp = p.read(ALPHA, arm.property()), lq = q.read(ALPHA, arm.property());
            if (lp == null || lq == null) {
                out.add("NOLEVEL: tick " + k + " no " + arm.property() + " on a node: P " + p.nodeRead().get(ALPHA) + " Q " + q.nodeRead().get(ALPHA));
            } else if (!(lp > lq)) {
                out.add("SAMELEVEL: tick " + k + " levels P " + lp + " Q " + lq);
            } else if (!p.concern(ALPHA) || !q.concern(ALPHA)) {
                out.add("NOTCONCERN: tick " + k + " in concern list P " + p.concern(ALPHA) + " Q " + q.concern(ALPHA) + "; status P "
                        + p.nodeRead().get(ALPHA).get("status") + " Q " + q.nodeRead().get(ALPHA).get("status"));
            } else {
                Double sp = p.salience().get(goalText(ALPHA)), sq = q.salience().get(goalText(ALPHA));
                if (sp == null || sq == null || !(sp > sq)) {out.add("READER: tick " + k + " levels P " + lp + " Q " + lq + ", salience P " + sp + " Q " + sq);}
            }
        }
        return out.isEmpty() ? null : String.join(" ;; ", out);
    }

    @Test
    void n4_salienceOfTheConcernFollowsTheLevel() {
        for (Arm arm : Arm.values()) {
            N4.put(arm.name(), Verdicts.of("N4|" + arm + (arm == Arm.S0 ? " (reported, not required)" : ""), LISTED, GRID, (c, g) -> n4(c, g, arm, FlowHost.Path.FACTORY)));
            N4.put(arm + " builder", Verdicts.of("N4|" + arm + " (builder corner)", LISTED, ONCE, (c, g) -> n4(c, g, arm, FlowHost.Path.BUILDER)));
        }
        for (Arm arm : Arm.values()) {
            var r = n2run(C2B_02, CORNER, arm, FlowHost.Path.FACTORY);
            for (int k : new int[]{3, 4}) {
                report("N4 corner " + arm + " C2b(0.2) tick " + k, "P node " + r.at("P", k).nodeRead().get(ALPHA) + " salience " + new java.util.TreeMap<>(r.at("P", k).salience())
                        + " concerns " + r.at("P", k).concerns() + " || Q node " + r.at("Q", k).nodeRead().get(ALPHA) + " salience " + new java.util.TreeMap<>(r.at("Q", k).salience())
                        + " concerns " + r.at("Q", k).concerns());
            }
        }
        var lines = new ArrayList<String>();
        N4.forEach((key, v) -> lines.addAll(sum("N4|" + key, v, LISTED)));
        // PREDICTION N4 FAILED: a higher level gives the concern a higher salience / 0 of 24 for every candidate in
        // every arm. S0 (reported, not required): since the goal status rule of protocol 15.2 the goal is a concern
        // (it was not, when first recorded: tag NOTCONCERN), and the miss is now the same as in S1 and S2: tag READER,
        // the salience is equal (0.33 against 0.33) at two levels of the same want. The NOLEVEL (no goal node) and
        // SAMELEVEL points are as first recorded. S1, S2, unchanged: where both goals are concerns the salience is
        // equal at two levels (ConcernBasedSalienceStrategy counts shared words); elsewhere the goal is dormant,
        // absent, or the two levels are equal.
        same(lines, recorded("N4"));
    }

    // ------------------------------------------------------------------ N3

    static final double N3_BRAVO = 0.7;

    static Run n3run(Named c, Grid g, Arm arm, FlowHost.Path path, boolean raised) {
        double alpha = Math.min(1.0, strength(BASE, g.c(), 0.5) * (g.residual() ? residuals(SEED, 1, 2)[0][0] : 1.0));
        return play(c, g, arm, path, List.of(agent("R", alpha, N3_BRAVO)), 12, k -> k == 10 ? Marks.met(ALPHA, BRAVO) : BOTH, Set.of(4, 8),
                    x -> {if (raised) {x.clock("R", ALPHA, 40);}});
    }

    /** At tick k (2..12): does the candidate's own state, after step k-1, put alpha's level above bravo's? */
    static boolean levelAbove(Run r, int tick) {
        var s = r.at("R", tick - 1).state();
        return s.level.get(ALPHA) > s.level.get(BRAVO);
    }

    /** TRUE only when the line order rests on different numbers on the two nodes the tick read. */
    static Boolean above(Run r, int tick) {
        Seen t = r.at("R", tick);
        Boolean above = t.above(ALPHA, BRAVO);
        if (above == null) {return null;}
        return above && !Objects.equals(t.read(ALPHA, "priority"), t.read(BRAVO, "priority"));
    }

    /** READER when both lines are there (or tied on the nodes); else why a line is missing. */
    static String missTag(Seen t) {
        for (String d : List.of(ALPHA, BRAVO)) {
            if (t.index(d) < 0) {return why(t, d);}
        }
        return Objects.equals(t.read(ALPHA, "priority"), t.read(BRAVO, "priority")) ? "READER-TIE" : "READER";
    }

    static String n3(Named c, Grid g, Arm arm, FlowHost.Path path) {
        var raised = n3run(c, g, arm, path, true);
        var control = n3run(c, g, arm, path, false);
        String seen = " (raised " + orders(raised, "R", ALPHA, BRAVO) + ", control " + orders(control, "R", ALPHA, BRAVO) + ")";
        int t = -1;
        var levelTicks = new ArrayList<Integer>();
        for (int k = 2; k <= 10; k++) {
            if (levelAbove(raised, k)) {levelTicks.add(k);}
            if (t < 0 && Boolean.TRUE.equals(above(raised, k))) {t = k;}
        }
        if (t < 0) {
            if (levelTicks.isEmpty()) {return "FORM: the candidate's levels never put alpha above bravo" + seen;}
            var tags = new TreeSet<String>();
            for (int k : levelTicks) {tags.add(missTag(raised.at("R", k)));}
            return String.join("+", tags) + ": the levels put alpha above at ticks " + levelTicks + ", the prompt at none" + seen;
        }
        for (int k = t; k <= 10; k++) {
            Boolean a = above(raised, k);
            if (!Boolean.TRUE.equals(a)) {
                String tag = !levelAbove(raised, k) ? "FORM" : missTag(raised.at("R", k));
                return tag + ": alpha above from tick " + t + ", lost at tick " + k + "; node read " + raised.at("R", k).nodeRead() + seen;
            }
        }
        if (Boolean.TRUE.equals(above(control, t))) {return "CONTROL: alpha is above at tick " + t + " without the raised deprivation" + seen;}
        return null;
    }

    static final Map<String, Verdicts> N3 = new LinkedHashMap<>();

    @Test
    void n3_deprivationOfTheLowerWantPutsItsGoalFirst() {
        for (Arm arm : Arm.values()) {
            N3.put(arm.name(), Verdicts.of("N3|" + arm, LEVELLED, GRID, (c, g) -> n3(c, g, arm, FlowHost.Path.FACTORY)));
            N3.put(arm + " builder", Verdicts.of("N3|" + arm + " (builder corner)", LEVELLED, ONCE, (c, g) -> n3(c, g, arm, FlowHost.Path.BUILDER)));
        }
        var slow = new Grid(0.5, SLOW, false, MotiveCandidate.Form.LINEAR);
        for (Arm arm : Arm.values()) {
            for (Named c : List.of(C2A, C2B_02)) {
                var r = n3run(c, slow, arm, FlowHost.Path.FACTORY, true);
                report("N3 slow corner, raised, " + arm + " " + c, "order " + orders(r, "R", ALPHA, BRAVO) + " | alpha " + numbers(r, "R", ALPHA) + " | bravo " + numbers(r, "R", BRAVO));
                for (int k : new int[]{4, 5, 6}) {report("N3 slow corner, raised, " + arm + " " + c + " tick " + k + " goal list", r.at("R", k).prompt() + " node read " + r.at("R", k).nodeRead());}
            }
        }
        var lines = new ArrayList<String>();
        N3.forEach((key, v) -> lines.addAll(sum("N3|" + key, v, LEVELLED)));
        // PREDICTION N3 FAILED: deprivation of the lower want puts its goal first until a "met" event, across passes /
        // S0: held at the 12 slow-rate points, at the 12 fast-rate points both levels are at their ceiling (candidate
        // form). S1: 0 of 24, the tick after each pass prints both goals with the same number (the phase has rewritten
        // priority from urgency, which nothing wrote). S2: 12 of 24; the order changes only at a pass.
        same(lines, recorded("N3"));
    }

    // ------------------------------------------------------------------ N5

    static Run n5run(Named c, Grid g, Arm arm, FlowHost.Path path, boolean met) {
        double[] s = strengths(g);
        return play(c, g, arm, path, List.of(agent("P", s[0], s[1])), 12, k -> met && k == 6 ? Marks.met(ALPHA, BRAVO) : BOTH, Set.of(4, 8), x -> {});
    }

    static final Set<String> N5_FIRST_WRITE = new TreeSet<>();

    static String n5(Named c, Grid g, Arm arm, FlowHost.Path path) {
        var met = n5run(c, g, arm, path, true);
        var unmet = n5run(c, g, arm, path, false);
        var out = new ArrayList<String>();
        Double a6 = met.at("P", 6).number(ALPHA), a7 = met.at("P", 7).number(ALPHA);
        double l5 = met.at("P", 5).state().level.get(ALPHA), l6 = met.at("P", 6).state().level.get(ALPHA);
        if (a6 == null || a7 == null) {
            out.add((a6 == null ? why(met.at("P", 6), ALPHA) + "@6" : why(met.at("P", 7), ALPHA) + "@7") + "(met): alpha line at tick 6 " + a6 + ", at tick 7 " + a7 + "; node read at 7 " + met.at("P", 7).nodeRead().get(ALPHA));
        } else if (!(a7 < a6)) {
            out.add((l6 < l5 ? "READER" : "FORM") + "(met): level " + l5 + " -> " + l6 + ", printed " + a6 + " -> " + a7 + " (alpha " + numbers(met, "P", ALPHA) + ")");
        }
        Double b7 = met.at("P", 7).number(BRAVO), u7 = unmet.at("P", 7).number(BRAVO);
        if (!Objects.equals(b7, u7)) {out.add("BRAVO(met): bravo printed " + b7 + " with the met event, " + u7 + " without");}
        if (!c.name().contains(",-")) {
            for (int k = 3; k <= 12; k++) {
                Double before = unmet.at("P", k - 1).number(ALPHA), now = unmet.at("P", k).number(ALPHA);
                double lb = unmet.at("P", k - 2).state().level.get(ALPHA), ln = unmet.at("P", k - 1).state().level.get(ALPHA);
                if (before != null && now == null) {
                    out.add(why(unmet.at("P", k), ALPHA) + "(unmet): alpha line gone at tick " + k + "; node read " + unmet.at("P", k).nodeRead().get(ALPHA));
                    break;
                }
                if (before != null && now < before) {
                    out.add((ln < lb ? "FORM" : "READER") + "(unmet@" + k + "): printed " + before + " -> " + now + " at tick " + k + ", level " + lb + " -> " + ln + " (alpha " + numbers(unmet, "P", ALPHA) + ")");
                    break;
                }
            }
        }
        Double first = unmet.at("P", 1).number(ALPHA), second = unmet.at("P", 2).number(ALPHA);
        N5_FIRST_WRITE.add(arm + " " + c + ": " + (second == null ? "line gone at tick 2" : first != null && second < first ? "falls" : "does not fall"));
        return out.isEmpty() ? null : String.join(" ;; ", out);
    }

    static final Map<String, Verdicts> N5 = new LinkedHashMap<>();

    @Test
    void n5_metLowersThePrintedNumber_unmetNeverFalls() {
        for (Arm arm : Arm.values()) {
            N5.put(arm.name(), Verdicts.of("N5|" + arm, LEVELLED, GRID, (c, g) -> n5(c, g, arm, FlowHost.Path.FACTORY)));
            N5.put(arm + " builder", Verdicts.of("N5|" + arm + " (builder corner)", LEVELLED, ONCE, (c, g) -> n5(c, g, arm, FlowHost.Path.BUILDER)));
        }
        for (Arm arm : Arm.values()) {
            for (Named c : List.of(C2A, C2B_02)) {
                var m = n5run(c, CORNER, arm, FlowHost.Path.FACTORY, true);
                var u = n5run(c, CORNER, arm, FlowHost.Path.FACTORY, false);
                report("N5 corner " + arm + " " + c + " printed numbers per tick", "met: alpha " + numbers(m, "P", ALPHA) + " | bravo " + numbers(m, "P", BRAVO)
                        + " || no met: alpha " + numbers(u, "P", ALPHA) + " | bravo " + numbers(u, "P", BRAVO));
                for (int k : new int[]{4, 5, 6}) {report("N5 corner " + arm + " " + c + " no met, tick " + k + " goal list", u.at("P", k).prompt());}
            }
        }
        report("N5 tick 1 (seeded strength) to tick 2 (first candidate level), reported", N5_FIRST_WRITE);
        var lines = new ArrayList<String>();
        N5.forEach((key, v) -> lines.addAll(sum("N5|" + key, v, LEVELLED)));
        // PREDICTION N5 FAILED: "met" lowers the printed number on the next tick, B unchanged; unmet and cued it never
        // falls / S0: C2b and its C3 hold (24 of 24; C3[C2b(0.2),-] 20 of 24); C2a and its C3 0 of 24, the line is gone on the
        // next tick (level 0, under minimumSurfacingPriority) instead of printed lower. S1: the number falls at the
        // tick after a pass with no "met" event (C3 with the lowering sign is exempt from that clause). S2: 0 of 24,
        // "met" does not reach the printed number before the next pass, and the number falls at the first pass.
        same(lines, recorded("N5"));
    }
}
