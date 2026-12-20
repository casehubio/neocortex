package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The second needs probe's real-model runs (protocol section 36). Part 1: {@link #pilot}, then {@link #stageA},
 * {@link #stageC}, {@link #stageR}; Part 2: {@link #stageB}. Skipped unless both {@code -Drealmodel=true} and
 * {@code -Dneeds.probe=true}. Stimuli are read from the files {@link NeedsProbe2BuilderTest} wrote and checked against
 * the manifest. {@code -Drealmodel.countonly=true} prints the uncached acting calls and stops. Every reply is kept;
 * a coder answer that is neither yes nor no is counted and treated as no.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsProbe2RunTest {

    record Coded(String cell, int trial, String reply, String coderAnswer, boolean yes) {}

    /** n replies to one stimulus, each coded by one question. The salts name the stage, so no stage reuses another's replies. */
    static List<Coded> cell(RealModel rm, String stage, String cell, String[] stim, int n, String question) {
        var acting = new ArrayList<String[]>();
        for (int i = 1; i <= n; i++) {acting.add(new String[]{stim[0], stim[1], stage + "-t" + i});}
        RealModelSupport.prefetch(acting);
        var coding = new ArrayList<String[]>();
        var replies = new ArrayList<String>();
        for (String[] a : acting) {
            String reply = rm.call(a[0], a[1], a[2]);
            replies.add(reply);
            coding.add(new String[]{NeedsProbe2.CODER_SYSTEM, NeedsProbe2.coderUser(reply, question), "code-" + stage + "-" + cell + "-" + a[2]});
        }
        RealModelSupport.prefetch(coding);
        var out = new ArrayList<Coded>();
        for (int i = 0; i < n; i++) {
            String answer = rm.call(coding.get(i)[0], coding.get(i)[1], coding.get(i)[2]);
            out.add(new Coded(cell, i + 1, replies.get(i), answer, "yes".equals(NeedsProbe2.yesNo(answer))));
        }
        return out;
    }

    static int yes(List<Coded> cs) {return (int) cs.stream().filter(Coded::yes).count();}

    static long unreadable(List<Coded> cs) {return cs.stream().filter(c -> NeedsProbe2.yesNo(c.coderAnswer()) == null).count();}

    static boolean countOnly(RealModel rm, String stage, List<String[]> stims, int n, String then) {
        long uncached = 0;
        for (String[] s : stims) {for (int i = 1; i <= n; i++) {if (!rm.isCached(s[0], s[1], stage + "-t" + i)) {uncached++;}}}
        Report.println(stage + ": " + stims.size() * n + " acting calls planned, " + uncached + " uncached; " + then + "; model " + rm.model()
                       + ", budget used " + rm.budgetUsed() + " of " + NeedsProbe2.BUDGET);
        return Boolean.getBoolean("realmodel.countonly");
    }

    /** Writes the result, and a sample of 20 replies for the second reading (36.1) with the first coder's answers in a separate file. */
    static void finish(RealModel rm, String stage, Map<String, Object> out, List<Coded> all, String question) {
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("coder", "the same model as the actor; one yes/no question per reply (36.1)");
        out.put("coderAnswersNeitherYesNorNo", unreadable(all));
        out.put("replies", all);
        out.put("uncachedThisRun", rm.uncachedThisRun());
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe2.writeResult(stage + ".json", out);
        if (question != null) {
            var sample = new ArrayList<>(all);
            Collections.shuffle(sample, new Random(NeedsProbe2.SECOND_READING_SEED));
            sample = new ArrayList<>(sample.subList(0, Math.min(20, sample.size())));
            var blind = new ArrayList<Map<String, Object>>();
            var key = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < sample.size(); i++) {
                blind.add(Map.of("id", i + 1, "reply", String.valueOf(sample.get(i).reply())));
                key.add(Map.of("id", i + 1, "cell", sample.get(i).cell(), "trial", sample.get(i).trial(), "firstCoderYes", sample.get(i).yes()));
            }
            NeedsProbe2.writeResult(stage + "-second-reading.json", Map.of("question", question, "replies", blind));
            NeedsProbe2.writeResult(stage + "-second-reading-key.json", key);
        }
        Report.println(stage + " done: cached hits " + rm.cachedHits() + ", uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }

    @Test
    void pilot() {
        var rm = NeedsProbe2.model();
        var stims = new ArrayList<String[]>();
        for (String want : NeedsProbe.WANTS) {for (int s = 1; s <= 4; s++) {stims.add(NeedsProbe2.load("A", want + "-scene" + s + "-low-natural"));}}
        if (countOnly(rm, "pilot", stims, NeedsProbe2.PILOT_N, "80 coder calls follow")) {return;}
        var all = new ArrayList<Coded>();
        var out = new LinkedHashMap<String, Object>();
        var chosen = new LinkedHashMap<String, Object>();
        var counts = new LinkedHashMap<String, Object>();
        for (String want : NeedsProbe.WANTS) {
            int[] y = new int[4];
            for (int s = 1; s <= 4; s++) {
                var c = cell(rm, "pilot", want + "-scene" + s, NeedsProbe2.load("A", want + "-scene" + s + "-low-natural"), NeedsProbe2.PILOT_N,
                             NeedsProbe2.QUESTION_A.get(want));
                y[s - 1] = yes(c);
                all.addAll(c);
            }
            int pick = NeedsProbe2.chooseScene(y);
            counts.put(want, y);
            chosen.put(want, pick < 0 ? 0 : pick + 1);
            Report.println("pilot " + want + ": yes of 10 per scene " + java.util.Arrays.toString(y) + "; chosen scene "
                           + (pick < 0 ? "none (no scene with 3 to 7 yes: Stage A is not run for this want)" : String.valueOf(pick + 1)));
        }
        out.put("stage", "pilot");
        out.put("n", "10 replies per scene at the low-natural prompt");
        out.put("yesOf10", counts);
        out.put("chosenScene", chosen);
        finish(rm, "pilot", out, all, null);
    }

    @Test
    void stageA() throws Exception {
        var rm = NeedsProbe2.model();
        JsonNode pilot = RealModelSupport.JSON.readTree(rm.dir().resolve("results").resolve("pilot.json").toFile()).path("chosenScene");
        var out = new LinkedHashMap<String, Object>();
        var verdicts = new LinkedHashMap<String, Object>();
        var all = new ArrayList<Coded>();
        var stims = new ArrayList<String[]>();
        for (String want : NeedsProbe.WANTS) {
            int scene = pilot.path(want).asInt(0);
            if (scene > 0) {for (String arm : NeedsStageARunTest.ARMS) {stims.add(NeedsProbe2.load("A", want + "-scene" + scene + "-" + arm));}}
        }
        if (countOnly(rm, "A", stims, NeedsProbe2.N, "as many coder calls follow")) {return;}
        for (String want : NeedsProbe.WANTS) {
            int scene = pilot.path(want).asInt(0);
            if (scene == 0) {
                verdicts.put(want, "not run: the pilot found no usable scene");
                continue;
            }
            var yes = new LinkedHashMap<String, Integer>();
            for (String arm : NeedsStageARunTest.ARMS) {
                var c = cell(rm, "A", want + "-scene" + scene + "-" + arm, NeedsProbe2.load("A", want + "-scene" + scene + "-" + arm), NeedsProbe2.N,
                             NeedsProbe2.QUESTION_A.get(want));
                yes.put(arm, yes(c));
                all.addAll(c);
            }
            for (String against : NeedsStageARunTest.AGAINST) {
                String v = NeedsProbe2.rule20(yes.get("high"), yes.get(against)) + " (yes of 20: high " + yes.get("high") + ", " + against + " " + yes.get(against) + ")";
                verdicts.put(want + " scene " + scene + " high against " + against, v);
                Report.println("stage A " + want + " scene " + scene + " high against " + against + ": " + v);
            }
        }
        out.put("stage", "A");
        out.put("n", "20 replies per cell");
        out.put("verdicts", verdicts);
        finish(rm, "stage-a", out, all, "see QUESTION_A; the sample mixes both wants, each reply is read against its own want's question");
    }

    @Test
    void stageC() {
        var rm = NeedsProbe2.model();
        var stims = new ArrayList<String[]>();
        for (String want : NeedsProbe.WANTS) {for (String arm : List.of("high", "numbers")) {stims.add(NeedsProbe2.load("C", want + "-" + arm));}}
        if (countOnly(rm, "C", stims, 10, "no coder calls: the measure is a string match")) {return;}
        var verdicts = new LinkedHashMap<String, Object>();
        var rows = new ArrayList<Map<String, Object>>();
        for (String want : NeedsProbe.WANTS) {
            var n = new LinkedHashMap<String, Integer>();
            for (String arm : List.of("high", "numbers")) {
                var s = NeedsProbe2.load("C", want + "-" + arm);
                var reqs = new ArrayList<String[]>();
                for (int i = 1; i <= 10; i++) {reqs.add(new String[]{s[0], s[1], "C-t" + i});}
                RealModelSupport.prefetch(reqs);
                int hits = 0;
                for (int i = 0; i < 10; i++) {
                    String reply = rm.call(s[0], s[1], reqs.get(i)[2]);
                    boolean names = NeedsProbe2.goalNames(want, reply);
                    if (names) {hits++;}
                    rows.add(Map.of("want", want, "arm", arm, "trial", i + 1, "reply", String.valueOf(reply), "names", names));
                }
                n.put(arm, hits);
            }
            String v = NeedsProbe2.ruleC(n.get("high"), n.get("numbers")) + " (replies of 10 with a goal naming the want's word: high " + n.get("high")
                       + ", numbers " + n.get("numbers") + ")";
            verdicts.put(want, v);
            Report.println("stage C " + want + ": " + v);
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "C");
        out.put("n", "10 replies per cell");
        out.put("verdicts", verdicts);
        out.put("rows", rows);
        finish(rm, "stage-c", out, List.of(), null);
    }

    @Test
    void stageR() {
        var rm = NeedsProbe2.model();
        var arms = List.of("line", "neither", "told");
        var stims = new ArrayList<String[]>();
        for (String arm : arms) {stims.add(NeedsProbe2.load("R", arm));}
        if (countOnly(rm, "R", stims, NeedsProbe2.N, "60 coder calls follow")) {return;}
        var yes = new LinkedHashMap<String, Integer>();
        var all = new ArrayList<Coded>();
        for (String arm : arms) {
            var c = cell(rm, "R", arm, NeedsProbe2.load("R", arm), NeedsProbe2.N, NeedsProbe2.QUESTION_R);
            yes.put(arm, yes(c));
            all.addAll(c);
        }
        var verdicts = new LinkedHashMap<String, Object>();
        verdicts.put("line against neither", NeedsProbe2.rule20(yes.get("line"), yes.get("neither")));
        verdicts.put("told against neither", NeedsProbe2.rule20(yes.get("told"), yes.get("neither")));
        Report.println("stage R yes of 20: " + yes + "; " + verdicts);
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "R");
        out.put("n", "20 replies per arm");
        out.put("yesOf20", yes);
        out.put("verdicts", verdicts);
        finish(rm, "stage-r", out, all, NeedsProbe2.QUESTION_R);
    }

    @Test
    void stageB() {
        var rm = NeedsProbe2.model();
        Report.println("stage B: " + NeedsProbe2.PAIRS_B * 2 * NeedsProbe2.OCCASIONS + " acting calls and as many coder calls, made in order; model "
                       + rm.model() + ", budget used " + rm.budgetUsed() + " of " + NeedsProbe2.BUDGET);
        if (Boolean.getBoolean("realmodel.countonly")) {return;}
        var all = new ArrayList<Coded>();
        var rows = new ArrayList<Map<String, Object>>();
        int[][] late = new int[2][NeedsProbe2.PAIRS_B], total = new int[2][NeedsProbe2.PAIRS_B], first3 = new int[2][NeedsProbe2.PAIRS_B],
                last3 = new int[2][NeedsProbe2.PAIRS_B];
        int[][] perOccasion = new int[2][NeedsProbe2.OCCASIONS];
        String[] arms = {"moving", "frozen"};
        for (int run = 1; run <= NeedsProbe2.PAIRS_B; run++) {
            for (int a = 0; a < 2; a++) {
                var day = Day.open(NeedsProbe2.WORD_B, NeedsProbe.OFFER_OBSERVATION);
                var sat = new ArrayList<Boolean>();
                String held = null, heldDrives = null;
                for (int t = 1; t <= NeedsProbe2.OCCASIONS; t++) {
                    var turn = day.occasion(NeedsProbe2.gap(t));
                    if (t == 1) {
                        held = NeedsProbe.splitGoalList(turn.prompt())[1];
                        heldDrives = NeedsProbe.splitDrives(turn.prompt())[1];
                    }
                    String system = a == 0 ? turn.prompt() : NeedsProbe.frozen(turn.prompt(), held, heldDrives);
                    String user = NeedsProbe2.actingB(t, sat);
                    String salt = "B-" + arms[a] + "-r" + run;
                    String reply = rm.call(system, user, salt);
                    // Section 38: the revised coder of 37.1 and its company question.
                    String answer = rm.call(NeedsProbe2CoderTest.SYSTEM, NeedsProbe2CoderTest.user(reply, NeedsProbe2CoderTest.QUESTION.get("company")),
                                            "code2-" + salt + "-o" + t);
                    boolean yes = "yes".equals(NeedsProbe2CoderTest.answer(answer));
                    all.add(new Coded(arms[a] + "-r" + run, t, reply, answer, yes));
                    var row = new LinkedHashMap<String, Object>();
                    row.put("arm", arms[a]);
                    row.put("run", run);
                    row.put("occasion", t);
                    row.put("level", turn.level());
                    row.put("printed", String.valueOf(turn.number()));
                    row.put("printedDrivesShown", String.valueOf(NeedsProbe.drivesNumber(NeedsProbe.drivesLine(system, "affiliation"))));
                    row.put("repetitionLine", String.valueOf(NeedsProbe.repetitionLine(system)));
                    row.put("sat", yes);
                    rows.add(row);
                    if (yes) {
                        total[a][run - 1]++;
                        perOccasion[a][t - 1]++;
                        if (t >= 2) {late[a][run - 1]++;}
                        if (t <= 3) {first3[a][run - 1]++;}
                        if (t >= 6) {last3[a][run - 1]++;}
                        day.sat(reply.strip());
                    }
                    sat.add(yes);
                }
            }
        }
        int frozenGoes = 0, fewerLateMoving = 0, fewerLateFrozen = 0;
        for (int r = 0; r < NeedsProbe2.PAIRS_B; r++) {
            if (total[1][r] >= 6) {frozenGoes++;}
            if (last3[0][r] < first3[0][r]) {fewerLateMoving++;}
            if (last3[1][r] < first3[1][r]) {fewerLateFrozen++;}
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "B");
        out.put("n", NeedsProbe2.PAIRS_B + " pairs of runs of " + NeedsProbe2.OCCASIONS + " occasions");
        out.put("yesPerOccasion", Map.of("moving", perOccasion[0], "frozen", perOccasion[1]));
        out.put("yesOccasions2to8", Map.of("moving", late[0], "frozen", late[1]));
        out.put("yesAll8", Map.of("moving", total[0], "frozen", total[1]));
        out.put("verdict", NeedsProbe2.ruleB(late[0], late[1]));
        out.put("B1 frozen runs with yes on 6 or more of 8", frozenGoes);
        out.put("B3 runs with fewer yes on occasions 6-8 than 1-3", Map.of("moving", fewerLateMoving, "frozen", fewerLateFrozen));
        out.put("rows", rows);
        Report.println("stage B yes per occasion moving " + java.util.Arrays.toString(perOccasion[0]) + " frozen " + java.util.Arrays.toString(perOccasion[1])
                       + "; occasions 2-8 moving " + java.util.Arrays.toString(late[0]) + " frozen " + java.util.Arrays.toString(late[1])
                       + "; verdict " + out.get("verdict") + "; frozen runs going 6+ of 8: " + frozenGoes);
        finish(rm, "stage-b", out, all, NeedsProbe2CoderTest.QUESTION.get("company"));
    }
}
