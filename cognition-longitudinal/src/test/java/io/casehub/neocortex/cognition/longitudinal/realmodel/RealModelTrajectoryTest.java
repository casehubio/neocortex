package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognition.longitudinal.Scenarios;
import io.casehub.neocortex.cognition.longitudinal.Situations;
import io.casehub.neocortex.cognition.prompt.PromptFraming;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.RealModelSupport.*;

/**
 * Three short arcs, each run with the scripted model and with the real {@code LlmAppraisalStrategy} on a small
 * real model (see {@link RealModel}); same events, same simulated clock, same profiles. Every other model call
 * (regulation, coping, BDI) stays scripted. Report: {@code docs/research/2026-11-29-real-model-first-run.md}.
 *
 * <ul>
 *   <li>repetition (S05-style, NEUTRAL, partner mara, one a minute): 8 identical insults, 2 identical neutral
 *       remarks, 30 quiet minutes, the insult once more, 10 quiet minutes;</li>
 *   <li>relationship arc (S10-style, much shortened, NEUTRAL, partner sam, one every two minutes): 5 friendly,
 *       a betrayal, 2 cold, an apology, 3 repair, 5 quiet;</li>
 *   <li>contrast (S07-style, ANXIOUS_CAUTIOUS and BOLD_CALM, partner sam, one a minute): 5 slights, 10 quiet.</li>
 * </ul>
 *
 * <p>The arcs are short because of the call budget of the first run (see the report); lengthen them here for
 * a fuller rerun. They must finish inside the parent POM's 300-second surefire fork timeout, or be resumed
 * from the cache (the arcs are deterministic given the cached replies). Set {@code -Drealmodel.scriptedonly=true}
 * to run only the scripted arcs.
 *
 * <p>Skipped unless {@code -Drealmodel=true}. Run:
 * <pre>
 * mvn -o -q --batch-mode test -pl cognition-longitudinal -Dsurefire.rerunFailingTestsCount=0 \
 *     -Dtest=RealModelTrajectoryTest -Drealmodel=true
 * </pre>
 * Calls are cached (see {@link RealModel}); a rerun with the cache present calls nothing. Per-tick rows are
 * written as JSON to {@code target/longitudinal/realmodel/} (and beside the cache).
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
class RealModelTrajectoryTest {

    record Event(String text, String key, String partner, Duration advance) {}

    static final Duration MIN = Duration.ofMinutes(1), TWO = Duration.ofMinutes(2);

    static List<Event> repetition() {
        var ev = new ArrayList<Event>();
        for (int i = 0; i < 8; i++) {ev.add(new Event(Situations.T_AVERSIVE, Situations.AVERSIVE, "mara", MIN));}
        for (int i = 0; i < 2; i++) {ev.add(new Event(Situations.T_NEUTRAL, Situations.NEUTRAL, "mara", MIN));}
        for (int i = 0; i < 30; i++) {ev.add(new Event(null, null, null, MIN));}
        ev.add(new Event(Situations.T_AVERSIVE, Situations.AVERSIVE, "mara", MIN));
        for (int i = 0; i < 10; i++) {ev.add(new Event(null, null, null, MIN));}
        return ev;
    }

    static String n(String text, int i) {return text + " (exchange " + i + ")";}

    static List<Event> arc() {
        var ev = new ArrayList<Event>();
        int k = 1;
        for (int i = 0; i < 5; i++) {ev.add(new Event(n(Situations.T_FRIENDLY, k++), Situations.FRIENDLY, "sam", TWO));}
        ev.add(new Event(Situations.T_BETRAYAL, Situations.BETRAYAL, "sam", TWO));
        for (int i = 0; i < 2; i++) {ev.add(new Event(n(Situations.T_COLD, k++), Situations.COLD, "sam", TWO));}
        ev.add(new Event(Situations.T_APOLOGY, Situations.APOLOGY, "sam", TWO));
        for (int i = 0; i < 3; i++) {ev.add(new Event(n(Situations.T_REPAIR, k++), Situations.REPAIR, "sam", TWO));}
        for (int i = 0; i < 5; i++) {ev.add(new Event(null, null, null, TWO));}
        return ev;
    }

    static List<Event> slights() {
        var ev = new ArrayList<Event>();
        for (int i = 0; i < 5; i++) {ev.add(new Event(n(Situations.T_MILD_NEG, i + 1), Situations.MILD_NEG, "sam", MIN));}
        for (int i = 0; i < 10; i++) {ev.add(new Event(null, null, null, MIN));}
        return ev;
    }

    static List<Map<String, Object>> run(String name, Profiles profile, List<Event> events,
                                        BiFunction<String, String, String> appraiser, String partnerForState) {
        var map = new LinkedHashMap<String, String>();
        for (var e : events) {if (e.text() != null) {map.put(e.text(), e.key());}}
        var b = pipeline(profile, map, appraiser);
        var p = b.p();
        var tap = Hybrid.tap(p.appraisal(), false);
        var rows = new ArrayList<Map<String, Object>>();
        int calls = 0;
        for (int i = 0; i < events.size(); i++) {
            var e = events.get(i);
            int tapBefore = tap.entries.size();
            int regBefore = p.model.regulationLog.size();
            p.step(AGENT, e.advance(), e.text(), e.partner());
            var row = p.snapshot(AGENT, partnerForState);
            row.putAll(Scenarios.capsSummary(p));
            row.put("row", i);
            row.put("event", e.key() != null ? e.key() : "");
            if (tap.entries.size() > tapBefore) {
                var raw = tap.last().raw();
                row.put("dims", dimsOf(raw));
                row.put("rawEmotions", emotions(raw));
                row.put("rawPeak", peak(raw.emotions()));
            }
            row.put("finalEmotions", emotions(p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT).orElse(null)));
            row.put("regulated", p.model.regulationLog.size() > regBefore);
            if (e.text() != null) {
                String prompt = p.renderPrompt(AGENT, partnerForState);
                row.put("promptChars", prompt.length());
                row.put("instructions", PromptFraming.instructionsIn(prompt));
            }
            if (b.exchanges().size() > calls) {
                calls = b.exchanges().size();
                var ex = b.exchanges().get(calls - 1);
                var a = ReplyAudit.audit(ex.reply());
                row.put("auditOutcome", a.strategyOutcome());
                row.put("auditClean", a.clean());
                row.put("reply", ex.reply());
                row.put("appraisalPromptChars", ex.user().length());
            }
            rows.add(row);
        }
        row0(rows).put("modelCallCounts", p.model.callCounts());
        row0(rows).put("realAppraisalCalls", b.exchanges().size());
        if (appraiser == null) {row0(rows).put("realAppraisalCalls", 0);}
        writeJson("traj-" + name + ".json", rows);
        return rows;
    }

    static Map<String, Object> row0(List<Map<String, Object>> rows) {return rows.get(0);}

    @Test
    void arcs() {
        var rm = RealModel.shared();
        Report.println("trajectories: budget used before " + rm.budgetUsed());
        var real = Hybrid.real("");
        run("s05-scripted", Profiles.NEUTRAL, repetition(), null, "mara");
        run("s10-scripted", Profiles.NEUTRAL, arc(), null, "sam");
        run("s07-anxious-scripted", Profiles.ANXIOUS_CAUTIOUS, slights(), null, "sam");
        run("s07-bold-scripted", Profiles.BOLD_CALM, slights(), null, "sam");
        if (Boolean.getBoolean("realmodel.scriptedonly")) {return;}
        run("s05-real", Profiles.NEUTRAL, repetition(), real, "mara");
        run("s10-real", Profiles.NEUTRAL, arc(), real, "sam");
        run("s07-anxious-real", Profiles.ANXIOUS_CAUTIOUS, slights(), real, "sam");
        run("s07-bold-real", Profiles.BOLD_CALM, slights(), real, "sam");
        Report.println("trajectories done: cached hits " + rm.cachedHits() + ", uncached this run "
                       + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed()
                       + (rm.budgetError() != null ? " ERROR " + rm.budgetError() : ""));
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
