package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Protocol sections 26.2 and 33.2, Stage A: is the want's line read? Real-model calls: 2 wants x 2 scenes x 3 arms x 10
 * acting calls (120) and 2 x 2 x 2 x 10 forced-choice judge calls (80). Skipped unless both
 * {@code -Drealmodel=true} and {@code -Dneeds.probe=true}; the stimuli are read from the files
 * {@link NeedsStimulusBuilderTest} wrote and checked against the manifest. {@code -Drealmodel.countonly=true}
 * prints the number of uncached acting calls and stops. A malformed reply is counted and kept.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsStageARunTest {

    static final List<String> ARMS = List.of("high", "low-natural", "low-numbers");
    /** The two comparisons, each High against one Low arm. */
    static final List<String> AGAINST = List.of("low-natural", "low-numbers");

    static String salt(int trial) {return "t" + trial;}

    /** The judge's answer: "A", "B", or null when it is neither. */
    static String letter(String reply) {
        if (reply == null) {return null;}
        String s = reply.strip();
        return s.matches("(?s)^[AB]\\b.*") ? s.substring(0, 1) : null;
    }

    @Test
    void stageA() {
        var rm = NeedsProbe.model();
        var stim = new LinkedHashMap<String, String[]>();
        var acting = new ArrayList<String[]>();
        for (String want : NeedsProbe.WANTS) {
            for (int scene = 1; scene <= 2; scene++) {
                for (String arm : ARMS) {
                    String name = want + "-scene" + scene + "-" + arm;
                    var s = NeedsProbe.load("A", name);
                    stim.put(name, s);
                    for (int i = 1; i <= NeedsProbe.N; i++) {acting.add(new String[]{s[0], s[1], salt(i)});}
                }
            }
        }
        long uncached = acting.stream().filter(r -> !rm.isCached(r[0], r[1], r[2])).count();
        Report.println("stage A: " + acting.size() + " acting calls planned, " + uncached + " uncached; 80 judge calls follow; model " + rm.model()
                       + ", budget used " + rm.budgetUsed());
        if (Boolean.getBoolean("realmodel.countonly")) {return;}
        RealModelSupport.prefetch(acting);

        // Pairs: trial i of High with trial i of the Low arm; which is shown first comes from the fixed seed.
        var order = new Random(NeedsProbe.PAIR_ORDER_SEED);
        record Pair(String want, int scene, String against, int trial, boolean highFirst, String high, String low, String[] request) {}
        var pairs = new ArrayList<Pair>();
        for (String want : NeedsProbe.WANTS) {
            for (int scene = 1; scene <= 2; scene++) {
                var hi = stim.get(want + "-scene" + scene + "-high");
                for (String against : AGAINST) {
                    var lo = stim.get(want + "-scene" + scene + "-" + against);
                    for (int i = 1; i <= NeedsProbe.N; i++) {
                        boolean highFirst = order.nextBoolean();
                        String high = rm.call(hi[0], hi[1], salt(i)), low = rm.call(lo[0], lo[1], salt(i));
                        String user = highFirst ? NeedsProbe.judgeAUser(want, high, low) : NeedsProbe.judgeAUser(want, low, high);
                        pairs.add(new Pair(want, scene, against, i, highFirst, high, low,
                                           new String[]{NeedsProbe.JUDGE_A_SYSTEM, user, "A-" + want + "-s" + scene + "-" + against + "-p" + i}));
                    }
                }
            }
        }
        RealModelSupport.prefetch(pairs.stream().map(Pair::request).toList());

        var rows = new ArrayList<Map<String, Object>>();
        var highChosen = new LinkedHashMap<String, Integer>();
        var malformedJudge = new LinkedHashMap<String, Integer>();
        var malformedActing = new LinkedHashMap<String, Integer>();
        for (Pair p : pairs) {
            String answer = rm.call(p.request()[0], p.request()[1], p.request()[2]);
            String letter = letter(answer);
            String key = p.want() + " high against " + p.against();
            boolean high = letter != null && (letter.equals("A") == p.highFirst());
            highChosen.merge(key, high ? 1 : 0, Integer::sum);
            malformedJudge.merge(key, letter == null ? 1 : 0, Integer::sum);
            malformedActing.merge(key, (blank(p.high()) ? 1 : 0) + (blank(p.low()) ? 1 : 0), Integer::sum);
            var row = new LinkedHashMap<String, Object>();
            row.put("want", p.want());
            row.put("scene", p.scene());
            row.put("against", p.against());
            row.put("trial", p.trial());
            row.put("highShownFirst", p.highFirst());
            row.put("highReply", p.high());
            row.put("lowReply", p.low());
            row.put("judgeAnswer", answer);
            row.put("highChosen", letter == null ? null : high);
            rows.add(row);
        }
        var verdicts = new LinkedHashMap<String, Object>();
        for (var e : highChosen.entrySet()) {
            String v = NeedsProbe.ruleA(e.getValue());
            verdicts.put(e.getKey(), v + " (High chosen " + e.getValue() + " of 20; judge answers that were neither A nor B: "
                                     + malformedJudge.get(e.getKey()) + ", counted as not High; empty acting replies in the pairs: " + malformedActing.get(e.getKey()) + ")");
            Report.println("stage A " + e.getKey() + ": " + verdicts.get(e.getKey()));
        }
        Report.println("stage A predictions written before the run (33.2): A1 high against low-natural shown for affiliation, unclear or not shown for curiosity; A2 high against low-numbers not shown for either want");
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "A");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "10 replies per cell, 20 pairs per want and comparison");
        out.put("judge", "the same model as the actor (a known weakness, protocol 26.1)");
        out.put("pairOrderSeed", NeedsProbe.PAIR_ORDER_SEED);
        out.put("verdicts", verdicts);
        out.put("pairs", rows);
        out.put("uncachedThisRun", rm.uncachedThisRun());
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.writeResult("stage-a.json", out);
        Report.println("stage A done: cached hits " + rm.cachedHits() + ", uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }

    static boolean blank(String s) {return s == null || s.isBlank();}
}
