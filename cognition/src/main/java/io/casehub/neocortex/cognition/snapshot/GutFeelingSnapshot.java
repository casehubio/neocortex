package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.gut.GutFeeling;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** An agent's last gut feeling, and when it was last probed (idle eviction). */
public record GutFeelingSnapshot(@Nullable GutFeeling feeling, @Nullable Instant lastTick) {}
