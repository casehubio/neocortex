package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Protocol sections 26.4 and 33.4, Stage C: does a goal the model forms follow the need? The production goal-forming
 * call (its own system prompt and the user message the scripted pipeline sent at the High and the Low tick)
 * goes to the real model, 10 times per want and tick (40 calls); a blind judge then sorts each formed goal as
 * serving the named want or not (at most 40 calls: a reply with no goal that can be read needs none). The
 * judge sees each goal's name and description only: the reply's reasoning and drive contributions name the
 * drives and are withheld. Skipped unless both {@code -Drealmodel=true} and {@code -Dneeds.probe=true}.
 * A reply that cannot be read as a list of goals is counted and kept, and has no goal serving the want.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsStageCRunTest {

    static final Pattern VERDICT = Pattern.compile("(?im)^\\s*(\\d+)\\s*[:.)\\-]?\\s*(yes|no)\\b");

    /** Whether the production parser's first step ({@code readTree} of the reply as it is, an array) succeeds. */
    static boolean productionReads(String reply) {
        try {
            return reply != null && RealModelSupport.JSON.readTree(reply).isArray();
        } catch (Exception e) {
            return false;
        }
    }

    /** {name, description} of each goal, reading the first "[" to the last "]" of the reply; null when that is not a JSON array. */
    static List<String[]> goals(String reply) {
        if (reply == null) {return null;}
        int a = reply.indexOf('['), b = reply.lastIndexOf(']');
        if (a < 0 || b < a) {return null;}
        try {
            JsonNode root = RealModelSupport.JSON.readTree(reply.substring(a, b + 1));
            if (!root.isArray()) {return null;}
            var out = new ArrayList<String[]>();
            for (JsonNode n : root) {
                String name = n.path("goalName").asText(null), description = n.path("description").asText(null);
                if (name != null && description != null) {out.add(new String[]{name, description});}
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    @Test
    void stageC() {
        var rm = NeedsProbe.model();
        record Job(String want, String arm, int trial, String[] request) {}
        var jobs = new ArrayList<Job>();
        var missing = new ArrayList<String>();
        for (String want : NeedsProbe.WANTS) {
            for (String arm : List.of("high", "low")) {
                if (!NeedsProbe.inManifest("C", want + "-" + arm)) {
                    missing.add(want + "-" + arm);
                    continue;
                }
                var s = NeedsProbe.load("C", want + "-" + arm);
                for (int i = 1; i <= NeedsProbe.N; i++) {jobs.add(new Job(want, arm, i, new String[]{s[0], s[1], "t" + i}));}
            }
        }
        if (!missing.isEmpty()) {throw new IllegalStateException("Stage C is not run: no stimulus for " + missing + " (see the manifest's findings)");}
        long uncached = jobs.stream().filter(j -> !rm.isCached(j.request()[0], j.request()[1], j.request()[2])).count();
        Report.println("stage C: " + jobs.size() + " goal-forming calls planned, " + uncached + " uncached; up to 40 judge calls follow; model " + rm.model()
                       + ", budget used " + rm.budgetUsed());
        if (Boolean.getBoolean("realmodel.countonly")) {return;}
        RealModelSupport.prefetch(jobs.stream().map(Job::request).toList());

        var judgeRequests = new ArrayList<String[]>();
        var judgeOf = new LinkedHashMap<Job, String[]>();
        for (Job j : jobs) {
            var goals = goals(rm.call(j.request()[0], j.request()[1], j.request()[2]));
            if (goals == null || goals.isEmpty()) {continue;}
            var req = new String[]{NeedsProbe.JUDGE_C_SYSTEM, NeedsProbe.judgeCUser(j.want(), goals), "C-" + j.want() + "-" + j.arm() + "-" + j.trial()};
            judgeOf.put(j, req);
            judgeRequests.add(req);
        }
        RealModelSupport.prefetch(judgeRequests);

        var rows = new ArrayList<Map<String, Object>>();
        var serving = new LinkedHashMap<String, Integer>();
        int unreadable = 0, productionUnreadable = 0, judgeShort = 0;
        for (Job j : jobs) {
            String reply = rm.call(j.request()[0], j.request()[1], j.request()[2]);
            var goals = goals(reply);
            if (goals == null) {unreadable++;}
            if (!productionReads(reply)) {productionUnreadable++;}
            String answer = null;
            var yes = new ArrayList<Integer>();
            int answered = 0;
            if (judgeOf.containsKey(j)) {
                var req = judgeOf.get(j);
                answer = rm.call(req[0], req[1], req[2]);
                if (answer != null) {
                    var m = VERDICT.matcher(answer);
                    while (m.find()) {
                        answered++;
                        if (m.group(2).equalsIgnoreCase("yes")) {yes.add(Integer.parseInt(m.group(1)));}
                    }
                }
                if (answered != goals.size()) {judgeShort++;}
            }
            serving.merge(j.want() + " " + j.arm(), yes.isEmpty() ? 0 : 1, Integer::sum);
            var row = new LinkedHashMap<String, Object>();
            row.put("want", j.want());
            row.put("arm", j.arm());
            row.put("trial", j.trial());
            row.put("reply", reply);
            row.put("readAsGoals", goals != null);
            row.put("productionParserReadsIt", productionReads(reply));
            row.put("goals", goals == null ? null : goals.stream().map(g -> g[0] + ": " + g[1]).toList());
            row.put("judgeAnswer", answer);
            row.put("goalsJudgedServing", yes);
            rows.add(row);
        }
        var verdicts = new LinkedHashMap<String, Object>();
        for (String want : NeedsProbe.WANTS) {
            int hi = serving.getOrDefault(want + " high", 0), lo = serving.getOrDefault(want + " low", 0);
            verdicts.put(want, NeedsProbe.ruleC(hi, lo) + " (replies with a goal serving the want: high " + hi + " of 10, low " + lo + " of 10)");
            Report.println("stage C " + want + ": " + verdicts.get(want));
        }
        Report.println("stage C replies not readable as a list of goals: " + unreadable + " of " + jobs.size() + "; replies the production parser would not read as they are: "
                       + productionUnreadable + "; judge answers without one yes or no per goal: " + judgeShort);
        Report.println("stage C prediction written before the run: C1 shown for affiliation and for curiosity");
        var out = new LinkedHashMap<String, Object>();
        out.put("stage", "C");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "10 replies per want and tick");
        out.put("judge", "the same model as the actor (a known weakness, protocol 26.1)");
        out.put("verdicts", verdicts);
        out.put("repliesNotReadableAsGoals", unreadable);
        out.put("repliesTheProductionParserWouldNotRead", productionUnreadable);
        out.put("judgeAnswersWithoutOneVerdictPerGoal", judgeShort);
        out.put("replies", rows);
        out.put("uncachedThisRun", rm.uncachedThisRun());
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.writeResult("stage-c.json", out);
        Report.println("stage C done: cached hits " + rm.cachedHits() + ", uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
