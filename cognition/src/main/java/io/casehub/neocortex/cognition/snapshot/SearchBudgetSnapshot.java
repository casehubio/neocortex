package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.search.SearchBudget;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** An agent's last search budget, and when it was last computed (idle eviction). */
public record SearchBudgetSnapshot(@Nullable SearchBudget budget, @Nullable Instant lastTick) {}
