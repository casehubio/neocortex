package io.casehub.neocortex.mindmap.runtime;

import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.decay.UseDependentConfidenceDecay;
import io.casehub.neocortex.mindmap.decay.UseDependentDecayStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Read-side confidence decay for non-CDI compositions.
 *
 * <p>Applies the same use-dependent forgetting as the CDI decorator
 * ({@link UseDependentConfidenceDecay}, Ebbinghaus 1885; Bjork &amp; Bjork 1992): age runs from
 * the node's last use (re-observation, retrieval, progress), practice lengthens the half-life,
 * and stated content lasts longer than inferred and speculated content. Edges keep their
 * per-type half-lives. With the default origin factors this matches
 * {@code ConfidenceDecayCdiDecorator} configured with the same base half-life.
 */
public class ConfidenceDecayDecorator extends UseDependentDecayStore {

    /** {@code defaultHalfLifeDays} is the base half-life; default origin factors apply. */
    public ConfidenceDecayDecorator(MindMapStore delegate, double defaultHalfLifeDays) {
        this(delegate, defaultHalfLifeDays, Clock.systemUTC());
    }

    /** As {@link #ConfidenceDecayDecorator(MindMapStore, double)}, ageing against {@code clock}. */
    public ConfidenceDecayDecorator(MindMapStore delegate, double defaultHalfLifeDays, Clock clock) {
        this(delegate, UseDependentConfidenceDecay.withDefaults(defaultHalfLifeDays, clock));
    }

    public ConfidenceDecayDecorator(MindMapStore delegate, UseDependentConfidenceDecay decay) {
        super(delegate, decay);
    }

    /**
     * Plain exponential decay from {@code since}, without use dependence or origin factors.
     * Retained for callers of the earlier behaviour; the decorator itself no longer uses it.
     */
    static double applyDecay(double confidence, Instant since, double halfLifeDays) {
        return applyDecay(confidence, since, halfLifeDays, Clock.systemUTC().instant());
    }

    /** As {@link #applyDecay(double, Instant, double)}, measuring age up to {@code now}. */
    static double applyDecay(double confidence, Instant since, double halfLifeDays, Instant now) {
        if (since == null) {return confidence;}
        double hoursSince = Duration.between(since, now).toHours();
        if (hoursSince <= 0) {return confidence;}
        double halfLifeHours = halfLifeDays * 24.0;
        return confidence * Math.pow(2.0, -hoursSince / halfLifeHours);
    }
}
