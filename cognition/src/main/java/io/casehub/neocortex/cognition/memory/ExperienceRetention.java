package io.casehub.neocortex.cognition.memory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * How memory hygiene retires an agent's experience memories.
 *
 * <p>Experiences are evidence: they are kept as long as anything can still read them. A memory is
 * eligible for retirement only when it is older than the longest {@link ExperienceReader#window} of
 * the registered readers, outside the largest {@link ExperienceReader#newest} count, not
 * {@link ExperienceReader#stillNeeds needed} by any reader, not formative and not a goal-surfacing
 * event. Among eligible memories the retention score decides: recency is a half-life decay from the
 * memory's creation, importance (its arousal) slows the fade (see {@code RetentionScore}), and an
 * eligible memory whose score is below the retention threshold is retired, lowest first, at most
 * {@link #maxPerPass} a pass.
 *
 * @param halfLife   recency half-life of an experience; design choice (12 hours: a neutral, unimportant
 *                   episode falls below the default threshold of 0.1 about 40 hours after it happened)
 * @param maxPerPass most experiences retired in one pass; design choice
 * @param readers    the readers whose horizons protect memories
 */
public record ExperienceRetention(Duration halfLife, int maxPerPass, List<ExperienceReader> readers) {

    public static final Duration DEFAULT_HALF_LIFE = Duration.ofHours(12);
    public static final int DEFAULT_MAX_PER_PASS = 1000;

    public ExperienceRetention {
        Objects.requireNonNull(halfLife, "halfLife");
        if (halfLife.isNegative() || halfLife.isZero()) {throw new IllegalArgumentException("halfLife must be positive");}
        if (maxPerPass < 1) {throw new IllegalArgumentException("maxPerPass must be >= 1, got " + maxPerPass);}
        readers = List.copyOf(readers);
    }

    /** Default half-life and pass size, no readers yet. */
    public static ExperienceRetention defaults() {
        return new ExperienceRetention(DEFAULT_HALF_LIFE, DEFAULT_MAX_PER_PASS, List.of());
    }

    /** These readers in addition to the ones already registered. */
    public ExperienceRetention withReaders(List<? extends ExperienceReader> more) {
        var all = new ArrayList<ExperienceReader>(readers);
        all.addAll(more);
        return new ExperienceRetention(halfLife, maxPerPass, all);
    }

    public ExperienceRetention withReader(ExperienceReader reader) {
        return withReaders(List.of(reader));
    }

    /** The longest window of any reader for this agent. */
    public Duration horizon(String agentId, String tenantId) {
        Duration h = Duration.ZERO;
        for (var r : readers) {
            var w = r.window(agentId, tenantId);
            if (w != null && w.compareTo(h) > 0) {h = w;}
        }
        return h;
    }

    /** The largest newest-N of any reader. */
    public int keepNewest() {
        int n = 0;
        for (var r : readers) {n = Math.max(n, r.newest());}
        return n;
    }
}
