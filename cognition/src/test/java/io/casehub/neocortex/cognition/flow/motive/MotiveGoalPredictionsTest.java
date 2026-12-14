package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Predictions M6, M8, M12 and M15, and the axis-wiring parts of M20 and M21, in the scripted pipeline with
 * <b>axis wiring</b>: A is written as the {@code AFFILIATION} node and B as the {@code COMPETENCE} node, a host
 * {@code DriveOrchestrator} reads them through the existing {@code MindMapDriveSource}, and a host
 * {@code DriveGoalMapper} links each axis to one goal. This is not the default assembly (no main code constructs a
 * {@code MindMapDriveSource}); with default wiring no node reaches the goal machinery at all. Steps are 61 minutes,
 * so every tick is outside the goal cooldown.
 */
// An experiment, not a regression test: the grid takes minutes, more than the build's 300 s fork limit
// leaves room for. Run one class at a time: mvn -o test -pl cognition -Dmotive.experiment=true -Dtest=MotiveGoalPredictionsTest
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveGoalPredictionsTest {

    static final List<Grid> GRID = Grid.all();
    static final Grid CORNER = new Grid(0.5, FAST, false, MotiveCandidate.Form.LINEAR);
    static final Duration STEP = Duration.ofMinutes(61);
    static final Marks BOTH = Marks.cue(A, B);
    static final Marks BOTH_COMMITTED = new Marks(Set.of(A, B), Set.of(), Set.of(A, B));

    /** One agent's tick as the goal machinery showed it. */
    record Tick(Map<String, Double> node, double affiliation, double competence, List<DriveGoalProposal> motiveProposals,
                List<DriveGoalProposal> allProposals, MotiveState before, MotiveState state) {
        String slot() {return motiveProposals.isEmpty() ? null : motiveProposals.get(0).goalName();}

        String proposalsText() {
            var sb = new StringBuilder();
            for (var p : allProposals) {sb.append(p.goalName()).append('@').append(p.driveIntensity()).append(' ');}
            return sb.toString();
        }
    }

    static Tick step(MotiveDriver d, String agent, String key, Marks marks) {
        var before = d.state(agent) != null ? d.state(agent).copy() : null;
        d.step(agent, STEP, key, "a bell rang", "mara", marks);
        var core = d.host.core;
        var profile = core.drives().currentDrives(agent, TENANT).orElseThrow().drives();
        var all = core.goals().currentProposals(agent, TENANT).orElse(List.of());
        var motive = all.stream().filter(p -> GOAL_A.equals(p.goalName()) || GOAL_B.equals(p.goalName())).toList();
        return new Tick(d.nodeLevels(agent), profile.get(DriveAxis.AFFILIATION).intensity(), profile.get(DriveAxis.COMPETENCE).intensity(),
                        motive, all, before, d.state(agent) != null ? d.state(agent).copy() : null);
    }

    // ------------------------------------------------------------------ M6

    record Adoption(int tick, String goal) {}

    record M6Run(Map<String, Adoption> adoption, Map<String, List<Tick>> ticks, Map<String, Double> strengthA, boolean bridgeWroteNodes) {}

    static M6Run m6run(Named candidate, Grid g, FlowHost.Path path, double facetP, double facetQ, boolean axis) {
        var h = withBridge(axis ? axisHost(path) : defaultHost(path));
        var d = new MotiveDriver(h, candidate.at(g), axis ? AXIS : PLACEHOLDER);
        var facets = new LinkedHashMap<String, Double>();
        facets.put("P", facetP);
        facets.put("Q", facetQ);
        var strength = new LinkedHashMap<String, Double>();
        int index = 0;
        for (var e : facets.entrySet()) {
            h.descriptors.put(e.getKey(), descriptor(e.getKey(), e.getValue()));
            var profile = profile(index++, e.getValue(), g, BASE);
            d.seat(e.getKey(), profile);
            strength.put(e.getKey(), profile.strength.get(A));
        }
        var adoption = new LinkedHashMap<String, Adoption>();
        var ticks = new LinkedHashMap<String, List<Tick>>();
        boolean bridged = true;
        for (int k = 1; k <= 8; k++) {
            for (String agent : facets.keySet()) {
                var t = step(d, agent, "note", k == 1 ? BOTH_COMMITTED : BOTH);
                ticks.computeIfAbsent(agent, a -> new ArrayList<>()).add(t);
                if (!adoption.containsKey(agent) && t.slot() != null) {
                    adoption.put(agent, new Adoption(k, t.slot()));
                    // The host adopts the slot winner; the bridge writes its goal node on the agent's next tick.
                    h.core.goals().appendGoals(agent, TENANT, List.of(t.motiveProposals().get(0)));
                } else if (adoption.containsKey(agent) && adoption.get(agent).tick() == k - 1) {
                    String goal = adoption.get(agent).goal();
                    bridged &= h.mindMap.search(MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.GOAL)
                                                         .withPropertyFilter("agent-id", agent)).stream()
                                        .anyMatch(n -> goal.equals(n.name()) && "active".equals(n.properties().get("status"))
                                                       && n.properties().get("origin-drive") != null);
                }
            }
        }
        return new M6Run(adoption, ticks, strength, bridged);
    }

    /** The agent that adopts the A-linked goal first, or adopts it where the other adopts the B-linked goal; else null. */
    static String ahead(M6Run r) {
        var p = r.adoption().get("P");
        var q = r.adoption().get("Q");
        if (p == null || q == null) {
            if (p != null && GOAL_A.equals(p.goal())) {return "P";}
            if (q != null && GOAL_A.equals(q.goal())) {return "Q";}
            return null;
        }
        if (GOAL_A.equals(p.goal()) && (GOAL_B.equals(q.goal()) || p.tick() < q.tick())) {return "P";}
        if (GOAL_A.equals(q.goal()) && (GOAL_B.equals(p.goal()) || q.tick() < p.tick())) {return "Q";}
        return null;
    }

    static String m6(Named c, Grid g, FlowHost.Path path) {
        var run = m6run(c, g, path, HIGH, LOW, true);
        var reversed = m6run(c, g, path, LOW, HIGH, true);
        if (!run.bridgeWroteNodes() || !reversed.bridgeWroteNodes()) {return "the bridge wrote no goal node for an adopted goal";}
        String stronger = run.strengthA().get("P") > run.strengthA().get("Q") ? "P" : "Q";
        String ahead = ahead(run), aheadReversed = ahead(reversed);
        if (!stronger.equals(ahead)) {
            return "stronger in A is " + stronger + " but ahead is " + ahead + "; adoption " + run.adoption()
                   + "; tick 1 P " + run.ticks().get("P").get(0).proposalsText() + "| Q " + run.ticks().get("Q").get(0).proposalsText();
        }
        if (aheadReversed == null || aheadReversed.equals(ahead)) {return "reversing the facet did not reverse the order: " + ahead + " then " + aheadReversed;}
        return null;
    }

    /** P and Q must not differ: the same proposals with the same intensities at every tick. */
    static String noDifference(Named c, Grid g, FlowHost.Path path, boolean axis) {
        var run = m6run(c, g, path, HIGH, LOW, axis);
        for (int k = 0; k < 8; k++) {
            String p = run.ticks().get("P").get(k).proposalsText(), q = run.ticks().get("Q").get(k).proposalsText();
            if (!p.equals(q)) {return "tick " + (k + 1) + ": P " + p + "| Q " + q;}
        }
        return null;
    }

    @Test
    void m6_strongerMotiveAdoptsItsGoalFirst() {
        var v = Verdicts.of("M6", LISTED, GRID, (c, g) -> m6(c, g, FlowHost.Path.FACTORY));
        var b = Verdicts.of("M6 (builder corner)", LISTED, List.of(CORNER), (c, g) -> m6(c, g, FlowHost.Path.BUILDER));
        var c0 = Verdicts.of("M6 (C0, C4: P and Q must not differ; axis wiring)", List.of(C0, C4), List.of(CORNER), (c, g) -> noDifference(c, g, FlowHost.Path.FACTORY, true));
        var c0d = Verdicts.of("M6 (C0, C4: P and Q must not differ; default wiring)", List.of(C0, C4), List.of(CORNER), (c, g) -> noDifference(c, g, FlowHost.Path.FACTORY, false));
        // Reported: what the profile showed for P and Q at the corner, per candidate.
        for (Named c : LISTED) {
            var run = m6run(c, CORNER, FlowHost.Path.FACTORY, HIGH, LOW, true);
            var sb = new StringBuilder();
            for (int k = 0; k < 4; k++) {
                sb.append(String.format(Locale.ROOT, " t%d P %.3f/%.3f Q %.3f/%.3f;", k + 1, run.ticks().get("P").get(k).affiliation(), run.ticks().get("P").get(k).competence(),
                                        run.ticks().get("Q").get(k).affiliation(), run.ticks().get("Q").get(k).competence()));
            }
            System.out.println("MOTIVE-REPORT|M6 profile AFFILIATION/COMPETENCE at the corner|" + c + "|" + sb + " adoption " + run.adoption());
        }
        // PREDICTION M6 FAILED: the agent whose strength of A is higher adopts the A-linked goal on an earlier tick
        // / under axis wiring both agents are offered goal-a on tick 1 at the same intensity, before any node exists,
        // for every candidate at all 24 grid points and at the builder corner. The level comes from
        // MindMapDriveSource's fallback when there is no node plus DriveComposer's personality term; neither reads
        // the candidate. Under default wiring no reader turns a node into a goal at all.
        var all = LISTED.stream().map(Named::name).toList();
        assertThat(v.failed()).isEqualTo(all);
        assertThat(b.failed()).isEqualTo(all);
        for (Named c : LISTED) {
            assertThat(v.misses(c)).hasSize(GRID.size());
            assertThat(v.misses(c)).allSatisfy(m -> assertThat(m.reason()).contains("P=Adoption[tick=1, goal=goal-a], Q=Adoption[tick=1, goal=goal-a]"));
            assertThat(b.misses(c)).allSatisfy(m -> assertThat(m.reason()).contains("P=Adoption[tick=1, goal=goal-a], Q=Adoption[tick=1, goal=goal-a]"));
        }
        assertThat(c0.failed()).isEmpty();
        assertThat(c0d.failed()).isEmpty();
    }

    // ------------------------------------------------------------------ M8

    static final double M8_BASE_B = 0.7;

    static String m8(Named c, Grid g, FlowHost.Path path, List<String> winnersOut) {
        var h = axisHost(path);
        var d = new MotiveDriver(h, c.at(g), AXIS);
        h.descriptors.put("R", descriptor("R", 0.5));
        d.seat("R", profile(0, 0.5, g, M8_BASE_B).clock(A, 40));
        var ticks = new ArrayList<Tick>();
        for (int k = 1; k <= 15; k++) {ticks.add(step(d, "R", "note", k == 13 ? Marks.met(B, A) : BOTH));}
        var winners = new ArrayList<String>();
        for (var t : ticks) {winners.add(t.slot() == null ? "-" : GOAL_A.equals(t.slot()) ? "A" : "B");}
        if (winnersOut != null) {winnersOut.addAll(winners);}
        String seen = String.join("", winners);
        // Tick k reads the node written after step k-1: the higher level must hold the slot.
        for (int k = 2; k <= 15; k++) {
            var node = ticks.get(k - 2).node();
            double a = node.get(DriveAxis.AFFILIATION.name()), b = node.get(DriveAxis.COMPETENCE.name());
            if (a == b) {continue;}
            String higher = a > b ? "A" : "B";
            if (!higher.equals(winners.get(k - 1))) {
                return "tick " + k + ": level A " + a + " B " + b + " but the slot went to " + winners.get(k - 1) + " (winners " + seen + "; profile A "
                       + ticks.get(k - 1).affiliation() + " B " + ticks.get(k - 1).competence() + ")";
            }
        }
        int flip = -1;
        for (int k = 3; k <= 13; k++) {
            if ("A".equals(winners.get(k - 2)) && "B".equals(winners.get(k - 1))) {flip = k; break;}
        }
        if (flip < 0) {return "no flip from A to B before the met event (winners " + seen + ")";}
        for (int k = flip; k <= 13; k++) {
            if (!"B".equals(winners.get(k - 1))) {return "the flip at tick " + flip + " did not stay until the met event (winners " + seen + ")";}
        }
        if (!"A".equals(winners.get(13))) {return "after met-B the slot did not go back to A (winners " + seen + ")";}
        return null;
    }

    @Test
    void m8_deprivationFlipsTheSlot() {
        var v = Verdicts.of("M8", LEVELLED, GRID, (c, g) -> m8(c, g, FlowHost.Path.FACTORY, null));
        var b = Verdicts.of("M8 (builder corner)", LEVELLED, List.of(CORNER), (c, g) -> m8(c, g, FlowHost.Path.BUILDER, null));
        for (Named c : LEVELLED) {
            var w = new ArrayList<String>();
            m8(c, CORNER, FlowHost.Path.FACTORY, w);
            System.out.println("MOTIVE-REPORT|M8 slot winner per tick at the corner|" + c + "|" + String.join("", w));
        }
        System.out.println("MOTIVE-REPORT|M8 the second kind of miss|" + C2B_05 + "|" + m8(C2B_05, new Grid(0.5, FAST, false, MotiveCandidate.Form.SATURATING), FlowHost.Path.FACTORY, null));
        // PREDICTION M8 FAILED: the goal slot follows the order of the two levels, goes from A's goal to B's before
        // the met event and comes back after it
        // / C2a and C3 over C2a: A's goal holds the slot on every tick at all 24 points although B's node is higher
        // (DriveComposer's personality term adds more to AFFILIATION than the node levels differ by).
        // C2b and C3 over C2b: no flip at the 12 slow-rate points; with beta 0.5 also not as predicted at the three
        // fast, residual-off, SATURATING points. Where C2b "holds", both profile values sit at the clamp (1.0) and the
        // order is GoalProposalOrchestrator's tie-break by axis, not the levels.
        var c2aFamily = List.of(C2A.name(), "C3[C2a,+]", "C3[C2a,-]");
        assertThat(v.failed()).isEqualTo(LEVELLED.stream().map(Named::name).toList());
        for (Named c : LEVELLED) {
            if (c2aFamily.contains(c.name())) {
                assertThat(v.misses(c)).hasSize(GRID.size());
            } else if (c.name().contains("C2b(0.2)")) {
                assertThat(v.missedExactlyWhere(c, GRID, g -> g.rate() == SLOW)).as(c.name()).isTrue();
            } else {
                assertThat(v.missedExactlyWhere(c, GRID, g -> g.rate() == SLOW || (!g.residual() && g.form() == MotiveCandidate.Form.SATURATING))).as(c.name()).isTrue();
            }
        }
        assertThat(b.failed()).isEqualTo(c2aFamily);
    }

    // ------------------------------------------------------------------ M12

    /** One agent, eight ticks of the goal script: the profile and proposals per tick. */
    static List<Tick> census(Named c, Grid g, FlowHost.Path path, double descriptorFacet, double strengthFacet, String socialOrient, boolean seated) {
        var h = axisHost(path);
        var d = new MotiveDriver(h, c.at(g), AXIS);
        h.descriptors.put("P", descriptor("P", descriptorFacet, socialOrient));
        if (seated) {d.seat("P", profile(0, strengthFacet, g, BASE));}
        var out = new ArrayList<Tick>();
        for (int k = 1; k <= 8; k++) {out.add(step(d, "P", "note", BOTH));}
        return out;
    }

    static String sameWanting(List<Tick> one, List<Tick> other) {
        for (int k = 0; k < one.size(); k++) {
            if (one.get(k).affiliation() != other.get(k).affiliation()) {
                return "tick " + (k + 1) + ": AFFILIATION profile " + one.get(k).affiliation() + " against " + other.get(k).affiliation();
            }
            if (!one.get(k).proposalsText().equals(other.get(k).proposalsText())) {
                return "tick " + (k + 1) + ": proposals " + one.get(k).proposalsText() + "against " + other.get(k).proposalsText();
            }
        }
        return null;
    }

    @Test
    void m12_theFacetReachesWantingOfAByOneRoad() {
        var off = new ArrayList<Grid>();
        for (Grid g : GRID) {
            if (g.c() == 0.1) {off.add(new Grid(0.0, g.rate(), g.residual(), g.form()));}
        }
        // Strength term off (c = 0): the facet differs, the strength does not.
        var v0 = Verdicts.of("M12 (term off: the facet changes nothing about A)", LISTED, off,
                             (c, g) -> sameWanting(census(c, g, FlowHost.Path.FACTORY, HIGH, HIGH, "collaborative", true),
                                                   census(c, g, FlowHost.Path.FACTORY, LOW, LOW, "collaborative", true)));
        // Strength term on: the descriptor's facet differs, the strength is held: no other road may move A.
        var v1 = Verdicts.of("M12 (term on: no second road)", LISTED, GRID,
                             (c, g) -> sameWanting(census(c, g, FlowHost.Path.FACTORY, HIGH, HIGH, "collaborative", true),
                                                   census(c, g, FlowHost.Path.FACTORY, LOW, HIGH, "collaborative", true)));
        // And the one road does move it: same descriptor, strength from the other facet.
        var v2 = Verdicts.of("M12 (term on: the strength road moves A)", LISTED, GRID,
                             (c, g) -> sameWanting(census(c, g, FlowHost.Path.FACTORY, HIGH, HIGH, "collaborative", true),
                                                   census(c, g, FlowHost.Path.FACTORY, HIGH, LOW, "collaborative", true)) == null
                                     ? "changing the strength changed nothing in the profile or proposals" : null);
        var b = Verdicts.of("M12 (term on: no second road; builder corner)", LISTED, List.of(CORNER),
                            (c, g) -> sameWanting(census(c, g, FlowHost.Path.BUILDER, HIGH, HIGH, "collaborative", true),
                                                  census(c, g, FlowHost.Path.BUILDER, LOW, HIGH, "collaborative", true)));
        assertThat(v0.failed()).isEmpty();
        assertThat(v1.failed()).isEmpty();
        // PREDICTION M12 FAILED (third part, C2b with beta 0.5 and C3 over it): the strength road moves wanting of A
        // / at three grid points (fast rate, LINEAR; c = 0.1 with residual off and on, c = 0.5 with residual on) a
        // different strength changed nothing in the profile or the proposals: the node is at the candidate's clamp for
        // both strengths.
        assertThat(v2.failed()).isEqualTo(List.of(C2B_05.name(), "C3[C2b(0.5),+]", "C3[C2b(0.5),-]"));
        for (String name : v2.failed()) {
            assertThat(v2.misses(name).stream().map(Verdicts.Miss::grid).toList()).as(name).isEqualTo(GRID.stream().filter(
                    g -> g.rate() == FAST && g.form() == MotiveCandidate.Form.LINEAR && (g.c() == 0.1 || (g.c() == 0.5 && g.residual()))).toList());
        }
        assertThat(b.failed()).isEmpty();
    }

    /** Reported, not judged (11.4): the census with A on the affiliation axis: what roads a and b add. */
    @Test
    void m12_secondCensus_reported() {
        for (Named c : List.of(C1, C2A, C2B_02)) {
            var collaborative = census(c, CORNER, FlowHost.Path.FACTORY, 0.5, 0.5, "collaborative", true);
            var independent = census(c, CORNER, FlowHost.Path.FACTORY, 0.5, 0.5, "independent", true);
            for (int k : new int[]{1, 2, 4, 8}) {
                System.out.println(String.format(Locale.ROOT, "MOTIVE-REPORT|second census, road a|%s|tick %d node A %s: AFFILIATION profile collaborative %.4f, independent %.4f, difference %.4f",
                                                 c, k, k == 1 ? "(none yet)" : String.valueOf(collaborative.get(k - 2).node().get("AFFILIATION")),
                                                 collaborative.get(k - 1).affiliation(), independent.get(k - 1).affiliation(),
                                                 collaborative.get(k - 1).affiliation() - independent.get(k - 1).affiliation()));
            }
        }
        var noNodeCollab = census(C0, CORNER, FlowHost.Path.FACTORY, 0.5, 0.5, "collaborative", false);
        var noNodeIndep = census(C0, CORNER, FlowHost.Path.FACTORY, 0.5, 0.5, "independent", false);
        System.out.println(String.format(Locale.ROOT, "MOTIVE-REPORT|second census, roads a+b with no node (C0)|tick 2 AFFILIATION profile collaborative %.4f, independent %.4f; COMPETENCE %.4f; proposals %s",
                                         noNodeCollab.get(1).affiliation(), noNodeIndep.get(1).affiliation(), noNodeCollab.get(1).competence(), noNodeCollab.get(1).proposalsText()));
        // Road c: goal nodes the cold-start seeder wrote in this harness.
        var h = axisHost(FlowHost.Path.FACTORY);
        h.descriptors.put("P", descriptor("P", 0.5));
        new MotiveDriver(h, MotiveCandidate.c0(), AXIS).step("P", STEP, "note", "a bell rang", "mara", Marks.NONE);
        long goals = h.mindMap.search(MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.GOAL)).size();
        System.out.println("MOTIVE-REPORT|second census, road c|goal nodes in the graph after the first tick of an agent with no profile: " + goals);
        assertThat(noNodeCollab).hasSize(8);
    }

    // ------------------------------------------------------------------ M15

    static String m15(Named c, Grid g, FlowHost.Path path) {
        var h = axisHost(path);
        var d = new MotiveDriver(h, c.at(g), AXIS);
        h.descriptors.put("P", descriptor("P", 0.5));
        d.seat("P", profile(0, 0.5, g, BASE));
        var t1 = step(d, "P", "note", BOTH);
        var t2 = step(d, "P", "note", BOTH);
        var rejection = step(d, "P", "cold", Marks.cue(A));
        var nodeBefore = d.nodeLevels("P");
        double profileBefore = h.core.drives().currentDrives("P", TENANT).orElseThrow().drives().get(DriveAxis.AFFILIATION).intensity();
        var strengthBefore = d.state("P").strength.get(A);
        d.boundary();
        boolean strengthMovedAtBoundary = !strengthBefore.equals(d.state("P").strength.get(A));
        boolean levelMovedAtBoundary = !nodeBefore.equals(d.nodeLevels("P"))
                                       || profileBefore != h.core.drives().currentDrives("P", TENANT).orElseThrow().drives().get(DriveAxis.AFFILIATION).intensity();
        boolean strengthMovedOnTick = !rejection.before().strength.equals(rejection.state().strength);
        boolean levelMovedOnTick = rejection.affiliation() != t2.affiliation() || !rejection.node().equals(t2.node());
        if (strengthMovedOnTick && levelMovedOnTick) {return "the rejection tick moved both the level and the strength";}
        if (strengthMovedAtBoundary && levelMovedAtBoundary) {return "the boundary moved both the strength and the level";}
        if (!levelMovedOnTick && !strengthMovedAtBoundary) {return "the rejection moved neither";}
        if (!strengthMovedAtBoundary) {return "the strength did not move at the boundary after the rejection";}
        return t1 == null ? "" : null;
    }

    @Test
    void m15_oneRejectionDoesNotActTwiceInOneTick() {
        assertThat(Verdicts.of("M15", C3, GRID, (c, g) -> m15(c, g, FlowHost.Path.FACTORY)).failed()).isEmpty();
        assertThat(Verdicts.of("M15 (builder corner)", C3, List.of(CORNER), (c, g) -> m15(c, g, FlowHost.Path.BUILDER)).failed()).isEmpty();
    }

    // ------------------------------------------------------------------ M20 and M21 under axis wiring

    /** Twins differing only in the strength of A: the COMPETENCE profile and the B-linked proposal at every tick. */
    static String m20axis(Named c, Grid g, FlowHost.Path path) {
        var h = axisHost(path);
        var d = new MotiveDriver(h, c.at(g), AXIS);
        var p = profile(0, 0.5, g, BASE);
        for (var e : Map.of("T1", LevelRun.P20_LOW, "T2", LevelRun.P20_HIGH).entrySet()) {
            h.descriptors.put(e.getKey(), descriptor(e.getKey(), 0.5));
            d.seat(e.getKey(), p.copy().with(A, e.getValue(), 1.0));
        }
        for (int k = 1; k <= 8; k++) {
            var one = step(d, "T1", "note", BOTH);
            var two = step(d, "T2", "note", BOTH);
            if (one.competence() != two.competence()) {return "tick " + k + ": COMPETENCE profile " + one.competence() + " against " + two.competence();}
            var b1 = one.motiveProposals().stream().filter(x -> GOAL_B.equals(x.goalName())).map(DriveGoalProposal::driveIntensity).toList();
            var b2 = two.motiveProposals().stream().filter(x -> GOAL_B.equals(x.goalName())).map(DriveGoalProposal::driveIntensity).toList();
            if (!b1.equals(b2)) {return "tick " + k + ": B-linked proposal " + b1 + " against " + b2;}
        }
        return null;
    }

    @Test
    void m20_axisWiring_strengthOfADoesNotReachTheCompetenceProfile() {
        assertThat(Verdicts.of("M20 (axis wiring)", LISTED, GRID, (c, g) -> m20axis(c, g, FlowHost.Path.FACTORY)).failed()).isEmpty();
        assertThat(Verdicts.of("M20 (axis wiring; builder corner)", LISTED, List.of(CORNER), (c, g) -> m20axis(c, g, FlowHost.Path.BUILDER)).failed()).isEmpty();
    }

    /** M21 under axis wiring, reported: an agent with a strength for A only still gets a COMPETENCE level. */
    @Test
    void m21_axisWiring_reported() {
        var h = axisHost(FlowHost.Path.FACTORY);
        var d = new MotiveDriver(h, C2A.at(CORNER), AXIS);
        h.descriptors.put("S", descriptor("S", 0.5));
        d.seat("S", new MotiveState().with(A, BASE, 1.0));
        Tick last = null;
        for (int k = 1; k <= 4; k++) {
            last = step(d, "S", "note", BOTH);
            assertThat(last.node()).doesNotContainKey(DriveAxis.COMPETENCE.name());
        }
        System.out.println("MOTIVE-REPORT|M21 axis wiring|no node for B (COMPETENCE), yet COMPETENCE profile " + last.competence() + ", proposals " + last.proposalsText());
    }
}
