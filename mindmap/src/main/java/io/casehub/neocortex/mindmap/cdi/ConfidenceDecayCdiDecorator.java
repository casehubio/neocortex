package io.casehub.neocortex.mindmap.cdi;

import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.decay.UseDependentConfidenceDecay;
import io.casehub.neocortex.mindmap.decay.UseDependentDecayStore;
import jakarta.annotation.Priority;
import jakarta.decorator.Decorator;
import jakarta.decorator.Delegate;
import jakarta.enterprise.inject.Any;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Clock;

/**
 * CDI wiring for use-dependent confidence decay ({@link UseDependentConfidenceDecay}).
 *
 * <p>{@code half-life-days} is the base half-life of an inferred, never-reused node. The
 * origin factors scale it (stated facts last longer than speculation); their defaults are
 * design heuristics. Decay reads the application's {@link Clock} bean when there is one,
 * otherwise the system clock.
 */
@Decorator
@Priority(55)
public class ConfidenceDecayCdiDecorator extends UseDependentDecayStore {

    @Inject
    public ConfidenceDecayCdiDecorator(@Delegate @Any MindMapStore delegate,
                                       @ConfigProperty(name = "casehub.mindmap.confidence.half-life-days",
                                                        defaultValue = "30.0") double halfLifeDays,
                                       @ConfigProperty(name = "casehub.mindmap.confidence.origin-factor.stated",
                                                        defaultValue = "4.0") double statedFactor,
                                       @ConfigProperty(name = "casehub.mindmap.confidence.origin-factor.inferred",
                                                        defaultValue = "1.0") double inferredFactor,
                                       @ConfigProperty(name = "casehub.mindmap.confidence.origin-factor.speculated",
                                                        defaultValue = "0.5") double speculatedFactor,
                                       @ConfigProperty(name = "casehub.mindmap.confidence.origin-factor.unknown",
                                                        defaultValue = "1.0") double unknownFactor,
                                       jakarta.enterprise.inject.Instance<Clock> clocks) {
        super(delegate, new UseDependentConfidenceDecay(halfLifeDays, statedFactor, inferredFactor,
                                                        speculatedFactor, unknownFactor,
                                                        clocks != null && clocks.isResolvable() ? clocks.get()
                                                                                                : Clock.systemUTC()));
    }
}
