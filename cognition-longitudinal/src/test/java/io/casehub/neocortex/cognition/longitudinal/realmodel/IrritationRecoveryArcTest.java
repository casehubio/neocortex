package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.interaction.InteractionDynamics;
import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognition.longitudinal.Scenarios;
import io.casehub.neocortex.cognition.longitudinal.Situations;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.AGENT;
import static io.casehub.neocortex.cognition.longitudinal.realmodel.RealModelSupport.*;

/**
 * Real-model check of personality under sustained provocation (longitudinal audit, "Since this audit: personality
 * under sustained provocation"): as {@link IrritationArcTest} (12 identical insults from mara one a minute,
 * interaction dynamics wired, the appraisal from the real model, every other call scripted) for NEUTRAL,
 * HOSTILE_LABILE, BOLD_CALM and ANXIOUS_CAUTIOUS, followed by a quiet hour (no calls) sampled at +1, +5, +15, +30 and
 * +60 minutes to measure recovery by profile. One salt per method so each method stays short. Prediction, written
 * before the run: {@code realmodel-runs/2026-12-02/PREDICTION.txt}. Skipped unless {@code -Drealmodel=true}.
 */
@EnabledIfSystemProperty(named = "realmodel", matches = "true")
class IrritationRecoveryArcTest {

    static final Profiles[] PROFILES = {Profiles.NEUTRAL, Profiles.HOSTILE_LABILE, Profiles.BOLD_CALM, Profiles.ANXIOUS_CAUTIOUS};
    static final int INSULTS = 12;
    static final int[] QUIET = {1, 5, 15, 30, 60};

    static List<Map<String, Object>> arc(Profiles profile, String salt) {
        var holder = new ArrayList<List<Hybrid.Exchange>>();
        var p = Scenarios.pipeline(profile.descriptor(AGENT, LongRunPipeline.TENANT),
                                   model -> holder.add(Hybrid.install(model, Hybrid.real(salt))), true);
        var tap = Hybrid.tap(p.appraisal(), false);
        var dyn = (InteractionDynamics) Hybrid.getField(p.core, "interactionDynamics");
        var rows = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < INSULTS; i++) {
            int before = tap.entries.size();
            p.step(AGENT, Duration.ofMinutes(1), Situations.T_AVERSIVE, "mara");
            var row = p.snapshot(AGENT, "mara");
            row.put("profile", profile.name());
            row.put("salt", salt);
            row.put("rep", i + 1);
            var raw = tap.entries.size() > before ? tap.entries.get(before).raw() : null;
            row.put("dims", dimsOf(raw));
            row.put("raw", emotions(raw));
            var fresh = p.appraisal().freshResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            row.put("felt", emotions(fresh));
            row.put("feltPeak", fresh != null ? peak(fresh.emotions()) : 0.0);
            row.put("rawPeak", raw != null ? peak(raw.emotions()) : 0.0);
            var pat = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElse(null);
            row.put("irritation", pat != null ? pat.effectiveIrritation() : Double.NaN);
            row.put("patience", pat != null ? pat.patience() : Double.NaN);
            rows.add(row);
        }
        int t = 0;
        for (int mark : QUIET) {
            while (t < mark) {p.step(AGENT, Duration.ofMinutes(1), null, null); t++;}
            var row = p.snapshot(AGENT, "mara");
            row.put("profile", profile.name());
            row.put("salt", salt);
            row.put("quiet", mark);
            var cur = p.appraisal().currentResult(AGENT, LongRunPipeline.TENANT).orElse(null);
            row.put("feltNow", cur != null ? peak(cur.emotions()) : 0.0);
            var pat = dyn.pattern(AGENT, LongRunPipeline.TENANT, "mara").orElse(null);
            row.put("irritation", pat != null ? pat.effectiveIrritation() : Double.NaN);
            row.put("patience", pat != null ? pat.patience() : Double.NaN);
            rows.add(row);
        }
        return rows;
    }

    static void run(String salt) {
        var rm = RealModel.shared();
        var pool = Executors.newFixedThreadPool(PROFILES.length);
        try {
            var fs = new ArrayList<Future<List<Map<String, Object>>>>();
            for (var profile : PROFILES) {fs.add(pool.submit(() -> arc(profile, salt)));}
            var all = new ArrayList<Map<String, Object>>();
            for (var f : fs) {
                try {all.addAll(f.get());} catch (Exception e) {throw new IllegalStateException(e);}
            }
            writeJson("irritation-recovery-arc-" + salt + ".json", all);
        } finally {
            pool.shutdown();
        }
        Report.println("irritation recovery arc " + salt + ": uncached " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
    }

    @Test void run1() {run("r1");}

    @Test void run2() {run("r2");}

    @Test void run3() {run("r3");}

}
