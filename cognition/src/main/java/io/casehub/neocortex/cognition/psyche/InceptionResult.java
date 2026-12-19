package io.casehub.neocortex.cognition.psyche;

import io.casehub.neocortex.memory.seeding.engram.ImportResult;

import java.util.Objects;

public record InceptionResult(
        Connectome connectome,
        ImportResult importResult,
        ProcessingSummary processing
) {
    public InceptionResult {
        Objects.requireNonNull(connectome, "connectome");
        Objects.requireNonNull(importResult, "importResult");
        Objects.requireNonNull(processing, "processing");
    }
}
