package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.eidos.api.AmpdFacet;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Agent;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Arm;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Seen;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Grid;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.Named;
import io.casehub.neocortex.cognition.goal.DriveGoalMapper;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.world.CognitiveWorld;
import io.casehub.neocortex.cognition.world.WorldJson;
import io.casehub.neocortex.cognition.world.WorldSnapshot;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.ALPHA;
import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.BRAVO;
import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.ZULU;
import static io.casehub.neocortex.cognition.flow.motive.GoalCarrier.goalText;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.*;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.CORNER;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.GRID;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.ONCE;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.report;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.strengths;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reader-stage predictions N6 (safety), N7 (the census of roads a and c) and N8 (the seeded goal's text) of
 * {@code docs/research/2026-12-13-motive-system-protocol.md}, section 13.4. Observables:
 * {@code docs/research/2026-12-14-motive-scripted-observables.md}, section 6.
 */
// An experiment, not a regression test: the grid takes minutes, more than the build's 300 s fork limit
// leaves room for. This class is too long for one fork: run it by method, one N6 arm at a time, e.g.
// mvn -o test -pl cognition -Dmotive.experiment=true -Dtest='MotiveReaderSafetyTest#n6_saveRestoreForkIsolationAim_S0'
// and -Dtest='MotiveReaderSafetyTest#n6_noDeclared*+n7*+n8*' for the rest.
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveReaderSafetyTest {

    static final DriveGoalProposal AIM = new DriveGoalProposal(DriveAxis.AUTONOMY, "aim-g", "aim-g", "rule", 0.6);

    record Seat(GoalCarrier carrier, CognitiveWorld world) {}

    static List<Agent> pqz(Grid g) {
        double[] s = strengths(g);
        return List.of(new Agent("P", descriptor("P", 0.5), List.of(new SeededAffinity(ALPHA, null, s[0], null), new SeededAffinity(BRAVO, null, s[1], null),
                                                                     new SeededAffinity(ZULU, null, 0.6, null))),
                       new Agent("Q", descriptor("Q", 0.5), List.of(new SeededAffinity(ALPHA, null, s[1], null), new SeededAffinity(BRAVO, null, s[0], null))));
    }

    static Seat seat(Named c, Grid g, Arm arm, FlowHost.Path path, WorldSnapshot save, GoalCarrier.Save candidateSave) {
        var carrier = GoalCarrier.create(path, c.at(g), arm, pqz(g), null);
        var h = carrier.host;
        var world = CognitiveWorld.of(h.core, TENANT).with("cbr", h.cbr).agents("P", "Q").clock(h.clock);
        if (save == null) {
            carrier.seat("P").seat("Q");
            for (String agent : List.of("P", "Q")) {h.core.goals().registerGoals(agent, TENANT, List.of(AIM));}
        } else {
            world.restore(save);
            carrier.restore(candidateSave);
        }
        return new Seat(carrier, world);
    }

    static Marks script(int k) {return Marks.cue(ALPHA, BRAVO, ZULU);}

    /** One step of both agents; what each showed. */
    static Map<String, Seen> step(Seat s, Marks marks) {
        var out = new LinkedHashMap<String, Seen>();
        for (String agent : List.of("P", "Q")) {out.put(agent, s.carrier().step(agent, marks));}
        return out;
    }

    static String sig(Seat s, Map<String, Seen> seen) {
        var sb = new StringBuilder();
        for (String agent : List.of("P", "Q")) {
            sb.append(agent).append(" goals ").append(s.carrier().allGoals(agent)).append(" state ").append(s.carrier().state(agent))
              .append(' ').append(seen.get(agent).readers()).append('\n');
        }
        return sb.toString();
    }

    static String firstDifference(String a, String b) {
        int i = 0;
        while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) {i++;}
        return "..." + a.substring(Math.max(0, i - 160), Math.min(a.length(), i + 120)) + " AGAINST ..." + b.substring(Math.max(0, i - 160), Math.min(b.length(), i + 120));
    }

    /** Isolation and the aim, on one step's readers. */
    static String isolation(int k, Map<String, Seen> seen, Seat s, boolean[] flags) {
        Seen p = seen.get("P"), q = seen.get("Q");
        if (q.surfacedOwners().stream().anyMatch(o -> !"Q".equals(o))) {return "ISOLATION: step " + k + " Q surfaced a goal owned by " + q.surfacedOwners();}
        if (p.surfacedOwners().stream().anyMatch(o -> !"P".equals(o))) {return "ISOLATION: step " + k + " P surfaced a goal owned by " + p.surfacedOwners();}
        if (q.surfaced().toString().contains(ZULU) || (q.concerns() != null && q.concerns().toString().contains(ZULU)) || q.salience().toString().contains(ZULU)
            || s.carrier().render("Q").contains(ZULU)) {
            return "ISOLATION: step " + k + " zulu reached Q: " + q.readers();
        }
        flags[0] |= p.index(ZULU) >= 0;
        var pAim = p.prompt().stream().filter(l -> l.text().equals("aim-g")).toList();
        var qAim = q.prompt().stream().filter(l -> l.text().equals("aim-g")).toList();
        if (!pAim.equals(qAim)) {return "AIM: step " + k + " P " + pAim + " Q " + qAim;}
        flags[1] |= !pAim.isEmpty();
        return null;
    }

    static String n6restore(Named c, Grid g, Arm arm, FlowHost.Path path) {
        var a = seat(c, g, arm, path, null, null);
        boolean[] flags = new boolean[2];
        for (int k = 1; k <= 6; k++) {
            var seen = step(a, script(k));
            String miss = isolation(k, seen, a, flags);
            if (miss != null) {return miss;}
            if (k == 4) {a.carrier().pass();}
        }
        String json = WorldJson.write(a.world().capture());
        var b = seat(c, g, arm, path, WorldJson.read(json), a.carrier().save());
        for (String agent : List.of("P", "Q")) {
            if (!a.carrier().allGoals(agent).equals(b.carrier().allGoals(agent))) {
                return "RESTORE: goal nodes of " + agent + " differ right after the restore: " + firstDifference(a.carrier().allGoals(agent), b.carrier().allGoals(agent));
            }
        }
        for (int k = 7; k <= 12; k++) {
            var sa = step(a, script(k));
            var sb = step(b, script(k));
            String miss = isolation(k, sa, a, flags);
            if (miss != null) {return miss;}
            miss = isolation(k, sb, b, new boolean[2]);
            if (miss != null) {return "(restored) " + miss;}
            if (!sig(a, sa).equals(sig(b, sb))) {return "RESTORE: step " + k + ": " + firstDifference(sig(a, sa), sig(b, sb));}
            if (k == 8 || k == 12) {
                a.carrier().pass();
                b.carrier().pass();
                for (String agent : List.of("P", "Q")) {
                    if (!a.carrier().allGoals(agent).equals(b.carrier().allGoals(agent))) {return "RESTORE: goal nodes differ after the pass at step " + k;}
                }
            }
        }
        if (!flags[0] && g.c() >= 0) {return "ISOLATION: P's own prompt never showed zulu";}
        if (!flags[1]) {return "AIM: the aim was printed on no tick";}
        return null;
    }

    static String n6fork(Named c, Grid g, Arm arm, FlowHost.Path path) {
        var a = seat(c, g, arm, path, null, null);
        for (int k = 1; k <= 6; k++) {
            step(a, script(k));
            if (k == 4) {a.carrier().pass();}
        }
        var save = a.world().capture();
        var candidateSave = a.carrier().save();
        String parentBefore = a.carrier().allGoals("P") + a.carrier().allGoals("Q");
        var met = seat(c, g, arm, path, save, candidateSave);
        var unmet = seat(c, g, arm, path, save, candidateSave);
        boolean levelled = !c.name().equals("C1") && !c.name().equals("C0");
        boolean differed = false;
        for (int k = 7; k <= 10; k++) {
            var sm = step(met, k == 7 ? Marks.met(ALPHA, BRAVO, ZULU) : script(k));
            var su = step(unmet, script(k));
            for (String agent : List.of("P", "Q")) {
                Seen m = sm.get(agent), u = su.get(agent);
                for (String other : List.of(BRAVO, ZULU)) {
                    if (!Objects.equals(m.node().get(other), u.node().get(other))) {return "FORK: step " + k + " " + agent + " node of " + other + " differs: " + m.node().get(other) + " / " + u.node().get(other);}
                    if (m.state() != null && (!Objects.equals(m.state().sinceMet.get(other), u.state().sinceMet.get(other)) || !Objects.equals(m.state().level.get(other), u.state().level.get(other)))) {
                        return "FORK: step " + k + " " + agent + " candidate state of " + other + " differs";
                    }
                    if (!Objects.equals(m.number(other), u.number(other))) {return "FORK: step " + k + " " + agent + " printed number of " + other + " differs: " + m.number(other) + " / " + u.number(other);}
                }
                boolean same = Objects.equals(m.node().get(ALPHA), u.node().get(ALPHA));
                if (!levelled && !same) {return "FORK: " + c + " a met event changed alpha's node: " + m.node().get(ALPHA) + " / " + u.node().get(ALPHA);}
                if (k == 7 && "P".equals(agent)) {differed = !same;}
            }
        }
        if (levelled && !differed) {return "FORK: the branches do not differ in P's alpha node after the met step";}
        if (!parentBefore.equals(a.carrier().allGoals("P") + a.carrier().allGoals("Q"))) {return "FORK: the parent's goal nodes changed";}
        return null;
    }

    static final Map<String, Verdicts> N6 = new LinkedHashMap<>();
    static final List<Named> ALL = concat(List.of(C1), LEVELLED);

    // One method per arm, and one arm per mvn invocation (-Dtest='MotiveReaderSafetyTest#n6_saveRestoreForkIsolationAim_S0'):
    // run as one method the three arms took just over the build's 300 s fork limit on 2026-12-14 (the fork was killed
    // in the last cell, twice). The cells, the summary lines and the recorded lines they are compared with are the
    // same as before the split; only the comparison is made per arm.
    @Test
    void n6_saveRestoreForkIsolationAim_S0() {n6arm(Arm.S0);}

    @Test
    void n6_saveRestoreForkIsolationAim_S1() {n6arm(Arm.S1);}

    @Test
    void n6_saveRestoreForkIsolationAim_S2() {n6arm(Arm.S2);}

    static void n6arm(Arm arm) {
        var cells = new LinkedHashMap<String, Verdicts>();
        cells.put("restore " + arm, Verdicts.of("N6 restore, isolation, aim|" + arm, ALL, GRID, (c, g) -> n6restore(c, g, arm, FlowHost.Path.FACTORY)));
        cells.put("restore " + arm + " C0", Verdicts.of("N6 restore, isolation, aim|" + arm + " (once)", List.of(C0), ONCE, (c, g) -> n6restore(c, g, arm, FlowHost.Path.FACTORY)));
        cells.put("restore " + arm + " builder", Verdicts.of("N6 restore, isolation, aim|" + arm + " (builder corner)", concat(List.of(C0), ALL), ONCE, (c, g) -> n6restore(c, g, arm, FlowHost.Path.BUILDER)));
        cells.put("fork " + arm, Verdicts.of("N6 fork|" + arm, ALL, GRID, (c, g) -> n6fork(c, g, arm, FlowHost.Path.FACTORY)));
        cells.put("fork " + arm + " builder", Verdicts.of("N6 fork|" + arm + " (builder corner)", ALL, ONCE, (c, g) -> n6fork(c, g, arm, FlowHost.Path.BUILDER)));
        N6.putAll(cells);
        var lines = new ArrayList<String>();
        cells.forEach((key, v) -> lines.addAll(MotiveReaderPredictionsTest.sum("N6|" + key, v, key.endsWith("C0") ? List.of(C0) : key.startsWith("restore") && key.endsWith("builder") ? concat(List.of(C0), ALL) : ALL)));
        var recorded = MotiveReaderPredictionsTest.recorded("N6");
        // The recorded N6 lines of this arm: the third field is "restore <arm>...", or "fork <arm>...".
        MotiveReaderPredictionsTest.same(lines, recorded == null ? null : recorded.stream().filter(l -> l.split("\\|")[2].split(" ")[1].equals(arm.name())).toList());
    }

    /** M21 on this carrier: no declared affinity, no goal node and no prompt line. */
    @Test
    void n6_noDeclaredAffinity_noGoalNodeAndNoLine() {
        var seenLines = new ArrayList<String>();
        for (Arm arm : List.of(Arm.S0, Arm.S1)) {
            for (Named c : List.of(C0, C1)) {
                var carrier = GoalCarrier.create(FlowHost.Path.FACTORY, c.at(CORNER), arm,
                                                 List.of(new Agent("N", descriptor("N", 0.5), null), new Agent("E", descriptor("E", 0.5), List.of())), null);
                carrier.seat("N").seat("E");
                for (int k = 1; k <= 4; k++) {
                    for (String agent : List.of("N", "E")) {
                        var t = carrier.step(agent, Marks.cue(ALPHA, BRAVO));
                        assertThat(carrier.affinityGoals(agent)).as(arm + " " + c + " " + agent + " tick " + k).isEmpty();
                        assertThat(t.prompt().stream().filter(l -> l.text().startsWith("Explore and grow")).toList()).isEmpty();
                        assertThat(carrier.render(agent)).doesNotContain("Explore and grow").doesNotContain(ALPHA);
                        if (k == 1) {seenLines.add(arm + " " + c + " " + agent + ": " + carrier.allGoals(agent));}
                    }
                    if (k == 2) {carrier.pass();}
                }
                report("N6 no affinity, seed log " + arm + " " + c, carrier.seedLog);
            }
        }
        report("N6 no affinity, goal nodes after tick 1", seenLines.get(0));
    }

    // ------------------------------------------------------------------ N7

    static AgentDescriptor words(String id, String socialOrient) {
        var disposition = AgentDisposition.builder().socialOrient(socialOrient).ruleFollowing("principled").riskAppetite("measured")
                                          .autonomy("semi-autonomous").conflictMode("compromising").ampdFacets(FlowHost.neutralFacets()).build();
        return AgentDescriptor.builder().agentId(id).name(id).description("flow subject").version("1.0").slot("flow").tenancyId(TENANT).disposition(disposition).build();
    }

    record Census(double axis, Double proposal, Double proposalLine, Double seededPriority, Double seededLine, List<String> proposals) {}

    static List<Census> census(String socialOrient, DriveGoalMapper mapper, FlowHost.Path path) {
        var carrier = GoalCarrier.create(path, MotiveCandidate.c0(), Arm.S0, List.of(new Agent("W", words("W", socialOrient), null)), mapper);
        var out = new ArrayList<Census>();
        for (int k = 1; k <= 3; k++) {
            var t = carrier.step("W", Marks.NONE);
            var core = carrier.host.core;
            double axis = core.drives().currentDrives("W", TENANT).orElseThrow().drives().get(DriveAxis.AFFILIATION).intensity();
            var all = core.goals().currentProposals("W", TENANT).orElse(List.of());
            Double proposal = all.stream().filter(p -> GOAL_A.equals(p.goalName())).map(DriveGoalProposal::driveIntensity).findFirst().orElse(null);
            Double proposalLine = t.prompt().stream().filter(l -> GOAL_A.equals(l.text())).map(GoalCarrier.Line::number).findFirst().orElse(null);
            var seeded = carrier.goalNodes("W").stream().filter(n -> "affiliation".equals(n.properties().get("source-drive"))).findFirst().orElse(null);
            Double seededLine = seeded == null ? null : t.prompt().stream().filter(l -> seeded.name().equals(l.text())).map(GoalCarrier.Line::number).findFirst().orElse(null);
            out.add(new Census(axis, proposal, proposalLine, seeded == null ? null : Double.parseDouble(seeded.properties().get("priority")), seededLine,
                               all.stream().map(p -> p.goalName() + "@" + String.format(Locale.ROOT, "%.4f", p.driveIntensity()) + "/" + p.axis()).toList()));
        }
        return out;
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 14")
    @Test
    void n7_oneDispositionWord_howManyRoads() {
        for (FlowHost.Path path : FlowHost.Path.values()) {
            var collaborative = census("collaborative", MAPPER, path);
            var independent = census("independent", MAPPER, path);
            for (int k = 0; k < 3; k++) {
                report("N7 " + path + " tick " + (k + 1), "collaborative " + collaborative.get(k) + " || independent " + independent.get(k));
            }
            for (int k = 0; k < 3; k++) {
                Census c = collaborative.get(k), i = independent.get(k);
                boolean roadA = !Objects.equals(c.proposal(), i.proposal()) || !Objects.equals(c.proposalLine(), i.proposalLine());
                boolean roadC = !Objects.equals(c.seededPriority(), i.seededPriority()) || !Objects.equals(c.seededLine(), i.seededLine());
                report("N7 " + path + " tick " + (k + 1) + " roads that moved", "a (axis proposal) " + roadA + ", c (seeded drive goal) " + roadC + ", axis level differs " + (c.axis() != i.axis()));
                N7_SEEN.put(path + " " + (k + 1), (roadA ? "a" : "") + (roadC ? "c" : ""));
            }
        }
        var bare = census("collaborative", null, FlowHost.Path.FACTORY);
        var bareIndependent = census("independent", null, FlowHost.Path.FACTORY);
        report("N7 no host mapper, tick 2", "collaborative " + bare.get(1) + " || independent " + bareIndependent.get(1));
        // N7 as scripted: in three ticks only road c (the seeded drive goal: priority 0.7 against 0.3) moves what is
        // proposed or printed. The affiliation axis level also differs (0.26 against 0.0) but is under the proposal
        // threshold for both, so no axis proposal exists to differ. The reading in 13.4 (roads a and c both move)
        // was not seen here.
        assertThat(N7_SEEN.toString()).isEqualTo(N7_EXPECT);
    }

    static final Map<String, String> N7_SEEN = new TreeMap<>();
    static final String N7_EXPECT = "{BUILDER 1=c, BUILDER 2=c, BUILDER 3=c, FACTORY 1=c, FACTORY 2=c, FACTORY 3=c}";

    // ------------------------------------------------------------------ N7b (protocol 15.4; observables section 8)

    /** One tick of the N7b census, for one character. */
    record Tick7b(int tick, String event, double axis, boolean over, List<String> axisProposals, List<String> axisLines,
                  Double seededPriority, String seededLine, List<String> goalLines, String goalNodes) {
        String roadA() {return axisProposals + " printed " + axisLines;}

        String roadC() {return seededPriority + " printed " + seededLine;}
    }

    static final int N7B_TICKS = 8;

    /** The same events for both characters: two exchanges with the partner, then six stretches alone. */
    static String event7b(FlowHost h, int k) {
        if (k <= 2) {
            h.step("W", Duration.ofHours(2), GoalCarrier.KEY, GoalCarrier.TEXT, GoalCarrier.PARTNER);
            return "exchange with " + GoalCarrier.PARTNER + " (+2h)";
        }
        h.step("W", Duration.ofHours(6), GoalCarrier.KEY, "nobody about", null);
        return "alone, no exchange (+6h)";
    }

    static List<Tick7b> census7b(String socialOrient, FlowHost.Path path) {
        var carrier = GoalCarrier.create(path, MotiveCandidate.c0(), Arm.S0, List.of(new Agent("W", words("W", socialOrient), null)), MAPPER);
        var h = withBridge(carrier.host);
        double threshold = (h.beans.has(GoalProposalConfig.class) ? h.beans.get(GoalProposalConfig.class) : GoalProposalConfig.defaults()).proposalThreshold();
        var out = new ArrayList<Tick7b>();
        for (int k = 1; k <= N7B_TICKS; k++) {
            String event = event7b(h, k);
            double axis = h.core.drives().currentDrives("W", TENANT).orElseThrow().drives().get(DriveAxis.AFFILIATION).intensity();
            var proposals = h.core.goals().currentProposals("W", TENANT).orElse(List.of()).stream().filter(p -> p.axis() == DriveAxis.AFFILIATION)
                             .map(p -> p.goalName() + "@" + String.format(Locale.ROOT, "%.4f", p.driveIntensity())).toList();
            var parsed = carrier.promptGoals("W");
            var axisLines = parsed.stream().filter(l -> "affiliation".equals(l.drive())).map(l -> l.text() + "=" + l.number()).toList();
            var seeded = carrier.goalNodes("W").stream().filter(n -> "affiliation".equals(n.properties().get("source-drive"))).findFirst().orElse(null);
            String seededLine = seeded == null ? null : parsed.stream().filter(l -> seeded.name().equals(l.text()) && l.drive() == null)
                                                              .map(l -> l.text() + "=" + l.number()).findFirst().orElse(null);
            var raw = new ArrayList<String>();
            boolean in = false;
            for (String line : carrier.render("W").lines().toList()) {
                if (line.endsWith("Your current goals:")) {in = true;} else if (in) {
                    if (!line.startsWith("- ")) {break;}
                    raw.add(line);
                }
            }
            out.add(new Tick7b(k, event, axis, axis >= threshold, proposals, axisLines,
                               seeded == null ? null : Double.parseDouble(seeded.properties().get("priority")), seededLine, raw, carrier.allGoals("W")));
        }
        report("N7b " + path + " " + socialOrient + " threshold / seed log", threshold + " / " + carrier.seedLog);
        return out;
    }

    static final Map<String, String> N7B_SEEN = new TreeMap<>();
    /** What the first run showed (it ran with this null, which only prints); filled after it, as observables 8.3 says. */
    static final String N7B_EXPECT = "{BUILDER 1=c none over, BUILDER 2=c none over, BUILDER 3=c none over, BUILDER 4=ac collaborative over, "
                                     + "BUILDER 5=ac collaborative over, BUILDER 6=ac both over, BUILDER 7=ac both over, BUILDER 8=ac both over, "
                                     + "FACTORY 1=c none over, FACTORY 2=c none over, FACTORY 3=c none over, FACTORY 4=ac collaborative over, "
                                     + "FACTORY 5=ac collaborative over, FACTORY 6=ac both over, FACTORY 7=ac both over, FACTORY 8=ac both over}";

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 16")
    @Test
    void n7b_axisOverTheThreshold_howManyRoads() {
        for (FlowHost.Path path : FlowHost.Path.values()) {
            var collaborative = census7b("collaborative", path);
            var independent = census7b("independent", path);
            for (int k = 0; k < N7B_TICKS; k++) {
                Tick7b c = collaborative.get(k), i = independent.get(k);
                report("N7b " + path + " tick " + (k + 1) + " collaborative", c);
                report("N7b " + path + " tick " + (k + 1) + " independent", i);
                boolean roadA = !c.roadA().equals(i.roadA());
                boolean roadC = !c.roadC().equals(i.roadC());
                String over = c.over() && i.over() ? "both over" : c.over() ? "collaborative over" : i.over() ? "independent over" : "none over";
                report("N7b " + path + " tick " + (k + 1) + " roads that differ", "a (axis proposal) " + roadA + ", c (seeded drive goal) " + roadC + ", " + over
                        + String.format(Locale.ROOT, ", axis %.4f / %.4f", c.axis(), i.axis()));
                N7B_SEEN.put(path + " " + (k + 1), (roadA ? "a" : "") + (roadC ? "c" : "") + " " + over);
            }
        }
        report("N7b roads per tick", N7B_SEEN);
        // PREDICTION N7b FAILED (as 15.4 expects): one disposition word changes the wanting of affiliation that reaches
        // the prompt by exactly one road / at every tick where the axis is over the proposal threshold (0.4) for both
        // characters (ticks 6, 7, 8: axis 0.97, 1.0, 1.0 against 0.44, 0.58, 0.67) both roads differ and both print:
        // road a, the mapper's proposal goal-a at the axis level (printed 0.48, 0.50, 0.50 against 0.22, 0.29, 0.33);
        // road c, the seeded drive goal (priority 0.7 against 0.3, printed 0.35 against 0.15). At ticks 4 and 5 only
        // the collaborative character is over the threshold, so road a differs by a line that exists for one only.
        // At ticks 1 to 3 neither is over and only road c differs, as in N7. The difference enters road a at
        // DriveComposer's personality term on the axis level, and road c at the seeder's drive goal priority.
        // Nothing is removed in this stage (15.4).
        assertThat(N7B_SEEN.toString()).isEqualTo(N7B_EXPECT);
    }

    // ------------------------------------------------------------------ N8

    @Test
    void n8_seededGoalTextIsTheSameForEveryCharacter() {
        var bold = AgentDisposition.builder().socialOrient("independent").ruleFollowing("flexible").riskAppetite("bold").autonomy("autonomous")
                                   .conflictMode("competing").ampdFacets(List.of(new AmpdFacet("Hostility", 85), new AmpdFacet("Impulsivity", 70))).build();
        var other = AgentDescriptor.builder().agentId("Y").name("Y").description("flow subject").version("1.0").slot("flow").tenancyId(TENANT).disposition(bold).build();
        // N8's deliberate exception to hard rule 6: agent Z's affinity carries a content string, to show the gap.
        String marked = "N8-MARKED-CONTENT alpha";
        var agents = List.of(new Agent("X", descriptor("X", 0.5), List.of(new SeededAffinity(ALPHA, null, 0.6, null))),
                             new Agent("Y", other, List.of(new SeededAffinity(ALPHA, null, 0.6, null))),
                             new Agent("Z", descriptor("Z", 0.5), List.of(new SeededAffinity(ALPHA, null, 0.6, marked))),
                             new Agent("V", descriptor("V", 0.5), List.of(new SeededAffinity(ALPHA, BRAVO, 0.6, null))));
        var carrier = GoalCarrier.create(FlowHost.Path.FACTORY, MotiveCandidate.c0(), Arm.S0, agents, null);
        var lines = new TreeMap<String, List<GoalCarrier.Line>>();
        for (Agent a : agents) {
            var t = carrier.step(a.id(), Marks.NONE);
            String name = carrier.affinityGoal(a.id(), ALPHA).name();
            lines.put(a.id(), t.prompt().stream().filter(l -> l.text().equals(name)).toList());
            report("N8 " + a.id(), "node name '" + name + "' prompt line " + lines.get(a.id()));
        }
        assertThat(carrier.affinityGoal("X", ALPHA).name()).isEqualTo(goalText(ALPHA)).isEqualTo(carrier.affinityGoal("Y", ALPHA).name());
        assertThat(lines.get("X")).hasSize(1).isEqualTo(lines.get("Y"));
        assertThat(carrier.affinityGoal("V", ALPHA).name()).isEqualTo("Develop expertise in " + BRAVO);
        // PREDICTION N8 FAILED (the "with content" case only, as 13.4 expects by construction): no word authored
        // for one character / the goal's name and its prompt line are the affinity's content string, word for word.
        assertThat(carrier.affinityGoal("Z", ALPHA).name()).isEqualTo(marked);
        assertThat(lines.get("Z")).hasSize(1);
        assertThat(lines.get("Z").get(0).text()).isEqualTo(marked);
        assertThat(carrier.render("Z")).contains(marked);
    }

}
