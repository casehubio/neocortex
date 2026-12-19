package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Agent;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Arm;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Line;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Host;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Repair;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Want;
import io.casehub.neocortex.cognition.flow.motive.MotiveSeededGoalPredictionsTest.Candidate;
import io.casehub.neocortex.cognition.goal.CognitiveGoalConfig;
import io.casehub.neocortex.cognition.goal.GoalProposalConfig;
import io.casehub.neocortex.cognition.psyche.PsycheJson;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static io.casehub.neocortex.cognition.flow.motive.MotiveFixtures.withBridge;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.AFFILIATION;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.AUTONOMY_DIRECTED;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.AUTONOMY_SEMI;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.CURIOSITY;
import static io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.TICKS;
import static io.casehub.neocortex.cognition.flow.motive.MotiveSeededGoalPredictionsTest.DRIVES;
import static io.casehub.neocortex.cognition.flow.motive.MotiveSeededGoalPredictionsTest.DRIVE_TEXT;
import static io.casehub.neocortex.cognition.flow.motive.MotiveSeededGoalPredictionsTest.mapperGoal;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The criteria L1 to L8 and L10 of {@code docs/research/2026-12-13-motive-system-protocol.md}, section 21.3, on the
 * shipped candidate Kc (one line per want in {@code EmergentGoalPromptSection}), on the census script of
 * {@link MotiveRoadRepairTest}. Observables: {@code docs/research/2026-12-14-motive-scripted-observables.md},
 * section 11. Nothing is written to a goal node by these methods. L9 is the unchanged N6 methods of
 * {@link MotiveReaderSafetyTest}.
 */
// An experiment, not a regression test. Run it by method (the build has a 300 s fork limit), e.g.
// mvn -o test -pl cognition -Dmotive.experiment=true -Dtest='MotiveOneLinePredictionsTest#l_affiliation'
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "motive.experiment", matches = "true")
class MotiveOneLinePredictionsTest {

    static final String SAM = "Find out where things stand with Sam.";

    /** Section 20: first tick at which the host mapper's goal is proposed, per character of the pair. */
    static final Map<Want, int[]> L5_TICKS = Map.of(AFFILIATION, new int[]{4, 6}, CURIOSITY, new int[]{3, 4},
                                                    AUTONOMY_SEMI, new int[]{1, 4}, AUTONOMY_DIRECTED, new int[]{1, 3});

    /** Section 20.1: the mapper line's printed number from the first proposal tick on, per character (two pairs only). */
    static final Map<Want, List<List<String>>> L5_PRINTED = Map.of(
            AFFILIATION, List.of(List.of("0.28", "0.39", "0.48", "0.50", "0.50"), List.of("0.22", "0.29", "0.33")),
            AUTONOMY_DIRECTED, List.of(List.of("0.21", "0.27", "0.31", "0.34", "0.36", "0.38", "0.39", "0.40"),
                                       List.of("0.22", "0.25", "0.27", "0.29", "0.30", "0.31")));

    /**
     * Section 31.4: the affiliation record restated. Sections 20 and 20.1 above were made while an exchange
     * was not counted until its person was next present; in these scripts the second exchange was never
     * counted, so absence in ticks 3 to 8 was measured two hours too early. Prediction G8 of section 31 said,
     * before the change, that these numbers would move. The old record is kept above and printed beside the
     * new one; L5 for affiliation compares against this one.
     */
    static final Map<Want, int[]> L5_TICKS_31 = Map.of(AFFILIATION, new int[]{4, 7});

    static final Map<Want, List<List<String>>> L5_PRINTED_31 = Map.of(
            AFFILIATION, List.of(List.of("0.25", "0.35", "0.45", "0.50", "0.50"), List.of("0.27", "0.32")));

    static final Path SINK = Path.of(System.getProperty("motive.report.dir", "target/motive-one-line"));

    /** Printed as the other motive classes print, and appended to a file (surefire may not keep test output). */
    static void out(String file, String what, Object value) {
        MotiveReaderPredictionsTest.report(what, value);
        try {
            Files.createDirectories(SINK);
            Files.writeString(SINK.resolve(file + ".txt"), what + "|" + value + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void fresh(String file) {
        try {
            Files.deleteIfExists(SINK.resolve(file + ".txt"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String f2(double v) {return String.format(Locale.ROOT, "%.2f", v);}

    static String f4(double v) {return String.format(Locale.ROOT, "%.4f", v);}

    static double driveWeight(FlowHost h) {
        return (h.beans.has(CognitiveGoalConfig.class) ? h.beans.get(CognitiveGoalConfig.class) : CognitiveGoalConfig.defaults()).driveWeight();
    }

    /** One drive at one tick (observables 11.2). */
    record Cell(double level, double read, List<Line> seeded, List<Line> mapper, List<Line> other) {
        int own() {return seeded.size() + mapper.size();}

        int tagged() {return (int) seeded.stream().filter(l -> l.drive() != null).count() + mapper.size() + other.size();}

        /** The want's one line, or null when it has none or more than one. */
        Line line() {return own() != 1 ? null : seeded.isEmpty() ? mapper.get(0) : seeded.get(0);}

        String show() {
            var all = new ArrayList<String>();
            seeded.forEach(l -> all.add("seeded phrase=" + f2(l.number()) + (l.drive() == null ? " (no tag)" : "")));
            mapper.forEach(l -> all.add(l.text() + "=" + f2(l.number())));
            return (all.isEmpty() ? "no line" : String.join(" + ", all)) + (other.isEmpty() ? "" : " [other tagged: "
                    + other.stream().map(l -> "'" + l.text() + "'=" + f2(l.number())).toList() + "]");
        }
    }

    record Tick(int tick, String event, Map<String, Cell> cells, Map<String, Double> proposals, List<String> allProposals, List<String> registered,
                List<Line> parsed, List<String> raw, List<List<String>> concernCalls, String goalNodes, double driveWeight) {
        List<String> concerns() {return concernCalls.isEmpty() ? null : concernCalls.get(concernCalls.size() - 1);}

        String counts() {
            var own = new TreeMap<String, Integer>();
            var tagged = new TreeMap<String, Integer>();
            cells.forEach((d, c) -> {
                own.put(d, c.own());
                tagged.put(d, c.tagged());
            });
            return "lines per want " + own + " all tagged " + tagged;
        }

        String levels() {
            var out = new TreeMap<String, String>();
            cells.forEach((d, c) -> out.put(d, f4(c.level()) + (c.read() == c.level() ? "" : " (section reads " + f4(c.read()) + ")")));
            return out.toString();
        }
    }

    static Tick tick(Host host, int k) {
        var h = host.h();
        var carrier = host.carrier();
        int before = carrier.concernCalls();
        String event = MotiveRoadRepairTest.event(host, k);
        var concernCalls = carrier.concernsSince(before);
        var parsed = carrier.promptGoals("W");
        var profile = h.core.drives().currentDrives("W", TENANT).orElseThrow();
        var current = h.core.goals().currentProposals("W", TENANT).orElse(List.of());
        var cells = new TreeMap<String, Cell>();
        var proposals = new TreeMap<String, Double>();
        for (String drive : DRIVES) {
            DriveAxis axis = DriveAxis.valueOf(drive.toUpperCase(Locale.ROOT));
            var intensity = profile.drives().get(axis);
            double level = intensity == null ? Double.NaN : intensity.intensity();
            double read = h.core.goals().driveLevel("W", TENANT, axis).orElse(Double.NaN);
            String phrase = DRIVE_TEXT.get(drive), goal = mapperGoal(drive);
            cells.put(drive, new Cell(level, read,
                                      parsed.stream().filter(l -> l.text().equals(phrase)).toList(),
                                      parsed.stream().filter(l -> drive.equals(l.drive()) && l.text().equals(goal)).toList(),
                                      parsed.stream().filter(l -> drive.equals(l.drive()) && !l.text().equals(goal) && !l.text().equals(phrase)).toList()));
            current.stream().filter(p -> p.axis() == axis && p.goalName().equals(goal)).findFirst().ifPresent(p -> proposals.put(drive, p.driveIntensity()));
        }
        var raw = new ArrayList<String>();
        boolean in = false;
        for (String line : carrier.render("W").lines().toList()) {
            if (line.endsWith("Your current goals:")) {in = true;} else if (in) {
                if (!line.startsWith("- ")) {break;}
                raw.add(line);
            }
        }
        return new Tick(k, event, cells, proposals,
                        current.stream().map(p -> p.goalName() + "/" + p.axis() + "@" + f4(p.driveIntensity())).toList(),
                        h.core.goals().registeredGoals("W", TENANT).stream().map(p -> p.goalName() + "/" + p.axis() + "@" + f4(p.driveIntensity())).toList(),
                        parsed, raw, concernCalls, carrier.allGoals("W"), driveWeight(h));
    }

    static List<Tick> run(Want want, String word, FlowHost.Path path) {
        var host = MotiveSeededGoalPredictionsTest.open(want, word, Candidate.SA, path);
        var out = new ArrayList<Tick>();
        for (int k = 1; k <= TICKS; k++) {out.add(tick(host, k));}
        return out;
    }

    static void add(Map<String, List<String>> into, String key, String what) {into.computeIfAbsent(key, x -> new ArrayList<>()).add(what);}

    static String verdict(Map<String, List<String>> failures) {return failures.isEmpty() ? "held" : "FAILED " + failures;}

    /** L1 to L7 and L10 (a) for one pair and path; every tick of both characters is printed (observables 11.3). */
    static String judge(String file, Want want, FlowHost.Path path) {
        String tag = "L " + want + " " + path;
        var runs = new TreeMap<String, List<Tick>>();
        var words = List.of(want.first(), want.second());
        for (String word : words) {runs.put(word, run(want, word, path));}
        out(file, tag + " drive weight", runs.get(want.first()).get(0).driveWeight());

        var l1 = new TreeMap<String, List<String>>();
        var l2 = new TreeMap<String, List<String>>();
        var l3 = new TreeMap<String, List<String>>();
        var l3skipped = new TreeMap<String, List<String>>();
        var l4 = new TreeMap<String, List<String>>();
        var l6 = new TreeMap<String, List<String>>();
        var l7 = new TreeMap<String, List<String>>();
        var l7seen = new TreeMap<String, List<String>>();
        var l10 = new TreeMap<String, List<String>>();
        var seen = new TreeMap<String, List<String>>();
        int samLines = 0;

        for (int k = 1; k <= TICKS; k++) {
            var both = new StringBuilder();
            for (String word : words) {
                Tick t = runs.get(word).get(k - 1);
                Cell c = t.cells().get(want.drive());
                both.append(" || ").append(word).append(": level ").append(f4(c.level())).append(", line ").append(c.show()).append(", ").append(t.counts());
                out(file, tag + " tick " + k + " " + word + " detail", "levels " + t.levels() + " | proposals " + t.allProposals() + " | registered " + t.registered()
                        + " | " + t.event());
                out(file, tag + " tick " + k + " " + word + " goal block", t.raw());
                double dw = t.driveWeight();
                for (String drive : DRIVES) {
                    Cell cell = t.cells().get(drive);
                    String key = word + " " + drive;
                    String expected = f2(cell.level() * dw);
                    // L1
                    if (cell.own() != 1) {add(l1, key + " lines=" + cell.own() + " (all tagged " + cell.tagged() + ")", "tick " + k);}
                    // L2
                    Line line = cell.line();
                    if (line == null) {
                        add(l2, key + " no single line", "tick " + k);
                    } else if (!f2(line.number()).equals(expected)) {
                        add(l2, key, "tick " + k + " '" + line.text() + "' prints " + f2(line.number()) + ", level " + f4(cell.level()) + " x " + dw + " = " + expected);
                    }
                    // L3
                    if (k > 1) {
                        Cell prev = runs.get(word).get(k - 2).cells().get(drive);
                        if (cell.level() > prev.level()) {
                            if (line == null || prev.line() == null) {
                                add(l3skipped, key, "tick " + (k - 1) + "->" + k);
                            } else if (line.number() < prev.line().number()) {
                                add(l3, key, "tick " + (k - 1) + "->" + k + " level " + f4(prev.level()) + "->" + f4(cell.level()) + " printed "
                                        + f2(prev.line().number()) + "->" + f2(line.number()));
                            }
                        }
                    }
                    // L4
                    if (t.proposals().containsKey(drive) && (cell.mapper().size() != 1 || !cell.seeded().isEmpty())) {
                        add(l4, key, "tick " + k + " proposal " + mapperGoal(drive) + "@" + f4(t.proposals().get(drive)) + " but " + cell.show());
                    }
                    // L7
                    if (f4(cell.level()).equals("0.0000")) {
                        add(l7seen, key, "tick " + k + ": " + cell.show());
                        if (line == null || !f2(line.number()).equals("0.00")) {add(l7, key, "tick " + k + ": " + cell.show());}
                    }
                    // seen, no verdict: a seeded line with a label or a reminder count; other tagged lines that are not the model's goal
                    String phrase = DRIVE_TEXT.get(drive);
                    for (String raw : t.raw()) {
                        if (raw.contains(phrase) && (raw.contains("(reminded") || !raw.startsWith("- " + phrase))) {add(seen, "seeded line with label or reminder", word + " tick " + k + " " + raw);}
                    }
                    for (Line o : cell.other()) {
                        if (!o.text().equals(SAM)) {add(seen, "other tagged line", word + " tick " + k + " " + o);}
                    }
                }
                // L10 (a): the scripted model's own goal
                for (Line l : t.parsed()) {
                    if (l.text().equals(SAM)) {
                        samLines++;
                        if (!"affiliation".equals(l.drive()) || !f2(l.number()).equals("0.40")) {add(l10, word, "tick " + k + " " + l);}
                    }
                }
                // seen, no verdict: order of the block
                for (int i = 1; i < t.parsed().size(); i++) {
                    if (t.parsed().get(i).number() > t.parsed().get(i - 1).number()) {add(seen, "block not in descending order", word + " tick " + k);}
                }
                if (t.parsed().size() != t.raw().size()) {add(seen, "raw lines the parser did not read", word + " tick " + k + " " + t.raw());}
            }
            out(file, tag + " tick " + k, both.substring(4));
        }

        // L6: tick 1, the last appraisal call (as V4).
        for (String word : words) {
            Tick t = runs.get(word).get(0);
            out(file, tag + " L6 tick 1 concern list " + word, t.concerns() + " (appraisal calls in the tick: " + t.concernCalls().size() + ")");
            if (t.concerns() == null) {
                add(l6, word, "no appraisal call at tick 1");
                continue;
            }
            for (var e : DRIVE_TEXT.entrySet()) {
                if (!t.concerns().contains(e.getValue())) {add(l6, word, e.getKey() + " goal is not a concern");}
            }
        }

        // L5: first proposal ticks and intensities against section 20.
        var l5 = new TreeMap<String, List<String>>();
        boolean restated = L5_TICKS_31.containsKey(want);
        String record = restated ? "section 31.4" : "section 20";
        int[] expectedTicks = restated ? L5_TICKS_31.get(want) : L5_TICKS.get(want);
        if (restated) {
            out(file, tag + " L5 record", "compared against section 31.4; section 20 had first ticks "
                    + java.util.Arrays.toString(L5_TICKS.get(want)) + " and printed " + L5_PRINTED.get(want));
        }
        var firsts = new ArrayList<String>();
        for (int w = 0; w < 2; w++) {
            String word = words.get(w);
            var ticks = runs.get(word);
            int first = ticks.stream().filter(t -> t.proposals().containsKey(want.drive())).mapToInt(Tick::tick).findFirst().orElse(-1);
            firsts.add(first < 0 ? "never" : "tick " + first);
            if (first != expectedTicks[w]) {add(l5, word, "first proposal tick " + first + ", " + record + " has tick " + expectedTicks[w]);}
            var intensities = ticks.stream().map(t -> t.proposals().get(want.drive())).map(v -> v == null ? "-" : f4(v)).toList();
            var printed = ticks.stream().filter(t -> t.proposals().containsKey(want.drive())).map(t -> f2(t.proposals().get(want.drive()) * t.driveWeight())).toList();
            out(file, tag + " L5 " + word + " mapper proposal intensity per tick", intensities + " | x drive weight, from the first proposal: " + printed
                    + " | levels " + ticks.stream().map(t -> f4(t.cells().get(want.drive()).level())).toList());
            if (L5_PRINTED.containsKey(want)) {
                var recorded = (restated ? L5_PRINTED_31 : L5_PRINTED).get(want).get(w);
                if (!printed.equals(recorded)) {add(l5, word, "intensity x drive weight " + printed + ", " + record + " printed " + recorded);}
            }
        }

        // L2, reported with it: where the levels of the two characters differ, do the printed numbers differ.
        var differ = new ArrayList<String>();
        for (int k = 1; k <= TICKS; k++) {
            Cell a = runs.get(want.first()).get(k - 1).cells().get(want.drive()), b = runs.get(want.second()).get(k - 1).cells().get(want.drive());
            if (a.level() != b.level()) {
                String pa = a.line() == null ? "none" : f2(a.line().number()), pb = b.line() == null ? "none" : f2(b.line().number());
                differ.add(k + ":" + pa + "/" + pb + (pa.equals(pb) ? " (same print)" : ""));
            }
        }
        out(file, tag + " L2 ticks where the two levels differ, printed number of the want " + want.first() + "/" + want.second(), differ);
        out(file, tag + " L3 level rose but a tick had no single line (not judged)", l3skipped);
        out(file, tag + " L7 cells at level 0.0000", l7seen);
        out(file, tag + " L10a lines of the scripted model's goal seen", samLines);
        out(file, tag + " seen, no verdict", seen);

        String verdict = "L1 " + verdict(l1) + "; L2 " + verdict(l2) + "; L3 " + verdict(l3) + "; L4 " + verdict(l4)
                         + "; L5 " + verdict(l5) + " (first proposal " + String.join(" / ", firsts) + ")"
                         + "; L6 " + verdict(l6)
                         + "; L7 " + (l7seen.isEmpty() ? "not shown (no cell at level 0.0000)" : verdict(l7))
                         + "; L10a " + (samLines == 0 ? "not shown (the model's goal line was never printed)" : verdict(l10));
        out(file, tag + " VERDICT", verdict);
        return verdict;
    }

    /** Both assembly paths; a verdict that reads FAILED fails the method and stays failed (observables 11.3). */
    static void census(String file, Want want) {
        fresh(file);
        var seen = new TreeMap<String, String>();
        for (FlowHost.Path path : FlowHost.Path.values()) {seen.put(path.name(), judge(file, want, path));}
        out(file, "L " + want + " SEEN", seen);
        assertThat(seen.toString()).as("Kc " + want).doesNotContain("FAILED");
    }

    @Test
    void l_affiliation() {census("l_affiliation", AFFILIATION);}

    @Test
    void l_curiosity() {census("l_curiosity", CURIOSITY);}

    @Test
    void l_autonomySemi() {census("l_autonomySemi", AUTONOMY_SEMI);}

    @Test
    void l_autonomyDirected() {census("l_autonomyDirected", AUTONOMY_DIRECTED);}

    // ------------------------------------------------------------------ L8: save, restore, fork (as V6)

    static String sig(Tick t) {return t.raw() + " levels " + t.levels() + " proposals " + t.allProposals() + " nodes " + t.goalNodes();}

    static String l8(String file, Want want, String word) {
        var a = MotiveSeededGoalPredictionsTest.open(want, word, Candidate.SA, FlowHost.Path.FACTORY);
        for (int k = 1; k <= 5; k++) {tick(a, k);}
        var save = MotiveRoadRepairTest.world(a).capture();
        String json = PsycheJson.write(save);
        var restored = MotiveSeededGoalPredictionsTest.open(want, word, Candidate.SA, FlowHost.Path.FACTORY);
        MotiveRoadRepairTest.world(restored).restore(PsycheJson.read(json));
        var fork = MotiveSeededGoalPredictionsTest.open(want, word, Candidate.SA, FlowHost.Path.FACTORY);
        MotiveRoadRepairTest.world(fork).restore(save);
        String tag = "L8 " + want + " " + word;
        for (int k = 6; k <= TICKS; k++) {
            Tick ta = tick(a, k), tb = tick(restored, k), tc = tick(fork, k);
            out(file, tag + " tick " + k + " parent", ta.levels() + " | " + ta.counts() + " | " + ta.raw());
            out(file, tag + " tick " + k + " restored", tb.levels() + " | " + tb.counts() + " | " + tb.raw());
            out(file, tag + " tick " + k + " fork", tc.levels() + " | " + tc.counts() + " | " + tc.raw());
            if (!sig(ta).equals(sig(tb))) {return "FAILED: restored differs at tick " + k + ": " + MotiveReaderSafetyTest.firstDifference(sig(ta), sig(tb));}
            if (!sig(ta).equals(sig(tc))) {return "FAILED: fork differs at tick " + k + ": " + MotiveReaderSafetyTest.firstDifference(sig(ta), sig(tc));}
        }
        return "held";
    }

    @Test
    void l8_saveRestoreFork_affiliation() {
        String file = "l8_saveRestoreFork_affiliation";
        fresh(file);
        var seen = new TreeMap<String, String>();
        for (String word : List.of(AFFILIATION.first(), AFFILIATION.second())) {seen.put(word, l8(file, AFFILIATION, word));}
        out(file, "L8 affiliation SEEN", seen);
        assertThat(seen.toString()).doesNotContain("FAILED");
    }

    // ------------------------------------------------------------------ L10 (b), (c): affinity goals, a registered goal

    static final String AFFINITY_PREFIX = "Explore and grow in ";

    static Host openWithAffinities(Want want, String word, FlowHost.Path path, boolean aim) {
        var lines = EnumSet.of(DriveAxis.AFFILIATION, DriveAxis.COMPETENCE, want.axis());
        var affinities = List.of(new SeededAffinity(GoalCarrier.ALPHA, null, 0.8, null), new SeededAffinity(GoalCarrier.BRAVO, null, 0.6, null));
        var carrier = GoalCarrier.create(path, MotiveCandidate.c0(), Arm.S0, List.of(new Agent("W", want.descriptor(word), affinities)),
                                         MotiveRoadRepairTest.mapper(lines), host -> {}, null);
        var h = withBridge(carrier.host);
        if (aim) {h.core.goals().registerGoals("W", TENANT, List.of(MotiveReaderSafetyTest.AIM));}
        double threshold = (h.beans.has(GoalProposalConfig.class) ? h.beans.get(GoalProposalConfig.class) : GoalProposalConfig.defaults()).proposalThreshold();
        return new Host(carrier, h, want, Repair.R0, threshold);
    }

    static String l10(String file, FlowHost.Path path, boolean aim) {
        Want want = AFFILIATION;
        var host = openWithAffinities(want, want.first(), path, aim);
        String tag = "L10 " + path + (aim ? " with aim-g registered" : "");
        var failures = new TreeMap<String, List<String>>();
        int affinityLines = 0, samLines = 0;
        for (int k = 1; k <= TICKS; k++) {
            Tick t = tick(host, k);
            double dw = t.driveWeight();
            out(file, tag + " tick " + k, "levels " + t.levels() + " | " + t.counts() + " | proposals " + t.allProposals() + " | registered " + t.registered());
            out(file, tag + " tick " + k + " goal block", t.raw());
            out(file, tag + " tick " + k + " affinity nodes", host.carrier().nodes("W"));
            if (aim) {out(file, tag + " tick " + k + " autonomy want", t.cells().get("autonomy").show() + " at level " + f4(t.cells().get("autonomy").level()));}
            for (int i = 0; i < t.parsed().size(); i++) {
                Line l = t.parsed().get(i);
                if (l.text().startsWith(AFFINITY_PREFIX)) {
                    affinityLines++;
                    String domain = l.text().substring(AFFINITY_PREFIX.length());
                    var node = host.carrier().affinityGoal("W", domain);
                    double priority = 0.5;
                    if (node != null && node.properties().get("priority") != null) {
                        try {
                            priority = Double.parseDouble(node.properties().get("priority"));
                        } catch (NumberFormatException e) {
                            priority = 0.5;
                        }
                    }
                    String expected = f2(priority * (1 - dw));
                    String raw = t.raw().get(i);
                    if (node == null) {add(failures, domain, "tick " + k + " line with no affinity node: " + raw);}
                    if (l.drive() != null) {add(failures, domain, "tick " + k + " has a drive tag: " + raw);}
                    if (!f2(l.number()).equals(expected)) {add(failures, domain, "tick " + k + " prints " + f2(l.number()) + ", priority " + priority + " x (1 - " + dw + ") = " + expected);}
                    if (!raw.endsWith(" [priority: " + expected + "]")) {add(failures, domain, "tick " + k + " wording: " + raw);}
                }
                if (l.text().equals(SAM)) {
                    samLines++;
                    if (!"affiliation".equals(l.drive()) || !f2(l.number()).equals("0.40") || !t.raw().get(i).equals("- " + SAM + " [priority: 0.40, drive: affiliation]")) {
                        add(failures, "model goal", "tick " + k + " " + t.raw().get(i));
                    }
                }
            }
        }
        out(file, tag + " affinity lines seen / model goal lines seen", affinityLines + " / " + samLines);
        String verdict = affinityLines == 0 ? "not shown (no affinity line at any tick)" + (failures.isEmpty() ? "" : " " + verdict(failures))
                : samLines == 0 ? "affinity " + verdict(failures) + "; model goal not shown" : verdict(failures);
        out(file, tag + " VERDICT", verdict);
        return verdict;
    }

    @Test
    void l10_affinityGoalsAndTheModelsGoalUnchanged() {
        String file = "l10";
        fresh(file);
        var seen = new TreeMap<String, String>();
        for (FlowHost.Path path : FlowHost.Path.values()) {seen.put(path.name(), l10(file, path, false));}
        out(file, "L10 SEEN", seen);
        assertThat(seen.toString()).doesNotContain("FAILED").doesNotContain("not shown");
    }

    /** L10 (c): reported, no verdict on the autonomy want; the affinity and model goal lines are judged as in (b). */
    @Test
    void l10c_withARegisteredGoal() {
        String file = "l10c";
        fresh(file);
        var seen = new TreeMap<String, String>();
        for (FlowHost.Path path : FlowHost.Path.values()) {seen.put(path.name(), l10(file, path, true));}
        out(file, "L10c SEEN", seen);
        assertThat(seen.toString()).doesNotContain("FAILED");
    }
}
