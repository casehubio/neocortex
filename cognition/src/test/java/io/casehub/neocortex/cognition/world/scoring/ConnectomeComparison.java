package io.casehub.neocortex.cognition.world.scoring;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognition.world.InceptionPipeline;
import io.casehub.neocortex.cognition.world.review.StoreContext;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ConnectomeComparison {

    private static final List<String> DIMENSION_NAMES = List.of(
            "affect", "occ_emotions", "sec_appraisal", "action_tendencies",
            "drive_impact", "caps_inputs", "goal_system", "relationships",
            "cognitive_distortions", "moral_reasoning", "defense_mechanisms",
            "theory_of_mind", "cultural_context", "sub_thoughts", "habituation");

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "inception-scorer"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return "comparison"; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    public static ComparisonMatrix compare(List<Path> engramPaths, CognitiveDefaultsRegistry registry) {
        var subjects = new ArrayList<String>();
        var reports = new LinkedHashMap<String, ConnectomeReport>();
        var perSubjectSummary = new LinkedHashMap<String, ReportSummary>();
        var scorer = new ConnectomeScorer();

        for (Path engramPath : engramPaths) {
            String subjectName = engramPath.getParent().getFileName().toString()
                    .replace("-", " ");
            subjectName = subjectName.substring(0, 1).toUpperCase() + subjectName.substring(1);

            var mindMap = new InMemoryMindMapStore();
            var memory = new InMemoryMemoryStore(PRINCIPAL);
            var caps = new InMemoryCapsEngine();

            var pipeline = InceptionPipeline.builder()
                    .mindMapStore(mindMap)
                    .memoryStore(memory)
                    .capsEngine(caps)
                    .cognitiveDefaults(registry)
                    .build();

            String tenantId = "comparison";
            var config = new ImportConfig(tenantId, subjectName.toLowerCase().replace(" ", "-") + "-agent",
                    subjectName, subjectName.toLowerCase().replace(" ", "-"));

            try (var in = new FileInputStream(engramPath.toFile())) {
                pipeline.incept(in, config);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to read engram: " + engramPath, e);
            } catch (Exception e) {
                System.err.println("WARNING: inception failed for " + subjectName + ": " + e.getMessage());
                continue;
            }

            var ctx = new StoreContext(mindMap, memory, caps, registry, tenantId);
            var report = scorer.score(ctx);

            var namedReport = new ConnectomeReport(subjectName, report.totalMemories(),
                    report.totalNodes(), report.totalEdges(), report.dimensions(), report.summary());

            subjects.add(subjectName);
            reports.put(subjectName, namedReport);
            perSubjectSummary.put(subjectName, namedReport.summary());
        }

        var noneColumns = new ArrayList<String>();
        var thinColumns = new ArrayList<String>();
        for (String dim : DIMENSION_NAMES) {
            boolean allNone = true;
            boolean allThinOrWorse = true;
            for (String subj : subjects) {
                var report = reports.get(subj);
                for (var ds : report.dimensions()) {
                    if (ds.dimension().equals(dim)) {
                        if (ds.grade() != RichnessGrade.NONE) allNone = false;
                        if (ds.grade() == RichnessGrade.RICH || ds.grade() == RichnessGrade.ADEQUATE)
                            allThinOrWorse = false;
                        break;
                    }
                }
            }
            if (allNone) noneColumns.add(dim);
            if (allThinOrWorse) thinColumns.add(dim);
        }

        return new ComparisonMatrix(subjects, DIMENSION_NAMES, reports,
                noneColumns, thinColumns, perSubjectSummary);
    }

    public static void printMatrix(ComparisonMatrix matrix) {
        Map<String, String> shortNames = Map.ofEntries(
                Map.entry("affect", "Affect"), Map.entry("occ_emotions", "OCC"),
                Map.entry("sec_appraisal", "SEC"), Map.entry("action_tendencies", "Action"),
                Map.entry("drive_impact", "Drive"), Map.entry("caps_inputs", "CAPS"),
                Map.entry("goal_system", "Goals"), Map.entry("relationships", "Rel"),
                Map.entry("cognitive_distortions", "Distort"), Map.entry("moral_reasoning", "Moral"),
                Map.entry("defense_mechanisms", "Defense"), Map.entry("theory_of_mind", "ToM"),
                Map.entry("cultural_context", "Cultural"), Map.entry("sub_thoughts", "SubTh"),
                Map.entry("habituation", "Habit"));

        Map<RichnessGrade, String> gradeAbbrev = Map.of(
                RichnessGrade.RICH, "RICH", RichnessGrade.ADEQUATE, "ADQ",
                RichnessGrade.THIN, "THIN", RichnessGrade.NONE, "NONE");

        int subjWidth = matrix.subjects().stream().mapToInt(String::length).max().orElse(10) + 2;
        int colWidth = 8;

        var header = new StringBuilder(String.format("%" + subjWidth + "s", ""));
        for (String dim : matrix.dimensions()) {
            header.append(String.format(" %" + colWidth + "s", shortNames.getOrDefault(dim, dim)));
        }
        System.out.println(header);

        for (String subj : matrix.subjects()) {
            var row = new StringBuilder(String.format("%-" + subjWidth + "s", subj));
            var report = matrix.reports().get(subj);
            for (String dim : matrix.dimensions()) {
                String grade = "?";
                for (var ds : report.dimensions()) {
                    if (ds.dimension().equals(dim)) {
                        grade = gradeAbbrev.getOrDefault(ds.grade(), "?");
                        break;
                    }
                }
                row.append(String.format(" %" + colWidth + "s", grade));
            }
            System.out.println(row);
        }

        if (!matrix.noneColumns().isEmpty()) {
            System.out.println();
            var noneNames = matrix.noneColumns().stream()
                    .map(c -> shortNames.getOrDefault(c, c)).toList();
            System.out.println("Corpus-wide NONE columns: " + String.join(", ", noneNames));
        }
        if (!matrix.thinColumns().isEmpty()) {
            var thinNames = matrix.thinColumns().stream()
                    .map(c -> shortNames.getOrDefault(c, c)).toList();
            System.out.println("Corpus-wide THIN-or-worse columns: " + String.join(", ", thinNames));
        }
    }
}
