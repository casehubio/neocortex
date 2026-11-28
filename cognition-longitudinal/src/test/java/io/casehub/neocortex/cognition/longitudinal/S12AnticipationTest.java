package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.index.prospect.AnticipationConfig;
import io.casehub.neocortex.cognitive.index.prospect.StandingProspects;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 12: a dreaded dated event ("final exam", pleasure -0.8, stated) fourteen days ahead, one tick an
 * hour for sixteen days, the outcome observed one hour after the event. Anticipation is wired as the builder
 * wires it ({@code configureAnticipation(new StandingProspects(store, memory, clock, defaults), clock)}).
 *
 * <ul>
 *   <li><b>A</b> dread, bad outcome;</li>
 *   <li><b>B</b> dread, the exam is cancelled;</li>
 *   <li><b>C</b> dread plus interaction dynamics, with the same insult from mara every four hours from day 7
 *       to the event, so two standing biases (anticipation, irritation) pull on mood at once;</li>
 *   <li><b>D</b> the insults of C with interaction dynamics but no anticipation, to separate the two.</li>
 * </ul>
 */
class S12AnticipationTest {

    static final Duration HOUR = Duration.ofHours(1);
    static final int TICKS = 16 * 24;
    static final Instant EXAM = LongRunPipeline.START.plus(Duration.ofDays(14));
    /** Tick index whose clock reads EXAM + 1h. */
    static final int OUTCOME = 14 * 24 + 1 - 1;
    static final String EXAM_BAD = "exambad", EXAM_CANCELLED = "examcancel";

    /** Tick index whose clock reads EXAM - 6h. */
    static final int BEFORE = 14 * 24 - 7;

    static Recorder a, b, c, d, e;
    static final Map<String, Set<String>> sectionTexts = new LinkedHashMap<>();

    @BeforeAll
    static void run() {
        a = variant("s12-A-dread-bad", true, false, EXAM_BAD);
        b = variant("s12-B-dread-cancelled", true, false, EXAM_CANCELLED);
        c = variant("s12-C-dread-irritation", true, true, EXAM_BAD);
        d = variant("s12-D-irritation-only", false, true, EXAM_BAD);
        e = variant("s12-E-bad-news-six-hours-before", true, false, EXAM_BAD, BEFORE);
        var sb = new StringBuilder("day,hour,A_P,A_A,A_held,B_P,C_P,C_A,C_bias_ant_P,C_bias_irr_P,C_settle_P,C_settle_A,D_P,D_A\n");
        for (int i = 0; i < TICKS; i += 12) {
            sb.append(String.format(Locale.ROOT, "%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f%n",
                    i / 24, i % 24, a.d(i, "P"), a.d(i, "A"), a.d(i, "held"), b.d(i, "P"), c.d(i, "P"), c.d(i, "A"),
                    c.d(i, "bias_anticipation_P"), c.d(i, "bias_interaction_P"), c.d(i, "settle_P"), c.d(i, "settle_A"),
                    d.d(i, "P"), d.d(i, "A")));
        }
        Report.println("S12\n" + sb);
        Report.println("S12 E outcome rows " + e.csv(BEFORE - 1, BEFORE + 3, 1, "tick", "minutes", "P", "A", "D",
                "held", "peak_emotion", "peak_intensity", "emotions", "bias_sources", "settle_P", "reg_strategy"));
        for (var r : new Recorder[]{a, b, c, d}) {
            Report.println("S12 outcome rows " + r.csv(OUTCOME - 2, OUTCOME + 4, 1, "tick", "minutes", "P", "A", "D",
                    "held", "peak_emotion", "peak_intensity", "emotions", "bias_sources", "settle_P", "reg_strategy"));
        }
        sectionTexts.forEach((k, v) -> Report.println("S12 anticipation section texts " + k + " (" + v.size() + "): " + v));
    }

    static Recorder variant(String name, boolean anticipation, boolean interaction, String outcomeKey) {
        return variant(name, anticipation, interaction, outcomeKey, OUTCOME);
    }

    static Recorder variant(String name, boolean anticipation, boolean interaction, String outcomeKey, int outcomeAt) {
        var model = Situations.register(new ScriptedModel());
        //                                       rel   cond  ctrl  nov   urg   int   ext   self  other
        model.situation(EXAM_BAD, new ScriptedModel.Dims(0.90, -0.80, 0.30, 0.40, 0.50, 1.00, 1.00, 0.30, 0.30));
        model.situation(EXAM_CANCELLED, new ScriptedModel.Dims(0.90, 0.70, 0.50, 0.60, 0.20, 1.00, 1.00, 0.10, 0.50));
        var p = new LongRunPipeline(model, CognitionConfig.all(), interaction);
        p.addAgent(AGENT, Profiles.NEUTRAL);
        p.initialiseCaps(AGENT);
        if (anticipation) {
            var sg = p.mindMap.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), LongRunPipeline.TENANT);
            p.mindMap.addNode(NodeInput.of("final exam", sg).withValidFrom(EXAM).withPleasure(-0.8)
                                       .withConfidence(Confidence.stated(1.0, LongRunPipeline.START)), LongRunPipeline.TENANT);
            p.core.configureAnticipation(new StandingProspects(p.mindMap, p.memory, p.clock, AnticipationConfig.defaults()),
                                         p.clock);
        }
        var texts = new LinkedHashSet<String>();
        var rec = new Recorder(name);
        for (int i = 0; i < TICKS; i++) {
            String o = null;
            String partner = null;
            if (i == outcomeAt) {
                o = outcomeKey.equals(EXAM_BAD) ? outcomeKey + ": The final exam went badly"
                                                : outcomeKey + ": The final exam has been cancelled";
                partner = "examiner";
            } else if (interaction && i >= 7 * 24 && i < 14 * 24 && i % 4 == 0) {
                o = same(AVERSIVE, T_AVERSIVE);
                partner = "mara";
            }
            p.step(AGENT, HOUR, o, partner);
            var row = p.snapshot(AGENT, null);
            var held = p.core.anticipationParticipant() != null
                       ? p.core.anticipationParticipant().held(AGENT, LongRunPipeline.TENANT) : java.util.List.<io.casehub.neocortex.cognitive.index.prospect.Prospect>of();
            row.put("held", held.isEmpty() ? 0.0 : held.getFirst().intensity());
            row.put("held_kind", held.isEmpty() ? "" : held.getFirst().kind().name());
            var fresh = p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT);
            row.put("emotions", fresh.map(r -> r.emotions().stream()
                    .map(e -> e.type().name() + "=" + String.format(Locale.ROOT, "%.2f", e.intensity()))
                    .reduce((x, y) -> x + " " + y).orElse("")).orElse(""));
            row.putAll(biases(p));
            String section = p.renderSections(AGENT, null).entrySet().stream()
                              .filter(e -> e.getKey().startsWith("AnticipationPromptSection"))
                              .map(Map.Entry::getValue).findFirst().orElse("");
            row.put("anticipation_section", section);
            if (!section.isEmpty()) {texts.add(section);}
            rec.add(row);
        }
        rec.write();
        sectionTexts.put(name, texts);
        Report.println("S12 " + name + " memories at end " + p.memoryCount() + ", census "
                       + StateCensus.take(p).entrySet().stream().filter(e -> e.getValue() > 0).toList());
        return rec;
    }

    /** The standing mood biases by source, and the settling point they give (baseline + sum, clamped to the cube). */
    @SuppressWarnings("unchecked")
    static Map<String, Object> biases(LongRunPipeline p) {
        var out = new LinkedHashMap<String, Object>();
        var states = (Map<String, Object>) LongRunPipeline.getField(p.mood, "states");
        Object state = states.get(AGENT + ":" + LongRunPipeline.TENANT);
        double sp = 0, sa = 0, sd = 0;
        double bp = 0, ba = 0, bd = 0;
        String sources = "";
        out.put("bias_anticipation_P", 0.0);
        out.put("bias_interaction_P", 0.0);
        if (state != null) {
            var baseline = (io.casehub.neocortex.memory.mood.MoodBaseline) LongRunPipeline.getField(state, "baseline");
            bp = baseline.pleasure();
            ba = baseline.arousal();
            bd = baseline.dominance();
            var map = (Map<String, double[]>) LongRunPipeline.getField(state, "standingBiases");
            sources = String.join("+", new java.util.TreeSet<>(map.keySet()));
            for (var e : map.entrySet()) {
                sp += e.getValue()[0];
                sa += e.getValue()[1];
                sd += e.getValue()[2];
                String k = e.getKey().startsWith("anticipation") ? "anticipation"
                           : e.getKey().contains("interaction") || e.getKey().contains("irrit") ? "interaction" : e.getKey();
                out.put("bias_" + k + "_P", e.getValue()[0]);
                out.put("bias_" + k + "_A", e.getValue()[1]);
            }
        }
        out.put("bias_sources", sources);
        out.put("bias_sum_P", sp);
        out.put("bias_sum_A", sa);
        out.put("settle_P", Math.max(-1, Math.min(1, bp + sp)));
        out.put("settle_A", Math.max(-1, Math.min(1, ba + sa)));
        out.put("settle_D", Math.max(-1, Math.min(1, bd + sd)));
        return out;
    }

    @Test
    void dreadBuildsAsTheExamApproaches() {
        assertThat(a.d(13 * 24, "held")).isGreaterThan(a.d(3 * 24, "held"));
        assertThat(a.d(13 * 24, "P")).isLessThan(a.d(3 * 24, "P"));
    }

    @Test
    void theBiasEndsWhenTheExamHasPassed() {
        assertThat(a.lastD("held")).isZero();
        assertThat(a.at(TICKS - 1).get("bias_sources")).isEqualTo("");
    }

    @Test
    void newsBeforeTheEventSettlesTheDread() {
        assertThat(e.at(BEFORE).get("emotions").toString()).contains("FEARS_CONFIRMED");
    }

    @Test
    void theDreadIsDroppedTheMomentTheEventTimeIsReached() {
        // index OUTCOME - 1 is the tick whose clock reads exactly EXAM
        assertThat(a.d(OUTCOME - 2, "held")).isGreaterThan(0.75);
        assertThat(a.d(OUTCOME - 1, "held")).isZero();
    }

    @org.junit.jupiter.api.Disabled("FINDING 20: news of a dreaded event that arrives after the event's time is not "
            + "settled against the dread. StandingProspects.current only returns events still ahead (withValidAfter(now)), "
            + "so the prospect, its mood bias and its prior vanish at the event's own instant, before any outcome is known. "
            + "An hour later 'the final exam went badly' is appraised as FEAR 0.72, not FEARS_CONFIRMED; 'the final exam has "
            + "been cancelled' as JOY 0.63, HOPE 0.54, INTEREST 0.43, not RELIEF. The same bad news six hours before the "
            + "exam gives FEARS_CONFIRMED.")
    @Test
    void newsJustAfterTheEventSettlesTheDread() {
        assertThat(a.at(OUTCOME).get("emotions").toString()).contains("FEARS_CONFIRMED");
        assertThat(b.at(OUTCOME).get("emotions").toString()).contains("RELIEF");
    }

    @Test
    void moodStaysInsideTheCube() {
        for (var r : new Recorder[]{a, b, c, d, e}) {
            assertThat(r.max("A", 0, TICKS)).isLessThanOrEqualTo(1.0);
            assertThat(r.min("P", 0, TICKS)).isGreaterThanOrEqualTo(-1.0);
        }
    }
}
