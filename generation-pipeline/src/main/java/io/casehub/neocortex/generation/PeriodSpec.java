package io.casehub.neocortex.generation;

import java.time.LocalDate;

public record PeriodSpec(String id, LocalDate start, LocalDate end, String description) {

    public PeriodSpec {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (start == null) throw new IllegalArgumentException("start required");
        if (end == null) throw new IllegalArgumentException("end required");
    }
}
