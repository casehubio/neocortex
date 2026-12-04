package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.regulation.EmotionRegulationTickParticipant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.Locale;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;

/**
 * Stage-by-stage trace of the first insults for findings 22 and 23 (run with {@code -Dtrace=true}). For each
 * tick: the emotions as felt (after mapping, habituation, reactivity gain and interaction amplification), the
 * habituation count, the regulation decision (source, strategy, effort, regulated intensity), pool and mood;
 * every run also without regulation so that the share regulation takes of the arousal order is visible.
 */
@EnabledIfSystemProperty(named = "trace", matches = "true")
class Findings2223TraceTest {

    static final int TICKS = 12;
    static Object lastCoping;

    @Test
    void trace() throws Exception {
        var sb = new StringBuilder();
        for (boolean old : new boolean[]{true, false}) {
            for (boolean wired : new boolean[]{false, true}) {
                for (var profile : new Profiles[]{Profiles.NEUTRAL, Profiles.HOSTILE_LABILE, Profiles.ANXIOUS_CAUTIOUS}) {
                    for (boolean regulation : new boolean[]{true, false}) {
                        sb.append(run(profile, old, wired, regulation));
                    }
                }
            }
        }
        Report.println("TRACE 22/23\n" + sb);
    }

    /** Finding 23: fifty insults, wired, neutral, old and re-based; the habituation and sensitisation terms per tick. */
    @Test
    void trace23() {
        var sb = new StringBuilder();
        for (boolean old : new boolean[]{true, false}) {
            for (var profile : new Profiles[]{Profiles.NEUTRAL, Profiles.HOSTILE_LABILE}) {
                var model = old ? Situations.registerBeforeRebase(new ScriptedModel()) : Situations.register(new ScriptedModel());
                var p = new LongRunPipeline(model, CognitionConfig.all(), true);
                p.addAgent(AGENT, profile);
                p.initialiseCaps(AGENT);
                var dyn = (io.casehub.neocortex.cognition.interaction.InteractionDynamics)
                        LongRunPipeline.tryField(p.core, "interactionDynamics");
                var w = p.defaults.forAgent(LongRunPipeline.TENANT, AGENT);
                sb.append(String.format(Locale.ROOT, "== %s vectors=%s%n", profile, old ? "old" : "rebased"));
                for (int i = 0; i < 50; i++) {
                    var before = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElse(null);
                    p.step(AGENT, MINUTE, same(AVERSIVE, T_AVERSIVE), "mara");
                    var cur = p.appraisal().currentResult(AGENT, LongRunPipeline.TENANT).orElseThrow();
                    var after = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElseThrow();
                    var hist = dyn.history(AGENT, LongRunPipeline.TENANT, "mara").stream().filter(r -> r.speaker() != io.casehub.neocortex.cognition.interaction.Speaker.SELF).toList();
                    var last = hist.isEmpty() ? null : hist.get(hist.size() - 1);
                    var em = new StringBuilder();
                    for (var e : cur.emotions()) {em.append(String.format(Locale.ROOT, "%s:%.3f ", e.type(), e.intensity()));}
                    if (i < 12 || i % 5 == 4) {
                        sb.append(String.format(Locale.ROOT,
                                "%2d %s| prov=%s sensW=%s | irr %.3f->%.3f pat %.3f->%.3f sens %.3f->%.3f pool %.4f cond=%.2f%n",
                                i + 1, em,
                                last == null ? "-" : String.format(Locale.ROOT, "%.3f", last.provocation()),
                                last == null ? "-" : String.format(Locale.ROOT, "%.3f", last.sensitisingWeight()),
                                before == null ? 0.0 : before.effectiveIrritation(), after.effectiveIrritation(),
                                before == null ? 1.0 : before.patience(), after.patience(),
                                before == null ? 0.0 : before.sensitisation(), after.sensitisation(),
                                p.pool.currentDepletion(AGENT, LongRunPipeline.TENANT),
                                cur.secDimensions().getOrDefault("conduciveness", Double.NaN)));
                    }
                }
                if (w != null && w.appraisalWeights() != null) {
                    sb.append("appraisalWeights=").append(w.appraisalWeights()).append('\n');
                }
                if (w != null) {sb.append("habituation=").append(w.habituationConfig()).append('\n');}
            }
        }
        Report.println("TRACE 23\n" + sb);
    }

    static String run(Profiles profile, boolean old, boolean wired, boolean regulation) throws Exception {
        var model = old ? Situations.registerBeforeRebase(new ScriptedModel()) : Situations.register(new ScriptedModel());
        var config = regulation ? CognitionConfig.all() : CognitionConfig.all().without("regulation", "coping");
        var p = new LongRunPipeline(model, config, wired);
        p.addAgent(AGENT, profile);
        p.initialiseCaps(AGENT);
        var sb = new StringBuilder(String.format(Locale.ROOT, "== %s vectors=%s wired=%s regulation=%s%n",
                profile, old ? "old" : "rebased", wired, regulation));
        int logBefore = 0;
        lastCoping = null;
        for (int i = 0; i < TICKS; i++) {
            var m0 = p.mood.currentMood(AGENT, LongRunPipeline.TENANT);
            double depl = p.pool.currentDepletion(AGENT, LongRunPipeline.TENANT);
            p.step(AGENT, MINUTE, same(AVERSIVE, T_AVERSIVE), "mara");
            var row = p.snapshot(AGENT, "mara");
            var cur = p.appraisal().currentResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            var emotions = new StringBuilder();
            double peak = 0;
            if (cur != null) {
                for (var e : cur.emotions()) {
                    emotions.append(String.format(Locale.ROOT, "%s:%.3f ", e.type(), e.intensity()));
                    if (e.pad() != null && e.pad().pleasure() <= 0) {peak = Math.max(peak, e.intensity());}
                }
            }
            String reg = "";
            var rp = p.core.regulationParticipant();
            if (regulation && rp != null) {
                var log = model.regulationLog;
                String used = log.size() > logBefore ? String.join("|", log.subList(logBefore, log.size())) : "none";
                logBefore = log.size();
                var r = rp.currentResult(AGENT, LongRunPipeline.TENANT).orElse(null);
                var sp = p.core.settlementParticipant();
                var settled = sp != null ? sp.currentSettlement(AGENT, LongRunPipeline.TENANT).orElse(null) : null;
                String strengths = "";
                if (settled != null) {
                    var m = EmotionRegulationTickParticipant.class.getDeclaredMethod("regulationStrengths",
                            io.casehub.neocortex.cognition.settlement.TickCapsSettlement.class);
                    m.setAccessible(true);
                    @SuppressWarnings("unchecked")
                    var s = (Map<String, Double>) m.invoke(rp, settled);
                    var top = new StringBuilder();
                    s.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(3)
                     .forEach(e -> top.append(String.format(Locale.ROOT, "%s=%.3f ", e.getKey(), e.getValue())));
                    strengths = top.toString();
                }
                var copingStates = (Map<?, ?>) LongRunPipeline.tryField(rp, "copingStates");
                var cs = copingStates == null ? null
                        : (io.casehub.neocortex.cognition.coping.CopingState) copingStates.get(AGENT + ":" + LongRunPipeline.TENANT);
                if (cs != null && i == 0 || cs != null && !String.valueOf(cs).equals(String.valueOf(lastCoping))) {
                    var we = new StringBuilder();
                    for (var e : cs.workingEmotions()) {we.append(String.format(Locale.ROOT, "%s:%.3f ", e.type(), e.intensity()));}
                    strengths += " coping{" + cs.strategiesAttempted() + " working=" + we + " drives=" + cs.driveModulations() + "}";
                }
                lastCoping = cs;
                double effort = EmotionRegulationTickParticipant.effort(peak, depl);
                reg = String.format(Locale.ROOT, " | reg %s eff=%.3f after=%s caps[%s]", used, effort,
                        r == null ? "-" : String.format(Locale.ROOT, "%.3f", r.regulatedIntensity()), strengths);
            }
            String dyn = "";
            if (wired) {
                dyn = String.format(Locale.ROOT, " | irr=%.3f pat=%.3f sens=%.3f",
                        row.get("irritation") == null ? Double.NaN : 0.0, 0.0, 0.0);
                if (LongRunPipeline.tryField(p.core, "interactionDynamics")
                        instanceof io.casehub.neocortex.cognition.interaction.InteractionDynamics d) {
                    var pat = d.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElse(null);
                    if (pat != null) {
                        dyn = String.format(Locale.ROOT, " | irr=%.3f pat=%.3f sens=%.3f traj=%s",
                                pat.effectiveIrritation(), pat.patience(), pat.sensitisation(), pat.trajectory());
                    }
                }
            }
            sb.append(String.format(Locale.ROOT, "%2d hab=%s %s| P %.3f->%.3f A %.3f->%.3f pool %.4f%s%s%n",
                    i + 1, row.get("hab_max_count"), emotions,
                    m0.map(x -> x.pleasure()).orElse(0.0), (double) row.get("P"),
                    m0.map(x -> x.arousal()).orElse(0.0), (double) row.get("A"), depl, reg, dyn));
        }
        return sb.toString();
    }
}
