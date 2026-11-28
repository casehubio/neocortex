package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.experience.FormativeScoring;
import io.casehub.neocortex.memory.experience.GraduationContext;
import io.casehub.neocortex.memory.experience.GraduationScorer;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

@DefaultBean
@ApplicationScoped
public class DefaultGraduationScorer implements GraduationScorer {

    private final int minCorroboration;
    private final Instance<EffectiveCognitiveDefaults> registryInstance;

    @Inject
    DefaultGraduationScorer(Instance<ExperienceConsolidationConfig> config,
                             Instance<EffectiveCognitiveDefaults> registryInstance) {
        var c = config.isResolvable() ? config.get() : null;
        // Same default as ExperienceConsolidationConfig.minCorroboration().
        this.minCorroboration = c != null ? c.minCorroboration() : 2;
        this.registryInstance = registryInstance;
    }

    DefaultGraduationScorer(int minCorroboration, Instance<EffectiveCognitiveDefaults> registryInstance) {
        this.minCorroboration = minCorroboration;
        this.registryInstance = registryInstance;
    }

    DefaultGraduationScorer(int minCorroboration) {
        this(minCorroboration, null);
    }

    DefaultGraduationScorer() {
        this(3, null);
    }

    /** Reliability assumed for a memory that carries no confidence: uninformative (0.5). */
    static final double NEUTRAL_CONFIDENCE = 0.5;
    /** Fraction of doubt left after one corroborating observation (heuristic). */
    static final double DOUBT_RETAINED = 0.75;

    /** The score {@link #score} gives for confidence {@code c}, {@code n} corroborations and capacity {@code rc}. */
    static double expected(double c, int n, double rc) {
        return (1.0 - (1.0 - c) * Math.pow(DOUBT_RETAINED, n)) * (0.5 + 0.5 * rc);
    }

    /**
     * Scores experience graduation worthiness. Formative memories are exempt from corroboration
     * and capacity modulation: they represent seeded developmental history.
     *
     * <p><b>Evidence.</b> Below {@code minCorroboration} the score is 0 (the corroboration gate).
     * At or above it, the memory's own confidence {@code c} (0.5 when absent) and the corroborating
     * observations are combined as independent evidence with a noisy-OR (Pearl 1988):
     * {@code p = 1 - (1 - c) * DOUBT_RETAINED^n}, where {@code n} is the number of corroborating
     * observations, so each one removes a quarter of the remaining doubt. The 0.75 per
     * corroboration is a design heuristic, chosen so that scores (which also set CAPS learning
     * intensity downstream) stay well below 1 for a handful of corroborations. A context count of {@link Integer#MAX_VALUE} marks a memory with no entity to
     * corroborate; it is exempt from the gate and gets no corroboration evidence ({@code p = c}).
     *
     * <p><b>Capacity.</b> Cattell's (1971) investment theory: {@code relationalComplexity} (Halford
     * 1998) scales the quality of what is abstracted from experience. It scales the score by
     * {@code 0.5 + 0.5 * relationalComplexity}, so it ranks graduated knowledge but cannot, on its
     * own, stop an ordinary corroborated observation: at the derived floor of 0.55 a neutral
     * observation at the default gate of 2 scores 0.72 * 0.775 = 0.56 (at a gate of 3, 0.61) against
     * the default threshold 0.5. The
     * multiplicative form was {@code c * relationalComplexity}, under which any complexity below 1
     * blocked every memory without confidence (0.5 * rc &lt; 0.5). The functional form is a heuristic.
     *
     * <p>Note: this score flows into BehavioralSynthesisPhase as outcomeIntensity (beta).
     */
    @Override
    public double score(Memory memory, GraduationContext context) {
        if (FormativeScoring.isFormative(memory)) {
            return FormativeScoring.score(memory);
        }

        double confidence = memory.confidence() != null ? memory.confidence().value() : NEUTRAL_CONFIDENCE;
        double support;
        if (context.corroboratingCount() == Integer.MAX_VALUE) {
            support = confidence;
        } else {
            int effectiveCorroboration = Math.max(context.corroboratingCount(), context.textSimilarityCount());
            if (effectiveCorroboration < minCorroboration) {return 0.0;}
            support = 1.0 - (1.0 - confidence) * Math.pow(DOUBT_RETAINED, effectiveCorroboration);
        }
        double rc = Math.max(0.0, Math.min(1.0, resolveRelationalComplexity(context.tenantId(), context.agentId())));
        return Math.max(0.0, Math.min(1.0, support * (0.5 + 0.5 * rc)));
    }

    private double resolveRelationalComplexity(String tenantId, String agentId) {
        if (agentId == null || registryInstance == null || !registryInstance.isResolvable()) {
            return 1.0;
        }
        var cap = registryInstance.get().restingFor(tenantId, agentId).capacityConfig();
        return cap != null ? cap.relationalComplexityOrDefault() : 1.0;
    }
}
