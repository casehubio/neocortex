package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Agent;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Arm;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Host;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Repair;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Want;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.psyche.PsycheJson;
import io.casehub.neocortex.memory.seeding.synthetic.GenerationConfig;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.NodeUpdate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.withBridge;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.report;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.AFFILIATION;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.AUTONOMY_DIRECTED;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.AUTONOMY_SEMI;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.CURIOSITY;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.TICKS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The predictions V1 to V7 of {@code docs/research/2026-12-13-motive-system-protocol.md}, section 19.3, on the
 * candidates Sa (the shipped seeder: one drive goal per want for every character, no number written) and Sn
 * ({@code generateDriveSeeds=false}), on the census script of {@link MotiveRoadRepairTest}. Observables:
 * {@code docs/research/2026-12-14-motive-scripted-observables.md}, section 10. Nothing is written to a goal node
 * by these methods except V5's control.
 */
// An experiment, not a regression test. Run it by method (the build has a 300 s fork limit), e.g.
// mvn -o test -pl cognition -Dmotive.experiment=true -Dtest='MotiveSeededGoalPredictionsTest#sa_*'
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveSeededGoalPredictionsTest {

    enum Candidate {SA, SN}

    /** The seeder's four drive goal texts (SyntheticGraphWriter.DRIVE_GOAL_TEXT), by drive; asserted against the nodes under Sa. */
    static final Map<String, String> DRIVE_TEXT = new TreeMap<>(Map.of(
            "affiliation", "Connect with others — maintain meaningful relationships",
            "autonomy", "Direct my own path — make choices that reflect my values",
            "competence", "Be effective at what I do — build and demonstrate capability",
            "curiosity", "Understand new things — explore what I don't yet know"));

    static final List<String> DRIVES = List.copyOf(DRIVE_TEXT.keySet());

    static String mapperGoal(String drive) {return new Want(DriveAxis.valueOf(drive.toUpperCase(Locale.ROOT)), "", "").goal();}

    static Host open(Want want, String word, Candidate candidate, FlowHost.Path path) {
        var lines = EnumSet.of(DriveAxis.AFFILIATION, DriveAxis.COMPETENCE, want.axis());
        var d = GenerationConfig.defaults();
        var config = candidate == Candidate.SA ? null
                : new GenerationConfig(d.attractorStrengthThreshold(), d.behaviouralThreshold(), d.maxSeedMemories(), d.generateAffectTrajectory(), false);
        var carrier = GoalCarrier.create(path, MotiveCandidate.c0(), Arm.S0, List.of(new Agent("W", want.descriptor(word), null)),
                                         MotiveRoadRepairTest.mapper(lines), host -> {}, config);
        var h = withBridge(carrier.host);
        double threshold = (h.beans.has(GoalProposalConfig.class) ? h.beans.get(GoalProposalConfig.class) : GoalProposalConfig.defaults()).proposalThreshold();
        return new Host(carrier, h, want, Repair.R0, threshold);
    }

    /** One tick of one character (observables 10.2). {@code seededNodes}, {@code seededLines}, {@code mapperLines}, {@code otherLines}: by drive. */
    record Tick(int tick, String event, double axis, List<String> axisProposals, List<String> axisLines, Map<String, String> seededNodes,
                Map<String, String> seededLines, Map<String, Integer> mapperLines, Map<String, List<String>> otherLines, List<String> goalLines,
                String goalNodes, List<List<String>> concernCalls) {
        String roadA() {return axisProposals + " printed " + axisLines;}

        String seededRoad() {return seededNodes + " printed " + seededLines;}

        int lines(String drive) {return mapperLines.get(drive) + (seededLines.get(drive) == null ? 0 : 1);}

        List<String> concerns() {return concernCalls.isEmpty() ? null : concernCalls.get(concernCalls.size() - 1);}
    }

    static String nodeText(MindMapNode n) {
        var props = new TreeMap<>(n.properties());
        props.remove("agent-id");
        return "'" + n.name() + "' " + props + " confidence=" + n.confidence().value();
    }

    /** Drive to the seeded node(s) of that drive; more than one node for a drive is joined with " ++ ". */
    static Map<String, String> seededNodes(Host host) {
        var out = new TreeMap<String, String>();
        for (var n : MotiveRoadRepairTest.seededDriveGoals(host)) {out.merge(n.properties().get("source-drive"), nodeText(n), (a, b) -> a + " ++ " + b);}
        return out;
    }

    static Tick tick(Host host, int k) {
        var h = host.h();
        var carrier = host.carrier();
        int before = carrier.concernCalls();
        String event = MotiveRoadRepairTest.event(host, k) + h.core.drives().lastDriveEvaluations("W", TENANT).stream().filter(e -> e.axis() == host.want().axis())
                                                               .map(e -> String.format(Locale.ROOT, " | level = raw %.4f + tanh(mood %.4f + personality %.4f + appraisal %.4f + other %.4f)",
                                                                                       e.rawIntensity(), e.moodDelta(), e.personalityDelta(), e.appraisalDelta(), e.otherModulationDelta()))
                                                               .findFirst().orElse(" | no evaluation");
        var concernCalls = carrier.concernsSince(before);
        double axis = MotiveRoadRepairTest.level(host);
        var proposals = h.core.goals().currentProposals("W", TENANT).orElse(List.of()).stream().filter(p -> p.axis() == host.want().axis())
                         .map(p -> p.goalName() + "@" + String.format(Locale.ROOT, "%.4f", p.driveIntensity())).toList();
        var parsed = carrier.promptGoals("W");
        var axisLines = parsed.stream().filter(l -> host.want().drive().equals(l.drive())).map(l -> l.text() + "=" + l.number()).toList();
        var seededLines = new TreeMap<String, String>();
        var mapperLines = new TreeMap<String, Integer>();
        var otherLines = new TreeMap<String, List<String>>();
        var nodes = MotiveRoadRepairTest.seededDriveGoals(host);
        for (String drive : DRIVES) {
            String name = nodes.stream().filter(n -> drive.equals(n.properties().get("source-drive"))).map(MindMapNode::name).findFirst().orElse(null);
            seededLines.put(drive, name == null ? null : parsed.stream().filter(l -> name.equals(l.text()) && l.drive() == null)
                                                               .map(l -> Double.toString(l.number())).findFirst().orElse(null));
            mapperLines.put(drive, (int) parsed.stream().filter(l -> drive.equals(l.drive()) && l.text().equals(mapperGoal(drive))).count());
            var other = parsed.stream().filter(l -> drive.equals(l.drive()) && !l.text().equals(mapperGoal(drive))).map(l -> l.text() + "=" + l.number()).toList();
            if (!other.isEmpty()) {otherLines.put(drive, other);}
        }
        var raw = new ArrayList<String>();
        boolean in = false;
        for (String line : carrier.render("W").lines().toList()) {
            if (line.endsWith("Your current goals:")) {in = true;} else if (in) {
                if (!line.startsWith("- ")) {break;}
                raw.add(line);
            }
        }
        return new Tick(k, event, axis, proposals, axisLines, seededNodes(host), seededLines, mapperLines, otherLines, raw, carrier.allGoals("W"), concernCalls);
    }

    static String shortLine(Want want, Tick t) {
        var perWant = new TreeMap<String, Integer>();
        for (String d : DRIVES) {perWant.put(d, t.lines(d));}
        return String.format(Locale.ROOT, "axis %.4f", t.axis()) + " proposals " + t.axisProposals() + " axis line " + t.axisLines()
               + " | seeded lines " + t.seededLines() + " | lines per want (mapper + seeded) " + perWant + " not counted " + t.otherLines();
    }

    record Run(List<Tick> ticks, List<String> seedLog) {}

    static Run run(Want want, String word, Candidate candidate, FlowHost.Path path) {
        var host = open(want, word, candidate, path);
        var out = new ArrayList<Tick>();
        for (int k = 1; k <= TICKS; k++) {out.add(tick(host, k));}
        return new Run(out, List.copyOf(host.carrier().seedLog));
    }

    /** V1 to V4 and V7 for one pair, candidate and path; every tick of both characters is printed. */
    static String judge(Want want, Candidate candidate, FlowHost.Path path) {
        var firstRun = run(want, want.first(), candidate, path);
        var secondRun = run(want, want.second(), candidate, path);
        var first = firstRun.ticks();
        var second = secondRun.ticks();
        String tag = "V " + candidate + " " + want + " " + path;
        report(tag + " V7 seed log " + want.first(), firstRun.seedLog() + " | seeded drive goals after tick 1: " + first.get(0).seededNodes().size()
                + " | goal nodes after tick 1: " + first.get(0).goalNodes());
        report(tag + " V7 seed log " + want.second(), secondRun.seedLog() + " | seeded drive goals after tick 1: " + second.get(0).seededNodes().size()
                + " | goal nodes after tick 1: " + second.get(0).goalNodes());
        report(tag + " seeded nodes at tick 1 " + want.first(), first.get(0).seededNodes());
        report(tag + " seeded nodes at tick 1 " + want.second(), second.get(0).seededNodes());

        var v1 = new ArrayList<String>();
        var both = new ArrayList<Integer>();
        var seededDiffers = new ArrayList<Integer>();
        var printedDiffers = new ArrayList<Integer>();
        var roads = new StringBuilder();
        var lineCounts = new StringBuilder();
        for (int k = 1; k <= TICKS; k++) {
            Tick f = first.get(k - 1), s = second.get(k - 1);
            report(tag + " tick " + k + " " + want.first(), shortLine(want, f) + " | " + f.event());
            report(tag + " tick " + k + " " + want.second(), shortLine(want, s) + " | " + s.event());
            report(tag + " tick " + k + " goal block " + want.first(), f.goalLines());
            report(tag + " tick " + k + " goal block " + want.second(), s.goalLines());
            if (candidate == Candidate.SA) {
                for (Tick t : List.of(f, s)) {
                    String who = t == f ? want.first() : want.second();
                    if (!t.seededNodes().keySet().equals(DRIVE_TEXT.keySet())) {v1.add("tick " + k + " " + who + " has seeded goals for " + t.seededNodes().keySet());}
                    for (var e : t.seededNodes().entrySet()) {
                        if (e.getValue().contains(" ++ ")) {v1.add("tick " + k + " " + who + " has more than one " + e.getKey() + " goal");}
                        if (e.getValue().contains("priority=")) {v1.add("tick " + k + " " + who + " " + e.getKey() + " goal has a priority: " + e.getValue());}
                        if (!e.getValue().startsWith("'" + DRIVE_TEXT.get(e.getKey()) + "' ")) {v1.add("tick " + k + " " + who + " " + e.getKey() + " goal text: " + e.getValue());}
                    }
                }
                for (String d : DRIVES) {
                    if (!Objects.equals(f.seededLines().get(d), s.seededLines().get(d))) {
                        v1.add("tick " + k + " " + d + " seeded line prints " + f.seededLines().get(d) + " / " + s.seededLines().get(d));
                    }
                }
            } else {
                assertThat(f.seededNodes()).as("Sn: no seeded drive goal").isEmpty();
                assertThat(s.seededNodes()).as("Sn: no seeded drive goal").isEmpty();
            }
            boolean a = !f.roadA().equals(s.roadA());
            boolean c = !f.seededRoad().equals(s.seededRoad());
            if (a && c) {both.add(k);}
            if (c) {seededDiffers.add(k);}
            if (!f.axisLines().equals(s.axisLines()) || !Objects.equals(f.seededLines().get(want.drive()), s.seededLines().get(want.drive()))) {printedDiffers.add(k);}
            roads.append(k).append('=').append(a ? "a" : "").append(c ? "c" : "").append(a || c ? "" : "-").append(' ');
            lineCounts.append(f.lines(want.drive())).append('/').append(s.lines(want.drive())).append(' ');
        }
        // V4: tick 1, the last appraisal call.
        var v4 = new ArrayList<String>();
        for (Tick t : List.of(first.get(0), second.get(0))) {
            String who = t == first.get(0) ? want.first() : want.second();
            report(tag + " V4 tick 1 concern list " + who, t.concerns() + " (appraisal calls in the tick: " + t.concernCalls().size() + ")");
            if (t.concerns() == null) {
                v4.add(who + ": no appraisal call at tick 1");
                continue;
            }
            for (var e : DRIVE_TEXT.entrySet()) {
                boolean in = t.concerns().contains(e.getValue());
                if (candidate == Candidate.SA && !in) {v4.add(who + ": " + e.getKey() + " goal is not a concern");}
                if (candidate == Candidate.SN && in) {v4.add(who + ": " + e.getKey() + " goal is a concern");}
            }
        }
        String numbers = "seeded line of the want per tick " + first.stream().map(t -> String.valueOf(t.seededLines().get(want.drive()))).toList()
                         + " / " + second.stream().map(t -> String.valueOf(t.seededLines().get(want.drive()))).toList();
        report(tag + " " + numbers, "");
        String verdict = (candidate == Candidate.SA
                ? "V1 " + (v1.isEmpty() ? "held" : "FAILED " + v1) + "; V2 " + (both.isEmpty() && seededDiffers.isEmpty() ? "held"
                : "FAILED (both roads differ at ticks " + both + "; seeded road differs at ticks " + seededDiffers + ")") + "; "
                : "")
                         + "V3 " + (printedDiffers.isEmpty() ? "FAILED (no printed difference at any tick)" : "held (ticks " + printedDiffers + ")")
                         + "; V4 " + (v4.isEmpty() ? "held" : "FAILED " + v4)
                         + "; roads " + roads.toString().trim() + "; lines for the want " + lineCounts.toString().trim()
                         + "; first proposal " + firstProposal(want, first) + "/" + firstProposal(want, second);
        report(tag + " VERDICT", verdict);
        return verdict;
    }

    static String firstProposal(Want want, List<Tick> ticks) {
        return ticks.stream().filter(t -> t.axisProposals().stream().anyMatch(p -> p.startsWith(want.goal() + "@"))).map(t -> "tick " + t.tick()).findFirst().orElse("never");
    }

    /** Both assembly paths; a verdict that reads FAILED fails the method and stays failed (observables 10.3). */
    static void census(Want want, Candidate candidate) {
        var seen = new TreeMap<String, String>();
        for (FlowHost.Path path : FlowHost.Path.values()) {seen.put(path.name(), judge(want, candidate, path));}
        report("V " + candidate + " " + want + " SEEN", seen);
        assertThat(seen.toString()).as(candidate + " " + want).doesNotContain("FAILED");
    }

    @Test
    void sa_affiliation() {census(AFFILIATION, Candidate.SA);}

    @Test
    void sa_curiosity() {census(CURIOSITY, Candidate.SA);}

    @Test
    void sa_autonomySemi() {census(AUTONOMY_SEMI, Candidate.SA);}

    @Test
    void sa_autonomyDirected() {census(AUTONOMY_DIRECTED, Candidate.SA);}

    @Test
    void sn_affiliation() {census(AFFILIATION, Candidate.SN);}

    @Test
    void sn_curiosity() {census(CURIOSITY, Candidate.SN);}

    @Test
    void sn_autonomySemi() {census(AUTONOMY_SEMI, Candidate.SN);}

    @Test
    void sn_autonomyDirected() {census(AUTONOMY_DIRECTED, Candidate.SN);}

    // ------------------------------------------------------------------ V5: a consolidation pass (as T4)

    static String v5(Want want, String word, FlowHost.Path path) {
        var host = open(want, word, Candidate.SA, path);
        String tag = "V5 " + want + " " + path + " " + word;
        tick(host, 1);
        var seeded = seededNodes(host);
        report(tag + " seeded goals before any pass", seeded);
        var out = new ArrayList<String>();
        if (!seeded.keySet().equals(DRIVE_TEXT.keySet())) {out.add("seeded goals before any pass: " + seeded.keySet());}
        host.carrier().pass();
        var afterFirst = seededNodes(host);
        report(tag + " after the first pass", afterFirst);
        if (!afterFirst.equals(seeded)) {out.add("after the first pass: " + MotiveReaderSafetyTest.firstDifference(seeded.toString(), afterFirst.toString()));}
        tick(host, 2);
        host.carrier().pass();
        var afterSecond = seededNodes(host);
        report(tag + " after a tick and a second pass", afterSecond);
        if (!afterSecond.equals(seeded)) {out.add("after a tick and a second pass: " + MotiveReaderSafetyTest.firstDifference(seeded.toString(), afterSecond.toString()));}
        for (var m : List.of(afterFirst, afterSecond)) {
            m.forEach((drive, text) -> {
                if (text.contains("status=dormant")) {out.add(drive + " goal is dormant: " + text);}
            });
        }
        // Control, reported and not judged: what the phase does to a seeded drive goal the host has made active.
        var node = MotiveRoadRepairTest.seeded(host);
        if (node != null) {
            host.h().mindMap.updateNode(node.id(), NodeUpdate.empty().withPropertiesToSet(Map.of("status", "active")), TENANT);
            String made = seededNodes(host).get(want.drive());
            host.carrier().pass();
            report(tag + " control, " + want.drive() + " goal made active, before / after a pass", made + " / " + seededNodes(host).get(want.drive()));
        }
        return out.isEmpty() ? "held" : "FAILED " + out;
    }

    @Test
    void sa_v5_consolidationPassLeavesSeededDriveGoalsUnchanged() {
        var seen = new TreeMap<String, String>();
        for (Want want : List.of(AFFILIATION, CURIOSITY, AUTONOMY_SEMI, AUTONOMY_DIRECTED)) {
            for (FlowHost.Path path : FlowHost.Path.values()) {
                for (String word : List.of(want.first(), want.second())) {seen.put(want + " " + path + " " + word, v5(want, word, path));}
            }
        }
        seen.forEach((k, v) -> report("V5 " + k + " VERDICT", v));
        assertThat(seen.toString()).doesNotContain("FAILED");
    }

    // ------------------------------------------------------------------ V6: save, restore, fork (as Q5)

    static String sig(Tick t) {
        return t.goalLines() + String.format(Locale.ROOT, " axis %.6f ", t.axis()) + t.axisProposals() + " seeded " + t.seededRoad() + " nodes " + t.goalNodes();
    }

    static String v6(Want want, String word) {
        var a = open(want, word, Candidate.SA, FlowHost.Path.FACTORY);
        for (int k = 1; k <= 5; k++) {tick(a, k);}
        var save = MotiveRoadRepairTest.world(a).capture();
        String json = PsycheJson.write(save);
        var restored = open(want, word, Candidate.SA, FlowHost.Path.FACTORY);
        MotiveRoadRepairTest.world(restored).restore(PsycheJson.read(json));
        var fork = open(want, word, Candidate.SA, FlowHost.Path.FACTORY);
        MotiveRoadRepairTest.world(fork).restore(save);
        String tag = "V6 " + want + " " + word;
        for (int k = 6; k <= TICKS; k++) {
            Tick ta = tick(a, k), tb = tick(restored, k), tc = tick(fork, k);
            report(tag + " tick " + k + " parent", shortLine(want, ta) + " | " + ta.goalLines());
            report(tag + " tick " + k + " restored", shortLine(want, tb) + " | " + tb.goalLines());
            report(tag + " tick " + k + " fork", shortLine(want, tc) + " | " + tc.goalLines());
            if (!sig(ta).equals(sig(tb))) {return "FAILED: restored differs at tick " + k + ": " + MotiveReaderSafetyTest.firstDifference(sig(ta), sig(tb));}
            if (!sig(ta).equals(sig(tc))) {return "FAILED: fork differs at tick " + k + ": " + MotiveReaderSafetyTest.firstDifference(sig(ta), sig(tc));}
        }
        return "held";
    }

    @Test
    void sa_v6_saveRestoreFork_affiliation() {
        var seen = new TreeMap<String, String>();
        for (String word : List.of(AFFILIATION.first(), AFFILIATION.second())) {seen.put(word, v6(AFFILIATION, word));}
        report("V6 affiliation Sa SEEN", seen);
        assertThat(seen.toString()).doesNotContain("FAILED");
    }
}
