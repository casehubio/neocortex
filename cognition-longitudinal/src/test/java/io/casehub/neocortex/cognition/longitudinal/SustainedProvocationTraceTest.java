package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.HabituationResponse;
import io.casehub.neocortex.cognition.appraisal.ReactivityGain;
import io.casehub.neocortex.cognition.interaction.InteractionDynamics;
import io.casehub.neocortex.cognition.interaction.InteractionModulation;
import io.casehub.neocortex.cognition.interaction.Speaker;
import io.casehub.neocortex.cognition.longitudinal.realmodel.Hybrid;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Locale;
import java.util.function.Consumer;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;

/**
 * Stage-by-stage trace of sustained provocation by profile ({@code -Dtrace=true}): for every insult, the provocation
 * {@code p}, irritation {@code E}, sensitisation {@code S}, patience, sensitising weight {@code w}, the habituation
 * remaining, the reactivity gain, the appraised anger family, its amplified value, the irritation floor, which route
 * set the felt anger, the felt peak, the regulated intensity and mood; then a quiet hour sampled at a few points.
 * The stages are recomputed from the public functions the appraisal participant calls, with the state read before
 * the tick ({@code ok} says the recomputation matches what the participant felt). The scripted arc is 50 insults;
 * the real-model arc ({@code -Drealmodel=true -Drealmodel.offline=true}, {@code realmodel.dir} a recorded run) replays
 * the recorded 12-insult arcs from the cache.
 */
@EnabledIfSystemProperty(named = "trace", matches = "true")
class SustainedProvocationTraceTest {

    static final EnumSet<EmotionType> ANGER_FAMILY =
            EnumSet.of(EmotionType.ANGER, EmotionType.REPROACH, EmotionType.HATE, EmotionType.RESENTMENT);

    @Test
    void scripted() throws Exception {
        var sb = new StringBuilder();
        for (var profile : Profiles.values()) {
            var p = Scenarios.pipeline(profile.descriptor(AGENT, LongRunPipeline.TENANT), null, true);
            sb.append(trace(p, profile + " scripted", 50, same(AVERSIVE, T_AVERSIVE)));
        }
        Report.println("TRACE sustained provocation (scripted)\n" + sb);
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void realModelReplay() throws Exception {
        var sb = new StringBuilder();
        for (String salt : new String[]{"r1", "r2", "r3"}) {
            for (var profile : new Profiles[]{Profiles.NEUTRAL, Profiles.HOSTILE_LABILE, Profiles.BOLD_CALM}) {
                Consumer<ScriptedModel> setup = model -> Hybrid.install(model, Hybrid.real(salt));
                var p = Scenarios.pipeline(profile.descriptor(AGENT, LongRunPipeline.TENANT), setup, true);
                sb.append(trace(p, profile + " real " + salt, 12, T_AVERSIVE));
            }
        }
        Report.println("TRACE sustained provocation (real model, replay)\n" + sb);
    }

    static String trace(LongRunPipeline p, String label, int insults, String insult) throws Exception {
        var tap = Hybrid.tap(p.appraisal(), false);
        var dyn = (InteractionDynamics) LongRunPipeline.tryField(p.core, "interactionDynamics");
        var cfg = dyn.config();
        Method personality = InteractionDynamics.class.getDeclaredMethod("personality", String.class, String.class);
        personality.setAccessible(true);
        Object pers = personality.invoke(dyn, AGENT, LongRunPipeline.TENANT);
        Method gm = pers.getClass().getDeclaredMethod("gain");
        Method lm = pers.getClass().getDeclaredMethod("leak");
        gm.setAccessible(true);
        lm.setAccessible(true);
        double gainP = (double) gm.invoke(pers);
        double leakP = (double) lm.invoke(pers);
        var w = p.defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT);
        double rate = w.habituationConfig() != null ? w.habituationConfig().habituationRate() : 0.2;
        double react = w.appraisalWeights() != null ? w.appraisalWeights().negativeReactivity() : 1.0;
        var sb = new StringBuilder(String.format(Locale.ROOT,
                "== %s  irritationGain=%.3f leak=%.3f habRate=%.3f negReactivity=%.3f%n"
                + "  n     p     w     E     S   pat  habRem  raw-AF  hab-AF  react-AF  gain  amp-AF  floor  route  felt(peak) ok  reg   P      A%n",
                label, gainP, leakP, rate, react));
        double m = 1.0;
        for (int i = 0; i < insults; i++) {
            var before = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElse(null);
            var hab = p.appraisal().currentHabituation(AGENT, LongRunPipeline.TENANT);
            int count = hab == null ? 0 : hab.observationCounts().values().stream().mapToInt(Integer::intValue).max().orElse(0);
            double depl = p.pool.currentDepletion(AGENT, LongRunPipeline.TENANT);
            int tapBefore = tap.entries.size();
            p.step(AGENT, MINUTE, insult, "mara");
            var raw = tap.entries.size() > tapBefore ? tap.entries.get(tapBefore).raw() : null;
            var felt = p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            var hist = dyn.history(AGENT, LongRunPipeline.TENANT, "mara").stream()
                          .filter(r -> r.speaker() == Speaker.PARTNER).toList();
            var last = hist.get(hist.size() - 1);
            // the state the assessment met: the pattern one minute earlier, decayed / recovered by one minute
            double ip = before == null ? 0 : before.partnerIrritation() * Math.exp(-m / (30.0 * leakP));
            double g = before == null ? 0 : before.generalIrritability() * Math.exp(-m / 10.0);
            double e = 1 - (1 - ip) * (1 - 0.5 * g);
            double s = before == null ? 0 : before.sensitisation() * Math.exp(-m / 15.0);
            double pat = before == null ? 1 : 1 - (1 - before.patience()) * Math.exp(-m / 30.0);
            var a = new InteractionDynamics.Assessment(AGENT, LongRunPipeline.TENANT, "mara", p.clock.instant(),
                    "", io.casehub.neocortex.cognition.interaction.ExchangeAct.STATEMENT, false, 1.0, 0, 0, false,
                    -1, false, 0, 1.0, false, i + 1, ip, g, e, pat, s, depl, gainP, 1.0, 0.0);
            var prov = new InteractionDynamics.Provocation(0, 1, last.provocation(), last.sensitisingWeight());
            double reps = HabituationResponse.effectiveRepetitions(count, Duration.ofMinutes(1)) * (1 - last.sensitisingWeight());
            AppraisalResult shifted = raw == null ? null
                    : InteractionModulation.shiftAppraisal(raw, a, cfg, "mara", p.clock.instant());
            AppraisalResult habd = shifted == null ? null : HabituationResponse.apply(shifted, reps, rate);
            AppraisalResult reacted = habd == null ? null : ReactivityGain.apply(habd, w.appraisalWeights());
            AppraisalResult amp = reacted == null ? null
                    : InteractionModulation.amplify(reacted, a, prov, cfg, "mara", p.clock.instant());
            double gain = InteractionModulation.angerGain(a, prov, cfg);
            // the floor as InteractionModulation.amplify computes it: irritation's share of the provocation, p·E
            double floor = (last.provocation() >= 0.1 && e >= 0.15) ? last.provocation() * e : 0.0;
            double ampPath = reacted == null ? 0 : reacted.emotions().stream().filter(x -> ANGER_FAMILY.contains(x.type()))
                    .mapToDouble(x -> 1 - Math.pow(1 - x.intensity(), Math.max(1, gain))).max().orElse(0);
            double feltPeak = felt == null ? 0 : felt.emotions().stream().mapToDouble(x -> x.intensity()).max().orElse(0);
            double ampPeak = amp == null ? 0 : amp.emotions().stream().mapToDouble(x -> x.intensity()).max().orElse(0);
            String route = floor > ampPath + 1e-9 ? "floor" : "amp";
            var rp = p.core.regulationParticipant();
            var r = rp == null ? null : rp.currentResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            var mood = p.mood.currentMood(AGENT, LongRunPipeline.TENANT).orElse(null);
            if (insults <= 12 || i < 6 || i % 5 == 4) {
                sb.append(String.format(Locale.ROOT,
                        " %2d %.3f %.3f %.3f %5.2f %.3f %.3f   %.3f   %.3f   %.3f    %.3f %.3f  %.3f  %-5s %.3f      %s %s %+.3f %+.3f%n",
                        i + 1, last.provocation(), last.sensitisingWeight(), e, s, pat,
                        // every anger-family emotion has negative pleasure, so one fraction serves the family
                        HabituationResponse.remainingFraction(EmotionType.ANGER, reps, rate),
                        maxAf(raw), maxAf(habd), maxAf(reacted), gain, ampPath, floor, route, feltPeak,
                        Math.abs(ampPeak - feltPeak) < 0.01 ? "y" : "n(" + String.format(Locale.ROOT, "%.3f", ampPeak) + ")",
                        r == null ? "  -  " : String.format(Locale.ROOT, "%.3f", r.regulatedIntensity()),
                        mood == null ? 0 : mood.pleasure(), mood == null ? 0 : mood.arousal()));
            }
        }
        // the quiet period: no further insults, sampled at a few points
        int[] marks = {1, 5, 10, 20, 30, 60, 90};
        int t = 0;
        sb.append("  quiet: min  E     patience  P      A      feltNow\n");
        for (int mk : marks) {
            while (t < mk) {p.step(AGENT, MINUTE, null, null); t++;}
            var pat = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElse(null);
            var mood = p.mood.currentMood(AGENT, LongRunPipeline.TENANT).orElse(null);
            var cur = p.appraisal().currentResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            double now = cur == null ? 0 : cur.emotions().stream().mapToDouble(x -> x.intensity()).max().orElse(0);
            sb.append(String.format(Locale.ROOT, "        %3d  %.3f  %.3f    %+.3f %+.3f  %.3f%n", mk,
                    pat == null ? 0 : pat.effectiveIrritation(), pat == null ? 1 : pat.patience(),
                    mood == null ? 0 : mood.pleasure(), mood == null ? 0 : mood.arousal(), now));
        }
        return sb.toString();
    }

    static double maxAf(AppraisalResult r) {
        if (r == null) {return 0;}
        return r.emotions().stream().filter(x -> ANGER_FAMILY.contains(x.type())).mapToDouble(x -> x.intensity()).max().orElse(0);
    }
}
