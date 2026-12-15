package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Agent;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Arm;
import io.casehub.neocortex.cognition.flow.motive.MotiveReaderSafetyTest.Tick7b;
import io.casehub.neocortex.cognition.goal.DriveGoalMapper;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.mentalmodel.CueType;
import io.casehub.neocortex.cognition.mentalmodel.MentalStateSignal;
import io.casehub.neocortex.cognition.world.CognitiveWorld;
import io.casehub.neocortex.cognition.world.WorldJson;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.GOAL_A;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.GOAL_B;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.withBridge;
import static io.casehub.neocortex.cognition.flow.motive.MotiveReaderPredictionsTest.report;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The road-repair predictions Q1 to Q5 of {@code docs/research/2026-12-13-motive-system-protocol.md}, section 17.5,
 * on the repairs R0, Ra, Rc and Ru of section 17.4, each emulated in test scope on the census script of
 * {@code MotiveReaderSafetyTest.n7b_axisOverTheThreshold_howManyRoads}. Observables:
 * {@code docs/research/2026-12-14-motive-scripted-observables.md}, section 9.
 */
// An experiment, not a regression test. Run it by method (the build has a 300 s fork limit), e.g.
// mvn -o test -pl cognition -Dmotive.experiment=true -Dtest='MotiveRoadRepairTest#affiliation_*'
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveRoadRepairTest {

    enum Repair {R0, RA, RC, RU}

    /** A want, the two words one disposition axis apart, and the words of the other axes (the neutral fixture's). */
    record Want(DriveAxis axis, String first, String second) {
        String drive() {return axis.name().toLowerCase(Locale.ROOT);}

        String goal() {
            return switch (axis) {
                case AFFILIATION -> GOAL_A;
                case COMPETENCE -> GOAL_B;
                case CURIOSITY -> "goal-c";
                case AUTONOMY -> "goal-d";
            };
        }

        AgentDescriptor descriptor(String word) {
            return switch (axis) {
                case AFFILIATION -> words(word, "principled", "measured", "semi-autonomous");
                case COMPETENCE -> words("collaborative", word, "measured", "semi-autonomous");
                case CURIOSITY -> words("collaborative", "principled", word, "semi-autonomous");
                case AUTONOMY -> words("collaborative", "principled", "measured", word);
            };
        }

        @Override public String toString() {return drive() + " " + first + "/" + second;}
    }

    static final Want AFFILIATION = new Want(DriveAxis.AFFILIATION, "collaborative", "independent");
    static final Want CURIOSITY = new Want(DriveAxis.CURIOSITY, "bold", "conservative");
    static final Want AUTONOMY_DIRECTED = new Want(DriveAxis.AUTONOMY, "autonomous", "directed");
    static final Want AUTONOMY_SEMI = new Want(DriveAxis.AUTONOMY, "autonomous", "semi-autonomous");

    static AgentDescriptor words(String socialOrient, String ruleFollowing, String riskAppetite, String autonomy) {
        var disposition = AgentDisposition.builder().socialOrient(socialOrient).ruleFollowing(ruleFollowing).riskAppetite(riskAppetite)
                                          .autonomy(autonomy).conflictMode("compromising").ampdFacets(FlowHost.neutralFacets()).build();
        return AgentDescriptor.builder().agentId("W").name("W").description("flow subject").version("1.0").slot("flow").tenancyId(TENANT).disposition(disposition).build();
    }

    /** The host mapper: one line per listed axis, at the axis level; description equal to the name (no prose). */
    static DriveGoalMapper mapper(Set<DriveAxis> lines) {
        return (agentId, tenantId, intensity) -> {
            if (!lines.contains(intensity.axis())) {return null;}
            String name = new Want(intensity.axis(), "", "").goal();
            return new DriveGoalProposal(intensity.axis(), name, name, "motive", MotiveCandidate.clamp01(intensity.intensity()));
        };
    }

    /** Ra: the default drive config with the personality term's strength at zero. */
    static DriveConfig noPersonality() {
        var d = DriveConfig.defaults();
        return new DriveConfig(d.axisWeights(), d.changeThreshold(), d.moodPleasureModulation(), d.moodArousalModulation(), 0.0,
                               d.maxIntensity(), d.minIntensity(), d.affiliationDecayThreshold(), d.affiliationStaleDuration(),
                               d.autonomyConfidenceFloor(), d.narrativeModulationStrength(), d.subThoughtModulationStrength(),
                               d.secondaryPleasureModulationFactor(), d.smoothingAlpha());
    }

    record Host(GoalCarrier carrier, FlowHost h, Want want, Repair repair, double threshold) {}

    static Host open(Want want, String word, Repair repair, FlowHost.Path path) {
        var lines = EnumSet.of(DriveAxis.AFFILIATION, DriveAxis.COMPETENCE, want.axis());
        if (repair == Repair.RU) {lines.remove(want.axis());}
        var carrier = GoalCarrier.create(path, MotiveCandidate.c0(), Arm.S0, List.of(new Agent("W", want.descriptor(word), null)), mapper(lines),
                                         host -> {
                                             if (repair == Repair.RA) {host.beans.put(DriveConfig.class, noPersonality());}
                                         });
        var h = withBridge(carrier.host);
        if (repair == Repair.RA) {
            assertThat(h.beans.get(DriveConfig.class).personalityModulationStrength()).isZero();
        } else {
            assertThat(h.beans.get(DriveConfig.class).personalityModulationStrength()).isEqualTo(DriveConfig.defaults().personalityModulationStrength());
        }
        double threshold = (h.beans.has(GoalProposalConfig.class) ? h.beans.get(GoalProposalConfig.class) : GoalProposalConfig.defaults()).proposalThreshold();
        return new Host(carrier, h, want, repair, threshold);
    }

    // ------------------------------------------------------------------ the events (observables 9.1, 9.4)

    static String event(Host host, int k) {
        var h = host.h();
        Duration advance = k <= 2 ? Duration.ofHours(2) : Duration.ofHours(6);
        switch (host.want().axis()) {
            case CURIOSITY -> {
                if (k <= 2) {return MotiveReaderSafetyTest.event7b(h, k);}
                String sg = h.mindMap.listSubgraphs(TENANT).stream().filter(s -> "finds".equals(s.name())).map(s -> s.id()).findFirst()
                                     .orElseGet(() -> h.mindMap.createSubgraph(new SubgraphInput("finds", SubgraphTypes.CONCEPT, null), TENANT));
                var earlier = h.mindMap.search(MindMapQuery.of(TENANT, 2000).withSubgraphId(sg));
                String id = h.mindMap.addNode(NodeInput.of("find-" + k, sg).withProperties(Map.of("agent-id", "W", "open-questions", "what")), TENANT);
                for (MindMapNode n : earlier) {h.mindMap.addEdge(EdgeInput.of(id, n.id(), "related-to"), TENANT);}
                return "comes on find-" + k + " (" + earlier.size() + " edges); " + MotiveReaderSafetyTest.event7b(h, k);
            }
            case AUTONOMY -> {
                h.clock.advance(advance);
                for (int j = 1; j <= k; j++) {
                    h.core.mentalModel().record(new MentalStateSignal.VerbalCue(GoalCarrier.PARTNER + " plans item-" + j, CueType.INTENTION_DECLARATION),
                                                "W", GoalCarrier.PARTNER, TENANT);
                }
                h.step("W", Duration.ZERO, GoalCarrier.KEY, GoalCarrier.TEXT, GoalCarrier.PARTNER);
                return GoalCarrier.PARTNER + " present, states " + k + " plans (+" + advance.toHours() + "h)";
            }
            default -> {
                return MotiveReaderSafetyTest.event7b(h, k);
            }
        }
    }

    static List<MindMapNode> seededDriveGoals(Host host) {
        return host.carrier().goalNodes("W").stream().filter(n -> n.properties().get("source-drive") != null).toList();
    }

    static MindMapNode seeded(Host host) {
        return seededDriveGoals(host).stream().filter(n -> host.want().drive().equals(n.properties().get("source-drive"))).findFirst().orElse(null);
    }

    static double level(Host host) {
        return host.h().core.drives().currentDrives("W", TENANT).orElseThrow().drives().get(host.want().axis()).intensity();
    }

    /** One tick: the event and the tick, then the repair's writes, then what is read (observables 9.2, 9.3). */
    static Tick7b tick(Host host, int k) {
        var h = host.h();
        var carrier = host.carrier();
        String event = event(host, k) + h.core.drives().lastDriveEvaluations("W", TENANT).stream().filter(e -> e.axis() == host.want().axis())
                                         .map(e -> String.format(Locale.ROOT, " | level = raw %.4f + tanh(mood %.4f + personality %.4f + appraisal %.4f + other %.4f)",
                                                                 e.rawIntensity(), e.moodDelta(), e.personalityDelta(), e.appraisalDelta(), e.otherModulationDelta()))
                                         .findFirst().orElse(" | no evaluation");
        double axis = level(host);
        if (k == 1 && (host.repair() == Repair.RC || host.repair() == Repair.RU)) {
            var written = new ArrayList<String>();
            for (var n : seededDriveGoals(host)) {
                written.add(n.properties().get("source-drive") + " " + n.properties().get("priority") + "->0.5");
                h.mindMap.updateNode(n.id(), NodeUpdate.empty().withPropertiesToSet(Map.of("priority", "0.5")), TENANT);
            }
            report("Q " + host.want() + " " + host.repair() + " " + h.path + " seeded drive goals set to 0.5 after tick 1", written
                    + (seeded(host) == null ? " (the seeder wrote NO goal for " + host.want().drive() + ")" : ""));
        }
        if (host.repair() == Repair.RU) {
            var node = seeded(host);
            if (node != null) {h.mindMap.updateNode(node.id(), NodeUpdate.empty().withPropertiesToSet(Map.of("priority", Double.toString(axis))), TENANT);}
        }
        var proposals = h.core.goals().currentProposals("W", TENANT).orElse(List.of()).stream().filter(p -> p.axis() == host.want().axis())
                         .map(p -> p.goalName() + "@" + String.format(Locale.ROOT, "%.4f", p.driveIntensity())).toList();
        var parsed = carrier.promptGoals("W");
        var axisLines = parsed.stream().filter(l -> host.want().drive().equals(l.drive())).map(l -> l.text() + "=" + l.number()).toList();
        var seeded = seeded(host);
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
        return new Tick7b(k, event, axis, axis >= host.threshold(), proposals, axisLines,
                          seeded == null ? null : Double.parseDouble(seeded.properties().get("priority")), seededLine, raw, carrier.allGoals("W"));
    }

    /**
     * The want's own prompt lines: the host mapper's proposal line and the seeded goal's line. The harness's scripted
     * model also forms one goal tagged with the affiliation axis ("Find out where things stand with Sam.", at a
     * fixed 0.8, the same for every character); it is printed in the tick lines and not counted here.
     */
    static int lines(Want want, Tick7b t) {
        return (int) t.axisLines().stream().filter(l -> l.startsWith(want.goal() + "=")).count() + (t.seededLine() == null ? 0 : 1);
    }

    static String shortLine(Want want, Tick7b t) {
        return String.format(Locale.ROOT, "axis %.4f", t.axis()) + " proposals " + t.axisProposals() + " axis line " + t.axisLines()
               + " | seeded node " + t.seededPriority() + " seeded line " + (t.seededLine() == null ? null : t.seededLine().substring(t.seededLine().lastIndexOf('=') + 1))
               + " | lines for the want " + lines(want, t);
    }

    static final int TICKS = 8;

    static List<Tick7b> run(Want want, String word, Repair repair, FlowHost.Path path) {
        var host = open(want, word, repair, path);
        var out = new ArrayList<Tick7b>();
        for (int k = 1; k <= TICKS; k++) {out.add(tick(host, k));}
        report("Q " + want + " " + repair + " " + path + " " + word + " seed log", host.carrier().seedLog);
        return out;
    }

    static boolean roadChanges(List<Tick7b> ticks, boolean a) {
        var seen = new LinkedHashSet<String>();
        for (int k = 3; k <= TICKS; k++) {seen.add(a ? ticks.get(k - 1).roadA() : ticks.get(k - 1).roadC());}
        return seen.size() > 1;
    }

    /** The verdicts of one want under one repair on one path; every tick of both characters is printed. */
    static String judge(Want want, Repair repair, FlowHost.Path path) {
        var first = run(want, want.first(), repair, path);
        var second = run(want, want.second(), repair, path);
        String tag = "Q " + want + " " + repair + " " + path;
        var both = new ArrayList<Integer>();
        var printedDiffers = new ArrayList<Integer>();
        boolean aLate = false, cLate = false;
        var perTick = new StringBuilder();
        var lineCounts = new StringBuilder();
        for (int k = 1; k <= TICKS; k++) {
            Tick7b f = first.get(k - 1), s = second.get(k - 1);
            report(tag + " tick " + k + " " + want.first(), shortLine(want, f) + " | " + f.event());
            report(tag + " tick " + k + " " + want.second(), shortLine(want, s) + " | " + s.event());
            report(tag + " tick " + k + " goal block " + want.first(), f.goalLines());
            report(tag + " tick " + k + " goal block " + want.second(), s.goalLines());
            boolean a = !f.roadA().equals(s.roadA());
            boolean c = !f.roadC().equals(s.roadC());
            if (a && c) {both.add(k);}
            if (!f.axisLines().equals(s.axisLines()) || !java.util.Objects.equals(f.seededLine(), s.seededLine())) {printedDiffers.add(k);}
            if (k >= 3) {
                aLate |= a;
                cLate |= c;
            }
            perTick.append(k).append('=').append(a ? "a" : "").append(c ? "c" : "").append(a || c ? "" : "-").append(' ');
            lineCounts.append(lines(want, f)).append('/').append(lines(want, s)).append(' ');
        }
        String q1 = both.isEmpty() ? "held" : "FAILED at ticks " + both;
        String q2 = printedDiffers.isEmpty() ? "FAILED" : "held (ticks " + printedDiffers + ")";
        String q3;
        if (!aLate && !cLate) {
            q3 = "FAILED (no road differs in ticks 3 to 8)";
        } else {
            boolean aMoves = roadChanges(first, true) || roadChanges(second, true);
            boolean cMoves = roadChanges(first, false) || roadChanges(second, false);
            var fixed = new ArrayList<String>();
            if (aLate && !aMoves) {fixed.add("a");}
            if (cLate && !cMoves) {fixed.add("c");}
            q3 = fixed.isEmpty() ? "held (differs by " + (aLate ? "a" : "") + (cLate ? "c" : "") + ", which moves)"
                    : "FAILED (differs by " + (aLate ? "a" : "") + (cLate ? "c" : "") + "; fixed over ticks 3 to 8: " + fixed + ")";
        }
        String verdict = "Q1 " + q1 + "; Q2 " + q2 + "; Q3 " + q3 + "; roads " + perTick.toString().trim() + "; lines " + lineCounts.toString().trim()
                         + "; first proposal " + firstProposal(want, first) + "/" + firstProposal(want, second);
        report(tag + " VERDICT", verdict);
        return verdict;
    }

    /** The first tick with the host mapper's proposal for the want (the scripted model's own goal is not counted). */
    static String firstProposal(Want want, List<Tick7b> ticks) {
        return ticks.stream().filter(t -> t.axisProposals().stream().anyMatch(p -> p.startsWith(want.goal() + "@"))).map(t -> "tick " + t.tick()).findFirst().orElse("never");
    }

    static final Map<String, String> SEEN = new TreeMap<>();

    /**
     * Runs the census on both assembly paths and asserts what the first run showed (it ran with no expected value
     * and only printed, as observables 8.3 and 9.6 say). A verdict that reads FAILED is a prediction that did not
     * hold; it stays failed. Which expectation of protocol 17.5 each one bears on is in the comment block below.
     */
    static void census(Want want, Repair repair, String expected) {
        var seen = new TreeMap<String, String>();
        for (FlowHost.Path path : FlowHost.Path.values()) {seen.put(path.name(), judge(want, repair, path));}
        report("Q " + want + " " + repair + " SEEN", seen);
        SEEN.put(want + " " + repair, seen.toString());
        if (expected != null) {
            for (FlowHost.Path path : FlowHost.Path.values()) {assertThat(seen.get(path.name())).as(want + " " + repair + " " + path).isEqualTo(expected);}
        }
    }

    // What the first runs showed against protocol 17.5 (2026-12-14; both assembly paths agree everywhere):
    // PREDICTION Q1 FAILED for Ra (expected to hold) / at most one road differs at every tick / with the personality
    //   term at zero the axis level still differs between the two characters (affiliation 0.5356 against 0.4956 at
    //   tick 5), so from the tick both are over the proposal threshold the proposal line differs as well as the
    //   seeded line. The difference enters at the mood term of DriveComposer.moodDelta: the mood baseline is derived
    //   from the same disposition word (CognitiveDerivationEngine SOCIAL_AROUSAL, RISK_PLEASURE, AUTONOMY_DOMINANCE).
    // PREDICTION Q3 FAILED for Ra (as 17.5 expects, for a different reason) / every road that differs moves over ticks
    //   3 to 8 / the fixed seeded number differs at every tick; a moving proposal number differs too (see Q1).
    // PREDICTION Q1 and Q3 FAILED for Rc with autonomous against directed / the seeder writes no autonomy goal for
    //   "directed" (0.2 is under its 0.3 threshold), so there is no node to set to 0.5 and the seeded line exists for
    //   one character only. With autonomous against semi-autonomous Rc holds.
    // Q1, Q2 and Q3 held for Rc (affiliation, curiosity, autonomy with semi-autonomous) and for Ru (every pair).
    // Q2 under Rc: for affiliation nothing differs before the first proposal (tick 4), as 17.5 expects; for curiosity
    //   and autonomy the first character's proposal is there from tick 1.
    // R0 (not a repair): both roads differ, for affiliation from tick 4 and for curiosity and autonomy at every tick,
    //   so the double action of 16.2 is shown for all three wants (Q4's precondition).

    // ------------------------------------------------------------------ affiliation (Q1 to Q3)

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void affiliation_R0() {
        census(AFFILIATION, Repair.R0,
               "Q1 FAILED at ticks [4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=c 2=c 3=c 4=ac 5=ac 6=ac 7=ac 8=ac; lines 1/1 1/1 1/1 2/1 2/1 2/2 2/2 2/2; first proposal tick 4/tick 6");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void affiliation_Ra() {
        census(AFFILIATION, Repair.RA,
               "Q1 FAILED at ticks [5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=c 2=c 3=c 4=c 5=ac 6=ac 7=ac 8=ac; lines 1/1 1/1 1/1 1/1 2/2 2/2 2/2 2/2; first proposal tick 5/tick 5");
    }

    @org.junit.jupiter.api.Disabled("records the code before the one-line change of 2026-12-15; result kept in protocol section 18")
    @Test
    void affiliation_Rc() {
        census(AFFILIATION, Repair.RC,
               "Q1 held; Q2 held (ticks [4, 5, 6, 7, 8]); Q3 held (differs by a, which moves); roads 1=- 2=- 3=- 4=a 5=a 6=a 7=a 8=a; lines 1/1 1/1 1/1 2/1 2/1 2/2 2/2 2/2; first proposal tick 4/tick 6");
    }

    @org.junit.jupiter.api.Disabled("records the code before the one-line change of 2026-12-15; result kept in protocol section 18")
    @Test
    void affiliation_Ru() {
        census(AFFILIATION, Repair.RU,
               "Q1 held; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 held (differs by c, which moves); roads 1=c 2=c 3=c 4=c 5=c 6=c 7=c 8=c; lines 1/1 1/0 1/0 1/0 1/0 1/1 1/1 1/1; first proposal never/never");
    }

    // ------------------------------------------------------------------ curiosity and autonomy (Q4)

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void curiosity_R0() {
        census(CURIOSITY, Repair.R0,
               "Q1 FAILED at ticks [1, 2, 3, 4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=ac 2=ac 3=ac 4=ac 5=ac 6=ac 7=ac 8=ac; lines 2/1 2/1 2/1 2/1 2/2 2/2 2/2 2/2; first proposal tick 1/tick 5");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void curiosity_Ra() {
        census(CURIOSITY, Repair.RA,
               "Q1 FAILED at ticks [5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=c 2=c 3=c 4=c 5=ac 6=ac 7=ac 8=ac; lines 1/1 1/1 1/1 1/1 2/2 2/2 2/2 2/2; first proposal tick 5/tick 5");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void curiosity_Rc() {
        census(CURIOSITY, Repair.RC,
               "Q1 held; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 held (differs by a, which moves); roads 1=a 2=a 3=a 4=a 5=a 6=a 7=a 8=a; lines 2/1 2/1 2/1 2/1 2/2 2/2 2/2 2/2; first proposal tick 1/tick 5");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void curiosity_Ru() {
        census(CURIOSITY, Repair.RU,
               "Q1 held; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 held (differs by c, which moves); roads 1=c 2=c 3=c 4=c 5=c 6=c 7=c 8=c; lines 1/1 1/1 1/1 1/1 1/1 1/1 1/1 1/1; first proposal never/never");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomyDirected_R0() {
        census(AUTONOMY_DIRECTED, Repair.R0,
               "Q1 FAILED at ticks [1, 2, 3, 4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=ac 2=ac 3=ac 4=ac 5=ac 6=ac 7=ac 8=ac; lines 2/0 2/0 2/1 2/1 2/1 2/1 2/1 2/1; first proposal tick 1/tick 3");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomyDirected_Ra() {
        census(AUTONOMY_DIRECTED, Repair.RA,
               "Q1 FAILED at ticks [3, 4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=c 2=c 3=ac 4=ac 5=ac 6=ac 7=ac 8=ac; lines 1/0 1/0 1/1 2/1 2/1 2/1 2/1 2/1; first proposal tick 4/tick 3");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomyDirected_Rc() {
        census(AUTONOMY_DIRECTED, Repair.RC,
               "Q1 FAILED at ticks [1, 2, 3, 4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=ac 2=ac 3=ac 4=ac 5=ac 6=ac 7=ac 8=ac; lines 2/0 2/0 2/1 2/1 2/1 2/1 2/1 2/1; first proposal tick 1/tick 3");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomyDirected_Ru() {
        census(AUTONOMY_DIRECTED, Repair.RU,
               "Q1 held; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 held (differs by c, which moves); roads 1=c 2=c 3=c 4=c 5=c 6=c 7=c 8=c; lines 1/0 1/0 1/0 1/0 1/0 1/0 1/0 1/0; first proposal never/never");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomySemi_R0() {
        census(AUTONOMY_SEMI, Repair.R0,
               "Q1 FAILED at ticks [1, 2, 3, 4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=ac 2=ac 3=ac 4=ac 5=ac 6=ac 7=ac 8=ac; lines 2/1 2/1 2/1 2/2 2/2 2/2 2/2 2/2; first proposal tick 1/tick 4");
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomySemi_Ra() {
        census(AUTONOMY_SEMI, Repair.RA,
               "Q1 FAILED at ticks [4, 5, 6, 7, 8]; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 FAILED (differs by ac; fixed over ticks 3 to 8: [c]); roads 1=c 2=c 3=c 4=ac 5=ac 6=ac 7=ac 8=ac; lines 1/1 1/1 1/1 2/2 2/2 2/2 2/2 2/2; first proposal tick 4/tick 4");
    }

    @org.junit.jupiter.api.Disabled("records the code before the one-line change of 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomySemi_Rc() {
        census(AUTONOMY_SEMI, Repair.RC,
               "Q1 held; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 held (differs by a, which moves); roads 1=a 2=a 3=a 4=a 5=a 6=a 7=a 8=a; lines 2/1 2/1 2/1 2/2 2/2 2/2 2/2 2/2; first proposal tick 1/tick 4");
    }

    @org.junit.jupiter.api.Disabled("records the code before the one-line change of 2026-12-15; result kept in protocol section 18")
    @Test
    void autonomySemi_Ru() {
        census(AUTONOMY_SEMI, Repair.RU,
               "Q1 held; Q2 held (ticks [1, 2, 3, 4, 5, 6, 7, 8]); Q3 held (differs by c, which moves); roads 1=c 2=c 3=c 4=c 5=c 6=c 7=c 8=c; lines 1/1 1/1 1/1 1/1 1/1 1/1 1/1 1/1; first proposal never/never");
    }

    // ------------------------------------------------------------------ Q5: save, restore, fork (one corner)

    static CognitiveWorld world(Host host) {
        return CognitiveWorld.of(host.h().core, TENANT).with("cbr", host.h().cbr).agents("W").clock(host.h().clock);
    }

    static String sig(Tick7b t) {
        return t.goalLines() + String.format(Locale.ROOT, " axis %.6f ", t.axis()) + t.axisProposals() + " seeded " + t.seededPriority() + " nodes " + t.goalNodes();
    }

    static String q5(Want want, String word, Repair repair) {
        var a = open(want, word, repair, FlowHost.Path.FACTORY);
        for (int k = 1; k <= 5; k++) {tick(a, k);}
        var save = world(a).capture();
        String json = WorldJson.write(save);
        var restored = open(want, word, repair, FlowHost.Path.FACTORY);
        world(restored).restore(WorldJson.read(json));
        var fork = open(want, word, repair, FlowHost.Path.FACTORY);
        world(fork).restore(save);
        String tag = "Q5 " + want + " " + repair + " " + word;
        for (int k = 6; k <= TICKS; k++) {
            Tick7b ta = tick(a, k), tb = tick(restored, k), tc = tick(fork, k);
            report(tag + " tick " + k + " parent", shortLine(want, ta) + " | " + ta.goalLines());
            report(tag + " tick " + k + " restored", shortLine(want, tb) + " | " + tb.goalLines());
            report(tag + " tick " + k + " fork", shortLine(want, tc) + " | " + tc.goalLines());
            if (!sig(ta).equals(sig(tb))) {return "FAILED: restored differs at tick " + k + ": " + MotiveReaderSafetyTest.firstDifference(sig(ta), sig(tb));}
            if (!sig(ta).equals(sig(tc))) {return "FAILED: fork differs at tick " + k + ": " + MotiveReaderSafetyTest.firstDifference(sig(ta), sig(tc));}
        }
        return "held";
    }

    static void q5(Repair repair, String expected) {
        var seen = new TreeMap<String, String>();
        for (String word : List.of(AFFILIATION.first(), AFFILIATION.second())) {seen.put(word, q5(AFFILIATION, word, repair));}
        report("Q5 affiliation " + repair + " SEEN", seen);
        if (expected != null) {assertThat(seen.toString()).isEqualTo(expected);}
    }

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void q5_affiliation_R0() {q5(Repair.R0, "{collaborative=held, independent=held}");}

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void q5_affiliation_Ra() {q5(Repair.RA, "{collaborative=held, independent=held}");}

    @Test
    void q5_affiliation_Rc() {q5(Repair.RC, "{collaborative=held, independent=held}");}

    @Test
    void q5_affiliation_Ru() {q5(Repair.RU, "{collaborative=held, independent=held}");}

    // ------------------------------------------------------------------ competence under R0: two different words (17.1)

    @org.junit.jupiter.api.Disabled("records the code before 2026-12-15; result kept in protocol section 18")
    @Test
    void competence_R0_twoWords() {
        var competence = new Want(DriveAxis.COMPETENCE, "strict", "flexible");
        var seen = new TreeMap<String, String>();
        for (String[] w : new String[][]{{"strict", "measured"}, {"flexible", "measured"}, {"principled", "bold"}, {"principled", "measured"}}) {
            var carrier = GoalCarrier.create(FlowHost.Path.FACTORY, MotiveCandidate.c0(), Arm.S0,
                                             List.of(new Agent("W", words("collaborative", w[0], w[1], "semi-autonomous"), null)), MotiveFixtures.MAPPER);
            var host = new Host(carrier, withBridge(carrier.host), competence, Repair.R0, 0.4);
            var sb = new StringBuilder();
            for (int k = 1; k <= 2; k++) {
                Tick7b t = tick(host, k);
                sb.append(String.format(Locale.ROOT, "tick %d axis %.4f seeded %s; ", k, t.axis(), t.seededPriority()));
            }
            seen.put("rule following " + w[0] + ", risk appetite " + w[1], sb.toString().trim());
        }
        seen.forEach((k, v) -> report("COMPETENCE R0 " + k, v));
        // As first seen: rule following moves the axis level and not the seeded goal; risk appetite moves the seeded
        // goal (0.6 against 0.5) and, through the mood baseline only, the axis level by 0.03.
        assertThat(seen.toString()).isEqualTo("{rule following flexible, risk appetite measured=tick 1 axis 0.0000 seeded 0.5; tick 2 axis 0.0000 seeded 0.5;, "
                                              + "rule following principled, risk appetite bold=tick 1 axis 0.0500 seeded 0.6; tick 2 axis 0.0649 seeded 0.6;, "
                                              + "rule following principled, risk appetite measured=tick 1 axis 0.0200 seeded 0.5; tick 2 axis 0.0349 seeded 0.5;, "
                                              + "rule following strict, risk appetite measured=tick 1 axis 0.2636 seeded 0.5; tick 2 axis 0.2775 seeded 0.5;}");
    }
}
