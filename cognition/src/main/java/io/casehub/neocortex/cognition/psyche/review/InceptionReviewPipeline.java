package io.casehub.neocortex.cognition.psyche.review;

import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognition.psyche.Connectome;
import io.casehub.neocortex.cognition.psyche.InceptionPipeline;
import io.casehub.neocortex.cognition.psyche.InceptionResult;
import io.casehub.neocortex.cognition.psyche.review.dimensions.AffectTrajectoryDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.CapsCoherenceDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.CrossCuttingDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.EntityRichnessDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.GoalStructureDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.GraphStructureDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.MemoryCoverageDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.RelationshipWebDimension;
import io.casehub.neocortex.cognition.psyche.review.dimensions.TemporalCoherenceDimension;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.MindMapStore;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

public final class InceptionReviewPipeline {

    private static final int MAX_ITERATIONS = 2;

    private static final String IMPROVEMENT_SYSTEM_PROMPT = """
            You are improving an engram (cognitive profile JSON) based on quality review findings. \
            For each finding, produce corrections as a JSON object with the same top-level keys as \
            the engram (nodes, edges, memories, entity_enrichments). Include only the sections that \
            need changes. For nodes and memories, match by name/text to update existing entries or \
            add new ones. Preserve all existing content not mentioned in findings.""";

    private final List<ReviewDimension> dimensions;
    private final CrossCuttingDimension crossCutting;
    private final BiFunction<String, String, String> llmFunction;
    private final CognitiveDefaultsRegistry registry;
    private final Clock clock;
    private final StoreFactory storeFactory;
    private final BiFunction<String, String, String> patchFunction;

    @FunctionalInterface
    public interface StoreFactory {
        Stores create(Clock clock);
    }

    public record Stores(MindMapStore mindMap, CaseMemoryStore memory, CapsEngine caps) {}

    private InceptionReviewPipeline(Builder builder) {
        this.dimensions = List.copyOf(builder.dimensions);
        this.crossCutting = new CrossCuttingDimension();
        this.llmFunction = Objects.requireNonNull(builder.llmFunction, "llmFunction");
        this.registry = Objects.requireNonNull(builder.registry, "registry");
        this.clock = Objects.requireNonNull(builder.clock, "clock");
        this.storeFactory = Objects.requireNonNull(builder.storeFactory, "storeFactory");
        this.patchFunction = Objects.requireNonNull(builder.patchFunction, "patchFunction");
    }

    public static Builder builder() {
        return new Builder();
    }

    public InceptionReviewResult review(InputStream engram, ImportConfig config) {
        byte[] engramBytes;
        try {
            engramBytes = engram.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        var history = new ArrayList<QualityReport>();
        Connectome connectome = null;

        for (int iteration = 1; iteration <= MAX_ITERATIONS; iteration++) {
            var stores = storeFactory.create(clock);

            var inception = InceptionPipeline.builder()
                    .mindMapStore(stores.mindMap())
                    .memoryStore(stores.memory())
                    .capsEngine(stores.caps())
                    .cognitiveDefaults(registry)
                    .clock(clock)
                    .build();

            InceptionResult inceptionResult = inception.incept(
                    new ByteArrayInputStream(engramBytes), config);

            var ctx = new StoreContext(stores.mindMap(), stores.memory(), stores.caps(),
                    registry, config.tenantId());
            var report = runReview(ctx, config.subjectName(), iteration);
            history.add(report);

            if (report.gate().passed()) {
                connectome = inceptionResult.connectome();
                return new InceptionReviewResult(report, connectome, iteration, List.copyOf(history));
            }

            if (iteration < MAX_ITERATIONS) {
                engramBytes = runImprovement(engramBytes, report);
            }
        }

        var finalReport = history.get(history.size() - 1);
        return new InceptionReviewResult(finalReport, connectome, history.size(), List.copyOf(history));
    }

    private QualityReport runReview(StoreContext ctx, String subjectName, int iteration) {
        var grades = new ArrayList<DimensionGrade>();

        for (var dim : dimensions) {
            var doc = dim.extract(ctx);
            String response = llmFunction.apply(dim.systemPrompt(), doc.content());
            var findings = dim.parse(response);
            grades.add(GradeDerivation.derive(dim.name(), findings));
        }

        var crossDoc = crossCutting.extract(grades);
        String crossResponse = llmFunction.apply(crossCutting.systemPrompt(), crossDoc.content());
        var crossFindings = crossCutting.parse(crossResponse);
        var crossGrade = GradeDerivation.derive(crossCutting.name(), crossFindings);

        var gate = GateResult.evaluate(grades, crossGrade);
        return new QualityReport(List.copyOf(grades), crossGrade, gate, iteration, subjectName);
    }

    private byte[] runImprovement(byte[] originalEngram, QualityReport report) {
        var findings = new StringBuilder();
        findings.append("# Quality Review Findings\n\n");

        for (var grade : report.dimensions()) {
            if (grade.grade() == Grade.CRITICAL || grade.grade() == Grade.WEAK) {
                findings.append("## ").append(grade.dimension())
                        .append(" [").append(grade.grade()).append("]\n");
                for (var f : grade.findings()) {
                    if (f.severity() == Severity.CRITICAL || f.severity() == Severity.WEAK) {
                        findings.append("- ").append(f.description());
                        if (!f.affectedEntities().isEmpty()) {
                            findings.append(" (entities: ")
                                    .append(String.join(", ", f.affectedEntities())).append(")");
                        }
                        if (f.suggestedFix() != null) {
                            findings.append(" → ").append(f.suggestedFix());
                        }
                        findings.append("\n");
                    }
                }
                findings.append("\n");
            }
        }

        if (report.crossCutting().grade() == Grade.CRITICAL
                || report.crossCutting().grade() == Grade.WEAK) {
            findings.append("## Cross-cutting\n");
            for (var f : report.crossCutting().findings()) {
                findings.append("- ").append(f.description()).append("\n");
            }
        }

        String userMessage = findings + "\n---\nOriginal engram:\n"
                + new String(originalEngram, StandardCharsets.UTF_8);

        String patches = llmFunction.apply(IMPROVEMENT_SYSTEM_PROMPT, userMessage);
        String patched = patchFunction.apply(
                new String(originalEngram, StandardCharsets.UTF_8), patches);
        return patched.getBytes(StandardCharsets.UTF_8);
    }

    public static final class Builder {
        private final List<ReviewDimension> dimensions = new ArrayList<>();
        private BiFunction<String, String, String> llmFunction;
        private CognitiveDefaultsRegistry registry;
        private Clock clock;
        private @Nullable StoreFactory storeFactory;
        private @Nullable BiFunction<String, String, String> patchFunction;

        private Builder() {
            dimensions.add(new GraphStructureDimension());
            dimensions.add(new EntityRichnessDimension());
            dimensions.add(new MemoryCoverageDimension());
            dimensions.add(new CapsCoherenceDimension());
            dimensions.add(new AffectTrajectoryDimension());
            dimensions.add(new GoalStructureDimension());
            dimensions.add(new RelationshipWebDimension());
            dimensions.add(new TemporalCoherenceDimension());
        }

        public Builder cognitiveDefaults(CognitiveDefaultsRegistry registry) {
            this.registry = registry;
            return this;
        }

        public Builder clock(Clock clock) {
            this.clock = clock;
            return this;
        }

        public Builder llmFunction(BiFunction<String, String, String> fn) {
            this.llmFunction = fn;
            return this;
        }

        public Builder storeFactory(StoreFactory factory) {
            this.storeFactory = factory;
            return this;
        }

        public Builder patchFunction(BiFunction<String, String, String> fn) {
            this.patchFunction = fn;
            return this;
        }

        public InceptionReviewPipeline build() {
            if (registry == null) registry = new CognitiveDefaultsRegistry();
            if (clock == null) clock = Clock.systemUTC();
            if (llmFunction == null) {
                throw new IllegalStateException("llmFunction is required");
            }
            if (storeFactory == null) {
                throw new IllegalStateException("storeFactory is required");
            }
            if (patchFunction == null) {
                patchFunction = (original, patches) -> original;
            }
            return new InceptionReviewPipeline(this);
        }
    }
}
