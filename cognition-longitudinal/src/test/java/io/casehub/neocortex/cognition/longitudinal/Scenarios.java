package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.caps.AgentCapsState;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;

import static io.casehub.neocortex.cognition.longitudinal.Situations.*;

/**
 * The scripted event streams, each returning its per-tick record. The scenario tests assert on these;
 * {@code AuditProbe} prints them for the report.
 */
public final class Scenarios {

    private Scenarios() {}

    public static final String AGENT = "ava";
    public static final Duration MINUTE = Duration.ofMinutes(1);

    /** A pipeline for one agent with CAPS state created up front. */
    public static LongRunPipeline pipeline(Profiles profile, Consumer<ScriptedModel> modelSetup) {
        var model = Situations.register(new ScriptedModel());
        if (modelSetup != null) {modelSetup.accept(model);}
        var p = new LongRunPipeline(model);
        p.addAgent(AGENT, profile);
        p.initialiseCaps(AGENT);
        return p;
    }

    /** As {@link #pipeline(Profiles, Consumer)}, with or without experience-memory hygiene. */
    public static LongRunPipeline pipeline(Profiles profile, Consumer<ScriptedModel> modelSetup, boolean experienceHygiene) {
        var model = Situations.register(new ScriptedModel());
        if (modelSetup != null) {modelSetup.accept(model);}
        var p = new LongRunPipeline(model, io.casehub.neocortex.cognition.core.CognitionConfig.all(),
                                    new LongRunPipeline.Options(null, experienceHygiene, null, null, null));
        p.addAgent(AGENT, profile);
        p.initialiseCaps(AGENT);
        return p;
    }

    /** A pipeline for one agent described by {@code descriptor}, with or without interaction dynamics. */
    public static LongRunPipeline pipeline(io.casehub.eidos.api.AgentDescriptor descriptor, Consumer<ScriptedModel> modelSetup,
                                           boolean interactionDynamics) {
        var model = Situations.register(new ScriptedModel());
        if (modelSetup != null) {modelSetup.accept(model);}
        var p = new LongRunPipeline(model, io.casehub.neocortex.cognition.core.CognitionConfig.all(), interactionDynamics);
        p.addAgent(AGENT, descriptor);
        p.initialiseCaps(AGENT);
        return p;
    }

    /** One event per tick from {@code stream} (null = idle), recording after every tick. */
    public static Recorder run(LongRunPipeline p, String name, int ticks, Duration step,
                               IntFunction<String> stream, String partner) {
        var rec = new Recorder(name);
        for (int i = 0; i < ticks; i++) {
            String o = stream.apply(i);
            p.step(AGENT, step, o, o != null ? partner : null);
            var row = p.snapshot(AGENT, partner);
            row.putAll(capsSummary(p));
            rec.add(row);
        }
        rec.write();
        return rec;
    }

    /** Size and spread of the agent's CAPS weights. */
    public static Map<String, Object> capsSummary(LongRunPipeline p) {
        var out = new LinkedHashMap<String, Object>();
        AgentCapsState s = p.caps.loadState(LongRunPipeline.TENANT, AGENT);
        if (s == null) {return out;}
        double maxAbs = 0, sumAbs = 0;
        int atBound = 0;
        for (var w : s.weights().values()) {
            double v = Math.abs(w.effectiveWeight());
            maxAbs = Math.max(maxAbs, v);
            sumAbs += v;
            if (v >= 1.999) {atBound++;}
        }
        out.put("caps_gen", s.generation());
        out.put("caps_max_w", maxAbs);
        out.put("caps_sum_w", sumAbs);
        out.put("caps_at_bound", atBound);
        return out;
    }

    // ------------------------------------------------------------------ streams

    public static IntFunction<String> idle() {return i -> null;}

    public static IntFunction<String> steady(String key, String text, int len) {
        return i -> i < len ? obs(key, text, i) : null;
    }

    public static IntFunction<String> alternating(int len) {
        return i -> i >= len ? null : (i % 2 == 0 ? obs(MILD_POS, T_MILD_POS, i) : obs(MILD_NEG, T_MILD_NEG, i));
    }

    public static IntFunction<String> shock(int at) {
        return i -> i == at ? same(OVERWHELM, T_OVERWHELM) : null;
    }

    public static IntFunction<String> repetition(int n) {
        return i -> i < n ? same(AVERSIVE, T_AVERSIVE) : i < 2 * n ? same(NEUTRAL, T_NEUTRAL) : null;
    }

    /** Trust built, a betrayal, coldness, an apology, slow repair. */
    public static final int ARC_FRIENDLY_END = 20, ARC_BETRAYAL = 20, ARC_COLD_END = 36, ARC_APOLOGY = 36,
            ARC_END = 60;

    public static IntFunction<String> arc() {
        return i -> {
            if (i < ARC_FRIENDLY_END) {return obs(FRIENDLY, T_FRIENDLY, i);}
            if (i == ARC_BETRAYAL) {return same(BETRAYAL, T_BETRAYAL);}
            if (i < ARC_COLD_END) {return obs(COLD, T_COLD, i);}
            if (i == ARC_APOLOGY) {return same(APOLOGY, T_APOLOGY);}
            if (i < ARC_END) {return obs(REPAIR, T_REPAIR, i);}
            return null;
        };
    }

    public static List<String> moodColumns() {return List.of("P", "A", "D");}
}
