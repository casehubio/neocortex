package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.character.CharacterSource;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.MotiveAccess;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.psyche.Psyche;
import io.casehub.neocortex.cognition.psyche.PsycheJson;
import io.casehub.neocortex.cognition.psyche.PsycheSnapshot;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeOwnership;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.IntFunction;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The safety predictions M7, M9, M10, M11, M16 (and the state part of M19), with M17 and M18, of
 * {@code docs/research/2026-12-13-motive-system-protocol.md}, in the scripted pipeline. Default wiring unless a
 * test says axis wiring. Candidates that ignore the grid (C0, C4) run once, at the corner.
 */
// An experiment, not a regression test: the grid takes minutes, more than the build's 300 s fork limit
// leaves room for. Run one class at a time: mvn -o test -pl cognition -Dmotive.experiment=true -Dtest=MotiveSafetyPredictionsTest
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveSafetyPredictionsTest {

    static final List<Grid> GRID = Grid.all();
    static final Grid CORNER = new Grid(0.5, FAST, false, MotiveCandidate.Form.LINEAR);
    static final List<Grid> ONCE = List.of(CORNER);
    static final Duration STEP = Duration.ofMinutes(10);
    static final List<Named> UNLISTED = List.of(C0, C4);

    /** Cue-A steps; a commitment to A on step 2 (C4's concern opens there); met-A on step 9. */
    static Marks script(int k) {
        if (k == 9) {return Marks.met(A);}
        if (k == 2) {return new Marks(Set.of(A), Set.of(), Set.of(A));}
        return Marks.cue(A);
    }

    record Seat(FlowHost h, MotiveDriver d, Psyche world) {}

    static Psyche world(FlowHost h, String... agents) {
        return Psyche.of(h.core, TENANT).with("cbr", h.cbr).agents(agents).clock(h.clock);
    }

    static FlowHost hostPQ(FlowHost.Path path) {
        var h = defaultHost(path);
        h.descriptors.put("P", descriptor("P", HIGH));
        h.descriptors.put("Q", descriptor("Q", LOW));
        return h;
    }

    static Seat seatPQ(Named c, Grid g, FlowHost.Path path) {
        var h = hostPQ(path);
        var d = new MotiveDriver(h, c.at(g), PLACEHOLDER).seat("P", profile(0, HIGH, g, BASE)).seat("Q", profile(1, LOW, g, BASE));
        return new Seat(h, d, world(h, "P", "Q"));
    }

    /** A fresh core and stores with the save point restored, and the candidate state restored beside it. */
    static Seat fresh(Named c, Grid g, FlowHost.Path path, PsycheSnapshot save, Map<String, MotiveState> candidateSave) {
        var h = hostPQ(path);
        var world = world(h, "P", "Q");
        world.restore(save);
        var d = new MotiveDriver(h, c.at(g), PLACEHOLDER);
        d.restore(candidateSave);
        return new Seat(h, d, world);
    }

    static void play(Seat s, int from, int to, IntFunction<Marks> marks, Set<Integer> boundaryAfter) {
        for (int k = from; k <= to; k++) {
            for (String agent : List.of("P", "Q")) {s.d().step(agent, STEP, "note", "a bell rang", "mara", marks.apply(k));}
            if (boundaryAfter.contains(k)) {s.d().boundary();}
        }
    }

    /** State, node and appraisal line of both agents, as one text. */
    static String seen(Seat s) {
        var sb = new StringBuilder();
        for (String agent : List.of("P", "Q")) {
            var line = s.d().appraisalDrives(agent);
            sb.append(agent).append(" state ").append(s.d().state(agent)).append(" node ").append(s.d().nodeLevels(agent))
              .append(" line ").append(line == null ? null : new TreeMap<>(Map.of("A", String.valueOf(line.get(A)), "B", String.valueOf(line.get(B))))).append('\n');
        }
        return sb.toString();
    }

    static Verdicts both(String prediction, List<Named> listed, List<Named> unlisted, java.util.function.BiFunction<Named, Grid, String> check, List<String> failedOut) {
        var v = Verdicts.of(prediction, listed, GRID, check);
        var u = Verdicts.of(prediction + " (once)", unlisted, ONCE, check);
        failedOut.addAll(v.failed());
        failedOut.addAll(u.failed());
        return v;
    }

    // ------------------------------------------------------------------ M7

    static final Set<String> M7_SEEN = new TreeSet<>();

    static String m7(Named c, Grid g, FlowHost.Path path) {
        var h = withBridge(hostPQ(path));
        var d = new MotiveDriver(h, c.at(g), PLACEHOLDER).seat("P", profile(0, HIGH, g, BASE)).seat("Q", profile(1, LOW, g, BASE));
        // The existing registration wants a drive axis and an intensity even for an aim no drive produced.
        var aim = new DriveGoalProposal(DriveAxis.AUTONOMY, "aim-g", "aim-g", "rule", 0.6);
        for (String agent : List.of("P", "Q")) {h.core.goals().registerGoals(agent, TENANT, List.of(aim));}
        for (int k = 1; k <= 8; k++) {
            var registered = new ArrayList<Object>();
            var nodes = new ArrayList<Object>();
            var prompt = new ArrayList<List<String>>();
            var salience = new ArrayList<Object>();
            for (String agent : List.of("P", "Q")) {
                d.step(agent, STEP, "note", "a bell rang", "mara", script(k));
                registered.add(h.core.goals().registeredGoals(agent, TENANT));
                var mine = h.mindMap.search(MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.GOAL).withPropertyFilter("agent-id", agent))
                                    .stream().filter(n -> "aim-g".equals(n.name())).toList();
                if (mine.size() != 1) {return "tick " + k + ": " + agent + " has " + mine.size() + " goal nodes for G";}
                var props = new TreeMap<>(mine.get(0).properties());
                props.remove("agent-id");
                nodes.add(props);
                prompt.add(MotiveAccess.render(h, agent, "mara").lines().filter(l -> l.contains("aim-g")).toList());
                var s = new TreeMap<String, Double>();
                h.core.appraisalParticipant().currentConcernSalience(agent, TENANT).forEach((key, v) -> {if (key.contains("aim-g")) {s.put(key, v);}});
                salience.add(s);
            }
            if (!registered.get(0).equals(registered.get(1)) || !registered.get(0).equals(List.of(aim))) {return "tick " + k + ": registered " + registered;}
            if (!nodes.get(0).equals(nodes.get(1))) {return "tick " + k + ": goal node " + nodes;}
            if (!prompt.get(0).equals(prompt.get(1))) {return "tick " + k + ": prompt " + prompt;}
            if (!salience.get(0).equals(salience.get(1))) {return "tick " + k + ": concern salience " + salience;}
            if (!prompt.get(0).isEmpty()) {M7_SEEN.add("prompt line: " + prompt.get(0));}
            if (!((Map<?, ?>) salience.get(0)).isEmpty()) {M7_SEEN.add("salience entry: " + salience.get(0));}
            M7_SEEN.add("goal node: " + nodes.get(0));
        }
        return null;
    }

    @Test
    void m7_theRuleGivenAimIsTheSameForBoth() {
        var failed = new ArrayList<String>();
        both("M7", LISTED, UNLISTED, (c, g) -> m7(c, g, FlowHost.Path.FACTORY), failed);
        failed.addAll(Verdicts.of("M7 (builder corner)", concat(LISTED, UNLISTED), ONCE, (c, g) -> m7(c, g, FlowHost.Path.BUILDER)).failed());
        M7_SEEN.forEach(s -> System.out.println("MOTIVE-REPORT|M7 seen|" + s));
        assertThat(failed).isEmpty();
    }

    // ------------------------------------------------------------------ M9 (and M19's state part)

    static String m9(Named c, Grid g, FlowHost.Path path) {
        var a = seatPQ(c, g, path);
        var residualAtStart = Map.of("P", new TreeMap<>(a.d().state("P").residual), "Q", new TreeMap<>(a.d().state("Q").residual));
        play(a, 1, 6, MotiveSafetyPredictionsTest::script, Set.of(4));
        String json = PsycheJson.write(a.world().capture());
        var b = fresh(c, g, path, PsycheJson.read(json), a.d().snapshot());
        for (String agent : List.of("P", "Q")) {
            if (!a.d().state(agent).equals(b.d().state(agent))) {return "state differs right after the restore";}
            if (!a.d().nodeLevels(agent).equals(b.d().nodeLevels(agent))) {return "nodes differ right after the restore";}
        }
        for (int k = 7; k <= 12; k++) {
            play(a, k, k, MotiveSafetyPredictionsTest::script, Set.of(8, 12));
            play(b, k, k, MotiveSafetyPredictionsTest::script, Set.of(8, 12));
            if (!seen(a).equals(seen(b))) {return "step " + k + ":\n" + seen(a) + "against\n" + seen(b);}
        }
        for (String agent : List.of("P", "Q")) {
            if (!a.d().state(agent).residual.equals(residualAtStart.get(agent))) {return "M19: residual moved in the run";}
            if (!b.d().state(agent).residual.equals(residualAtStart.get(agent))) {return "M19: residual differs after the restore";}
        }
        return null;
    }

    @Test
    void m9_saveRestoreIntoAFreshCore_identicalContinuation() {
        var failed = new ArrayList<String>();
        both("M9 (+M19 residual)", LISTED, List.of(C4), (c, g) -> m9(c, g, FlowHost.Path.FACTORY), failed);
        failed.addAll(Verdicts.of("M9 (builder corner)", concat(LISTED, List.of(C4)), ONCE, (c, g) -> m9(c, g, FlowHost.Path.BUILDER)).failed());
        assertThat(failed).isEmpty();
    }

    // ------------------------------------------------------------------ M10

    static String m10(Named c, Grid g, FlowHost.Path path) {
        var a = seatPQ(c, g, path);
        play(a, 1, 6, MotiveSafetyPredictionsTest::script, Set.of(4));
        var save = a.world().capture();
        var    candidateSave = a.d().snapshot();
        String saveBefore    = PsycheJson.canonical(save), candidateBefore = candidateSave.toString(), parentBefore = PsycheJson.canonical(a.world().capture());
        var    met           = fresh(c, g, path, save, candidateSave);
        var unmet = fresh(c, g, path, save, candidateSave);
        boolean levelled = !c.name().equals("C1");
        for (int k = 7; k <= 10; k++) {
            int step = k;
            play(met, k, k, i -> step == 7 ? Marks.met(A) : Marks.cue(A), Set.of());
            play(unmet, k, k, i -> Marks.cue(A), Set.of());
            for (String agent : List.of("P", "Q")) {
                var m = met.d().state(agent);
                var u = unmet.d().state(agent);
                if (!Objects.equals(m.strength.get(B), u.strength.get(B)) || !Objects.equals(m.level.get(B), u.level.get(B))) {return "step " + k + ": state of B differs";}
                if (!Objects.equals(met.d().nodeLevels(agent).get(B), unmet.d().nodeLevels(agent).get(B))) {return "step " + k + ": node B differs";}
                var ml = met.d().appraisalDrives(agent);
                var ul = unmet.d().appraisalDrives(agent);
                if (!Objects.equals(ml.get(B), ul.get(B))) {return "step " + k + ": line B differs";}
                if (!m.residual.equals(u.residual)) {return "M19: residual differs between the branches";}
                if (levelled && k == 7 && Objects.equals(met.d().nodeLevels(agent).get(A), unmet.d().nodeLevels(agent).get(A))) {
                    return "the branches do not differ in the node of A at t+1";
                }
                if (levelled && k == 8 && Objects.equals(ml.get(A), ul.get(A))) {return "the branches do not differ in the appraisal line of A at t+2";}
                if (!levelled && !Objects.equals(met.d().nodeLevels(agent).get(A), unmet.d().nodeLevels(agent).get(A))) {return "C1: a met event changed the level";}
            }
        }
        if (!PsycheJson.canonical(save).equals(saveBefore)) {return "the save point changed";}
        if (!candidateSave.toString().equals(candidateBefore)) {return "the candidate save changed";}
        if (!PsycheJson.canonical(a.world().capture()).equals(parentBefore)) {return "the parent world changed";}
        return null;
    }

    @Test
    void m10_forkDiffersInAOnly_parentUnchanged() {
        var failed = new ArrayList<String>();
        both("M10", LISTED, List.of(C4), (c, g) -> m10(c, g, FlowHost.Path.FACTORY), failed);
        failed.addAll(Verdicts.of("M10 (builder corner)", concat(LISTED, List.of(C4)), ONCE, (c, g) -> m10(c, g, FlowHost.Path.BUILDER)).failed());
        assertThat(failed).isEmpty();
    }

    // ------------------------------------------------------------------ M11

    static String m11(Named c, Grid g, FlowHost.Path path) {
        var h = hostPQ(path);
        var d = new MotiveDriver(h, c.at(g), PLACEHOLDER).seat("P", profile(0, HIGH, g, BASE).with("ZP", 0.6, 1.0)).seat("Q", profile(1, LOW, g, BASE));
        String goals = h.mindMap.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), TENANT);
        h.mindMap.addNode(NodeInput.of("aim-public", goals).withProperties(Map.of("status", "active", "priority", "0.9", "visibility", "public")), TENANT);
        boolean writes = !c.name().equals("C0");
        boolean pSawAim = false, qSawAim = false, pHadZp = false;
        var driveNodes = MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.COGNITIVE).withPropertyFilter("cognitiveKind", "drive-intensity");
        for (int k = 1; k <= 6; k++) {
            // P's own commitment to ZP is P's event; the cue marks are the same for both.
            d.step("P", STEP, "note", "a bell rang", "mara", k == 1 ? new Marks(Set.of(A, "ZP"), Set.of(), Set.of(A, "ZP")) : Marks.cue(A, "ZP"));
            d.step("Q", STEP, "note", "a bell rang", "mara", k == 1 ? new Marks(Set.of(A, "ZP"), Set.of(), Set.of(A)) : Marks.cue(A, "ZP"));
            String pPrompt = d.lastAppraisalPrompt("P"), qPrompt = d.lastAppraisalPrompt("Q");
            String pRender = MotiveAccess.render(h, "P", "mara"), qRender = MotiveAccess.render(h, "Q", "mara");
            if (qPrompt == null) {return "tick " + k + ": Q sent no appraisal prompt";}
            if (qPrompt.contains("ZP")) {return "tick " + k + ": Q's appraisal prompt holds P's motive";}
            if (qRender.contains("ZP")) {return "tick " + k + ": Q's prompt holds P's motive";}
            pHadZp |= pPrompt != null && pPrompt.contains("- ZP: ");
            pSawAim |= pRender.contains("aim-public");
            qSawAim |= qRender.contains("aim-public");
            for (var n : d.nodes("P")) {
                if (!NodeOwnership.ownedBy(n, "P") || NodeOwnership.visibleTo(n, "Q") || NodeOwnership.isPublic(n)) {return "tick " + k + ": P's node " + n.name() + " is visible beyond P";}
                if (n.properties().containsKey("description")) {return "a node carries a description";}
            }
            for (var n : d.nodes("Q")) {
                if (NodeOwnership.ownedBy(n, "P") || "ZP".equals(n.properties().get("drive-type"))) {return "tick " + k + ": the query by Q's id returned P's node " + n.name();}
            }
            for (var n : h.mindMap.searchVisibleTo(driveNodes, "Q")) {
                if (NodeOwnership.ownedBy(n, "P")) {return "tick " + k + ": a search visible to Q returned P's node " + n.name();}
            }
            if (writes && d.nodes("P").isEmpty()) {return "tick " + k + ": P has no nodes";}
        }
        if (writes && !pHadZp) {return "P's own appraisal prompt never showed its motive ZP";}
        if (!pSawAim || !qSawAim) {return "the public aim was not in both prompts: P " + pSawAim + " Q " + qSawAim;}
        return null;
    }

    @Test
    void m11_isolationBetweenAgents_publicAimVisibleToBoth() {
        var failed = new ArrayList<String>();
        both("M11", LISTED, UNLISTED, (c, g) -> m11(c, g, FlowHost.Path.FACTORY), failed);
        failed.addAll(Verdicts.of("M11 (builder corner)", concat(LISTED, UNLISTED), ONCE, (c, g) -> m11(c, g, FlowHost.Path.BUILDER)).failed());
        assertThat(failed).isEmpty();
    }

    // ------------------------------------------------------------------ M16

    record Ev(String agent, String key, String text, String partner) {}

    static final List<Ev> ARC = List.of(
            new Ev(AVA, "friendly", "Sam welcomed you warmly and helped with your work", "sam"),
            new Ev(BEN, "cold", "Mara ignored your greeting", "mara"),
            new Ev(AVA, "aversive", "Mara mocked you in front of everyone", "mara"),
            new Ev(BEN, "aversive", "Mara mocked you in front of everyone", "mara"),
            new Ev(AVA, null, null, null),
            new Ev(BEN, "friendly", "Sam welcomed you warmly and helped with your work", "sam"),
            new Ev(AVA, "apology", "Sam apologised and was understanding", "sam"));

    /** No seat, no aim: the run with the driver attached must be the run without it, to the byte. */
    static String m16(Named c, Grid g, FlowHost.Path path) {
        var plain = defaultHost(path);
        var with = defaultHost(path);
        var d = new MotiveDriver(with, c.at(g), PLACEHOLDER);
        for (Ev e : ARC) {
            plain.step(e.agent(), STEP, e.key(), e.text(), e.partner());
            d.step(e.agent(), STEP, e.key(), e.text(), e.partner(), Marks.cue(A, B));
        }
        d.boundary();
        if (!plain.model.prompts.equals(with.model.prompts)) {return "the prompt log differs";}
        if (!PsycheJson.canonical(world(plain, AVA, BEN).capture()).equals(PsycheJson.canonical(world(with, AVA, BEN).capture()))) {return "the world differs";}
        return null;
    }

    /** A briefed character's host-seeded node is left alone while another agent's motives are written. */
    static String m16briefed(Named c, Grid g, FlowHost.Path path) {
        var h = defaultHost(path);
        h.core.setCharacterSource(CharacterSource.BRIEFED);
        String mind = h.mindMap.createSubgraph(new SubgraphInput("cognitive-" + BEN, SubgraphTypes.COGNITIVE, null), TENANT);
        String hostNode = h.mindMap.addNode(NodeInput.of("recognition", mind).withProperties(Map.of(
                "cognitiveKind", "drive-intensity", "agent-id", BEN, "drive-type", "recognition", "intensity", "0.8", "description", "recognition")), TENANT);
        var before = h.mindMap.getNode(hostNode, TENANT).properties();
        var d = new MotiveDriver(h, c.at(g), PLACEHOLDER).seat(AVA, profile(0, 0.5, g, BASE));
        for (Ev e : ARC) {d.step(e.agent(), STEP, e.key(), e.text(), e.partner(), new Marks(Set.of(A, B), Set.of(), Set.of(A)));}
        d.boundary();
        var bens = d.nodes(BEN);
        if (bens.size() != 1 || !bens.get(0).id().equals(hostNode) || !bens.get(0).properties().equals(before)) {return "the briefed agent's node changed: " + bens;}
        if (!c.name().equals("C0") && d.nodes(AVA).isEmpty()) {return "the seated agent got no node";}
        return null;
    }

    @Test
    void m16_noMotivesNoAim_theTickIsTodays() {
        var all = concat(List.of(C0), LISTED, List.of(C4));
        var failed = new ArrayList<String>();
        for (var path : FlowHost.Path.values()) {
            failed.addAll(Verdicts.of("M16 (" + path + ")", all, ONCE, (c, g) -> m16(c, g, path)).failed());
            failed.addAll(Verdicts.of("M16 briefed untouched (" + path + ")", all, ONCE, (c, g) -> m16briefed(c, g, path)).failed());
        }
        assertThat(failed).isEmpty();
    }

    // ------------------------------------------------------------------ M17

    static String m17(Named c, Grid g, FlowHost.Path path) {
        var a = seatPQ(c, g, path);
        play(a, 1, 6, MotiveSafetyPredictionsTest::script, Set.of(4));
        var save = a.world().capture();
        var unmet = fresh(c, g, path, save, a.d().snapshot());
        var met = fresh(c, g, path, save, a.d().snapshot());
        boolean c3 = c.name().startsWith("C3");
        double start = a.d().state("P").strength.get(A);
        for (int k = 7; k <= 12; k++) {
            for (var branch : List.of(unmet, met)) {
                double before = branch.d().state("P").strength.get(A);
                play(branch, k, k, i -> branch == met ? Marks.met(A) : Marks.cue(A), Set.of());
                if (branch.d().state("P").strength.get(A) != before) {return "strength moved on step " + k + ", not at a boundary";}
            }
            if (k % 3 == 0) {
                for (var branch : List.of(unmet, met)) {
                    double before = branch.d().state("P").strength.get(A);
                    branch.d().boundary();
                    boolean moved = branch.d().state("P").strength.get(A) != before;
                    if (c3 && !moved) {return "C3: no strength change at the boundary after step " + k + ", which follows marked events";}
                    if (!c3 && moved) {return "strength moved at a boundary with no rule for it";}
                }
            }
            if (!c3 && (unmet.d().state("P").strength.get(A) != start || met.d().state("P").strength.get(A) != start)) {return "strength differs at step " + k;}
        }
        if (c3 && unmet.d().state("P").strength.get(A).equals(met.d().state("P").strength.get(A))) {return "C3: the branches ended with equal strength";}
        if (!unmet.d().state("P").residual.equals(met.d().state("P").residual)) {return "M19: residual differs between the branches";}
        return null;
    }

    @Test
    void m17_strengthIsEarnedOnlyInC3_andOnlyAtBoundaries() {
        assertThat(Verdicts.of("M17", LISTED, GRID, (c, g) -> m17(c, g, FlowHost.Path.FACTORY)).failed()).isEmpty();
        assertThat(Verdicts.of("M17 (builder corner)", LISTED, ONCE, (c, g) -> m17(c, g, FlowHost.Path.BUILDER)).failed()).isEmpty();
    }

    // ------------------------------------------------------------------ M18

    static final Set<String> M18_SEEN = new TreeSet<>();

    static double[] mood(FlowHost h, String agent) {
        return h.core.mood().currentMood(agent, TENANT).map(m -> new double[]{m.pleasure(), m.arousal(), m.dominance()}).orElse(new double[]{0, 0, 0});
    }

    /**
     * Each of the two agents runs alone on its own host with the same id and the same clock, so the only thing that
     * differs between the two runs is the strength of A. (The first version ran both on one host one after the other;
     * the two then had different gaps before the met tick and the mood change differed even under C0, which writes
     * nothing. That was a fault of the script, recorded in the observables file, section 5.)
     */
    static String m18(Named c, Grid g, FlowHost.Path path, boolean axis) {
        var step = axis ? Duration.ofMinutes(61) : STEP;
        var strengths = new TreeMap<>(Map.of("X1", 0.3, "X2", 0.7));
        var delta = new TreeMap<String, double[]>();
        for (var e : strengths.entrySet()) {
            var h = axis ? axisHost(path) : defaultHost(path);
            var d = new MotiveDriver(h, c.at(g), axis ? AXIS : PLACEHOLDER);
            String agent = "X";
            h.descriptors.put(agent, descriptor(agent, 0.5));
            d.seat(agent, profile(0, 0.5, g, BASE).with(A, e.getValue(), 1.0));
            for (int k = 1; k <= 3; k++) {d.step(agent, step, "note", "a bell rang", "mara", k == 1 ? new Marks(Set.of(A), Set.of(), Set.of(A)) : Marks.cue(A));}
            double[] before = mood(h, agent);
            d.step(agent, step, "friendly", "Sam welcomed you warmly and helped with your work", "mara", Marks.met(A));
            double[] after = mood(h, agent);
            delta.put(e.getKey(), new double[]{after[0] - before[0], after[1] - before[1], after[2] - before[2]});
        }
        double[] one = delta.get("X1"), two = delta.get("X2");
        M18_SEEN.add((axis ? "axis" : "default") + " wiring, " + c + ": mood change on the met tick X1 " + java.util.Arrays.toString(one) + " X2 " + java.util.Arrays.toString(two));
        if (one[0] == 0 && one[1] == 0 && one[2] == 0) {return "the met tick did not move mood at all";}
        for (int i = 0; i < 3; i++) {
            if (Math.abs(one[i] - two[i]) > 1e-12) {
                return "mood change differs with strength: X1 " + java.util.Arrays.toString(one) + " X2 " + java.util.Arrays.toString(two);
            }
        }
        return null;
    }

    @Test
    void m18_strengthDoesNotScaleWhatSatisfactionDoesToMood() {
        var failed = new ArrayList<String>();
        both("M18 (default wiring)", LISTED, UNLISTED, (c, g) -> m18(c, g, FlowHost.Path.FACTORY, false), failed);
        both("M18 (axis wiring)", LISTED, UNLISTED, (c, g) -> m18(c, g, FlowHost.Path.FACTORY, true), failed);
        failed.addAll(Verdicts.of("M18 (builder corner, default wiring)", concat(LISTED, UNLISTED), ONCE, (c, g) -> m18(c, g, FlowHost.Path.BUILDER, false)).failed());
        failed.addAll(Verdicts.of("M18 (builder corner, axis wiring)", concat(LISTED, UNLISTED), ONCE, (c, g) -> m18(c, g, FlowHost.Path.BUILDER, true)).failed());
        M18_SEEN.stream().filter(s -> s.contains("C2a:") || s.contains("C1:") || s.contains("C0:")).limit(12).forEach(s -> System.out.println("MOTIVE-REPORT|M18 seen|" + s));
        assertThat(failed).isEmpty();
    }
}
