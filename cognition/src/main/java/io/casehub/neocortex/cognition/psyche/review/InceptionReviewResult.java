package io.casehub.neocortex.cognition.psyche.review;

import io.casehub.neocortex.cognition.psyche.Connectome;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

public record InceptionReviewResult(
        QualityReport finalReport,
        @Nullable Connectome connectome,
        int iterationsRun,
        List<QualityReport> iterationHistory
) {
    public InceptionReviewResult {
        Objects.requireNonNull(finalReport, "finalReport");
        iterationHistory = List.copyOf(iterationHistory);
    }
}
