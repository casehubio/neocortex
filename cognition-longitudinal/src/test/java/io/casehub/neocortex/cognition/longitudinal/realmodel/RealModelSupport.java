package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.longitudinal.LongRunPipeline;
import io.casehub.neocortex.cognition.longitudinal.Profiles;
import io.casehub.neocortex.cognition.longitudinal.Scenarios;
import io.casehub.neocortex.cognition.longitudinal.ScriptedModel;
import io.casehub.neocortex.cognition.longitudinal.Situations;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.tck.RealModel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/** Shared helpers for the real-model probe tests. */
final class RealModelSupport {

    private RealModelSupport() {}

    static final ObjectMapper JSON = new ObjectMapper();

    /**
     * The scripted check vectors, by situation key, as they were when the recorded real-model runs were made
     * ({@link Situations#registerBeforeRebase}), so that those runs replay from the cache.
     */
    @SuppressWarnings("unchecked")
    static Map<String, ScriptedModel.Dims> scriptedDims() {
        var m = Situations.registerBeforeRebase(new ScriptedModel());
        return Map.copyOf((Map<String, ScriptedModel.Dims>) Hybrid.getField(m, "situations"));
    }

    /** A built pipeline with its appraisal exchanges. */
    record Built(LongRunPipeline p, List<Hybrid.Exchange> exchanges) {}

    /**
     * One agent of {@code profile}. Each observation text in {@code textToKey} is registered with the scripted
     * model under the whole text (no "key:" prefix is shown to any model). With {@code appraiser} non-null the
     * appraisal goes to it instead of the scripted model.
     */
    static Built pipeline(Profiles profile, Map<String, String> textToKey,
                          BiFunction<String, String, String> appraiser) {
        var dims = scriptedDims();
        var holder = new ArrayList<List<Hybrid.Exchange>>();
        var p = Scenarios.pipeline(profile, model -> {
            textToKey.forEach((text, key) -> {
                var d = dims.get(key);
                if (d != null) {model.situation(text, d);}
            });
            holder.add(appraiser != null ? Hybrid.install(model, appraiser) : List.of());
        });
        return new Built(p, holder.get(0));
    }

    static final Set<EmotionType> PROSPECT = EnumSet.of(EmotionType.RELIEF, EmotionType.FEARS_CONFIRMED,
                                                        EmotionType.SATISFACTION, EmotionType.DISAPPOINTMENT);

    static double peak(List<CognitiveEmotion> es) {
        return es.stream().mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    /** Peak over emotions the reactivity gain scales with the negative gain (ALMA pleasure < 0, not prospect). */
    static double peakNeg(List<CognitiveEmotion> es) {
        return es.stream().filter(e -> !PROSPECT.contains(e.type()) && AlmaPadTable.project(e.type(), 1.0).pleasure() < 0)
                 .mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    static double peakPos(List<CognitiveEmotion> es) {
        return es.stream().filter(e -> !PROSPECT.contains(e.type()) && AlmaPadTable.project(e.type(), 1.0).pleasure() > 0)
                 .mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    static String emotions(AppraisalResult r) {
        if (r == null) {return "";}
        var sb = new StringBuilder();
        r.emotions().stream().sorted((a, b) -> Double.compare(b.intensity(), a.intensity())).forEach(e ->
                sb.append(sb.isEmpty() ? "" : " ").append(e.type().name()).append(' ')
                  .append(String.format(Locale.ROOT, "%.2f", e.intensity())));
        return sb.toString();
    }

    static Map<String, Object> dimsOf(AppraisalResult r) {
        var m = new LinkedHashMap<String, Object>();
        if (r == null) {return m;}
        for (var d : ReplyAudit.DIMS) {
            Double v = r.secDimensions().get(d);
            m.put(d, v);
        }
        // the optional prospect check added with fix 4 (absent from the first two runs' replies)
        m.put(io.casehub.neocortex.cognition.appraisal.SecDimensions.STILL_TO_COME,
              r.secDimensions().get(io.casehub.neocortex.cognition.appraisal.SecDimensions.STILL_TO_COME));
        return m;
    }

    static void writeJson(String name, Object value) {
        try {
            var dir = Path.of("target", "longitudinal", "realmodel");
            Files.createDirectories(dir);
            JSON.writerWithDefaultPrettyPrinter().writeValue(dir.resolve(name).toFile(), value);
            // A copy beside the cache, so the numbers survive a clean build.
            var keep = RealModel.shared().dir().resolve("results");
            Files.createDirectories(keep);
            JSON.writerWithDefaultPrettyPrinter().writeValue(keep.resolve(name).toFile(), value);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String f(double v) {return String.format(Locale.ROOT, "%.3f", v);}

    static double mean(List<Double> xs) {return xs.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);}

    static double sd(List<Double> xs) {
        if (xs.size() < 2) {return 0.0;}
        double m = mean(xs);
        return Math.sqrt(xs.stream().mapToDouble(x -> (x - m) * (x - m)).sum() / (xs.size() - 1));
    }

    /** Every uncached call needed by {@code requests}, fetched in parallel (bounded by the model's semaphore). */
    static void prefetch(List<String[]> requests) {
        var rm = RealModel.shared();
        var todo = requests.stream().filter(r -> !rm.isCached(r[0], r[1], r[2])).toList();
        if (todo.isEmpty()) {return;}
        var pool = java.util.concurrent.Executors.newFixedThreadPool(Integer.getInteger("realmodel.parallel", 4));
        try {
            var fs = new ArrayList<java.util.concurrent.Future<?>>();
            for (var r : todo) {fs.add(pool.submit(() -> rm.call(r[0], r[1], r[2])));}
            for (var fu : fs) {
                try {
                    fu.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        } finally {
            pool.shutdown();
        }
    }
}
