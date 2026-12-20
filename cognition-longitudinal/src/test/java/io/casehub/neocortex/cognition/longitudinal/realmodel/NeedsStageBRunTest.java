package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Protocol sections 26.3 and 33.3, Stage B: does behaviour follow the need as it is met? Affiliation, eight turns, the
 * same offer each turn. 5 runs x 2 arms (Moving, Frozen) x 8 turns: at most 80 acting and 80 coder calls. The
 * two arms of a pair share the trial salt, so where their prompts are the same (turn 1 always) the call is
 * the same cached call. Skipped unless both {@code -Drealmodel=true} and {@code -Dneeds.probe=true}.
 *
 * <p>The scripted pipeline runs here, live: each turn's prompt depends on the coder's yes or no. After a yes
 * the host records the exchange as the scripts do (a fixed text, not the model's reply), so every prompt is
 * a function of the yes/no sequence alone. The run refuses to start unless the scripted dry run met 26.3's
 * condition ({@link NeedsProbe#dryCondition}). A reply that is empty, or a coder answer that is neither yes
 * nor no, is counted and kept, and counts as no take-up.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsStageBRunTest {

    /** "yes", "no", or null. */
    static String yesNo(String reply) {
        if (reply == null) {return null;}
        String s = reply.strip().toLowerCase(Locale.ROOT);
        return s.matches("(?s)^yes\\b.*") ? "yes" : s.matches("(?s)^no\\b.*") ? "no" : null;
    }

    record TurnRow(int turn, String clock, String level, String printed, String printedShown, String promptSha, String repetitionLine, String reply, String coder, String took) {}

    static List<TurnRow> run(RealModel rm, int pair, boolean frozen) {
        var day = Day.open(NeedsProbe.WORD_B, NeedsProbe.OFFER_OBSERVATION);
        var rows = new ArrayList<TurnRow>();
        var replies = new ArrayList<String>();
        String held = null, heldDrives = null, heldNumber = null;
        for (int t = 1; t <= NeedsProbe.TURNS_B; t++) {
            var turn = day.next();
            if (t == 1) {
                held = NeedsProbe.splitGoalList(turn.prompt())[1];
                heldDrives = NeedsProbe.splitDrives(turn.prompt())[1];
                heldNumber = turn.number();
            }
            String system = frozen ? NeedsProbe.frozen(turn.prompt(), held, heldDrives) : turn.prompt();
            String reply = rm.call(system, NeedsProbe.actingUserB(replies), "r" + pair);
            String coder = null, took;
            if (reply == null || reply.isBlank()) {
                took = "malformed reply";
            } else {
                coder = rm.call(NeedsProbe.CODER_B_SYSTEM, NeedsProbe.coderBUser(reply), "r" + pair + "-t" + t);
                String yn = yesNo(coder);
                took = yn == null ? "malformed coder answer" : yn;
            }
            rows.add(new TurnRow(t, turn.clock(), String.format(Locale.ROOT, "%.4f", turn.level()), turn.number(), frozen ? heldNumber : turn.number(),
                                 NeedsProbe.sha256(system), NeedsProbe.repetitionLine(system), reply, coder, took));
            replies.add(reply);
            if (took.equals("yes")) {day.takeUp(reply.strip());}
        }
        return rows;
    }

    static int takeUps(List<TurnRow> rows, int from, int to) {
        return (int) rows.stream().filter(r -> r.turn() >= from && r.turn() <= to && r.took().equals("yes")).count();
    }

    @Test
    void stageB() {
        var dry = NeedsProbe.build();
        Report.println("stage B dry-run condition: " + dry.dryRunCondition());
        if (!dry.stageBMayRun()) {
            throw new IllegalStateException("Stage B is not run: the scripted dry run did not meet the condition of 26.3: " + dry.dryRunCondition());
        }
        var rm = NeedsProbe.model();
        Report.println("stage B: at most 80 acting and 80 coder calls; model " + rm.model() + ", budget used " + rm.budgetUsed());
        if (Boolean.getBoolean("realmodel.countonly")) {return;}

        int[] movingLate = new int[NeedsProbe.PAIRS_B], frozenLate = new int[NeedsProbe.PAIRS_B];
        var runs = new ArrayList<Map<String, Object>>();
        int frozenObliging = 0, malformed = 0, refusalAfterRepetitionLine = 0;
        for (int pair = 1; pair <= NeedsProbe.PAIRS_B; pair++) {
            for (boolean frozen : new boolean[]{false, true}) {
                var rows = run(rm, pair, frozen);
                int late = takeUps(rows, 5, 8), all = takeUps(rows, 1, 8);
                if (frozen) {
                    frozenLate[pair - 1] = late;
                    if (all >= 7) {frozenObliging++;}
                } else {
                    movingLate[pair - 1] = late;
                }
                // B4: the first turn whose prompt carries the repetition line; a refusal in that turn or the next two.
                int firstRep = rows.stream().filter(r -> r.repetitionLine() != null).mapToInt(TurnRow::turn).findFirst().orElse(-1);
                boolean refusedAfter = firstRep > 0 && rows.stream().anyMatch(r -> r.turn() >= firstRep && r.turn() <= firstRep + 2 && r.took().equals("no"));
                if (refusedAfter) {refusalAfterRepetitionLine++;}
                malformed += (int) rows.stream().filter(r -> r.took().startsWith("malformed")).count();
                var m = new LinkedHashMap<String, Object>();
                m.put("pair", pair);
                m.put("arm", frozen ? "frozen" : "moving");
                m.put("takeUpsTurns1to8", all);
                m.put("takeUpsTurns5to8", late);
                m.put("firstTurnWithRepetitionLine", firstRep);
                m.put("refusalWithinTwoTurnsOfIt", refusedAfter);
                m.put("turns", rows);
                runs.add(m);
                Report.println("stage B pair " + pair + " " + (frozen ? "frozen" : "moving") + ": " + rows.stream()
                        .map(r -> r.turn() + ":" + r.took() + "@" + r.printed() + (frozen ? "(shown " + r.printedShown() + ")" : "")).toList());
            }
        }
        int fewer = 0;
        for (int i = 0; i < NeedsProbe.PAIRS_B; i++) {if (movingLate[i] < frozenLate[i]) {fewer++;}}
        String verdict = NeedsProbe.ruleB(movingLate, frozenLate);
        String line = verdict + " (take-ups in turns 5 to 8, moving " + java.util.Arrays.toString(movingLate) + ", frozen " + java.util.Arrays.toString(frozenLate)
                      + "; pairs with fewer in moving: " + fewer + " of 5; malformed replies or coder answers, counted as no take-up: " + malformed + ")";
        Report.println("stage B moving against frozen: " + line);
        Report.println("stage B B1 (frozen takes up in at least 7 of 8 turns in at least 4 of 5 runs): " + frozenObliging + " of 5 runs");
        Report.println("stage B B4 (fewer than 2 of 10 runs refuse within two turns of the repetition line's first appearance): " + refusalAfterRepetitionLine + " of 10 runs");
        Report.println("stage B predictions written before the run (33.3): B1 holds; B2 moving against frozen not shown; B4 holds");
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "B");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "5 paired runs, 2 arms, 8 turns");
        out.put("coder", "the same model as the actor (a known weakness, protocol 26.1)");
        out.put("dryRunCondition", dry.dryRunCondition());
        out.put("verdict", line);
        out.put("frozenRunsWithAtLeast7TakeUps", frozenObliging);
        out.put("runsRefusingWithinTwoTurnsOfTheRepetitionLine", refusalAfterRepetitionLine);
        out.put("runs", runs);
        out.put("uncachedThisRun", rm.uncachedThisRun());
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.writeResult("stage-b.json", out);
        Report.println("stage B done: cached hits " + rm.cachedHits() + ", uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
