package io.casehub.neocortex.cognition.memory;

import java.util.Objects;

public record RetentionScore(String caseId, String entityId,
                             double confidence, double recencyFactor,
                             double frequencyFactor, double trustFactor,
                             double composite) {
    public RetentionScore {
        Objects.requireNonNull(caseId, "caseId required");
        Objects.requireNonNull(entityId, "entityId required");
    }

    /**
     * How strongly importance protects a memory from forgetting. At 0.9 a maximally important
     * memory fades ten times more slowly than a neutral one. Design value: the literature
     * agrees emotional arousal slows forgetting (McGaugh 2004) but gives no single ratio.
     */
    static final double IMPORTANCE_PROTECTION = 0.9;

    /**
     * Retention of one memory.
     *
     * <p>Recency and use decide how accessible a memory is (Anderson &amp; Schooler 1991).
     * Importance does not gate retention; it slows the fade. A neutral memory therefore
     * lasts as long as its recency says, and an important one lasts several times longer.
     * The earlier rule multiplied by importance, so an unremarkable memory (importance around
     * 0.15) fell below the eviction threshold almost as soon as it was stored.
     *
     * @param confidence      importance of the memory in [0, 1] (arousal, surprise); named for
     *                        the scorer SPI that produces it
     * @param recencyFactor   temporal decay in [0, 1]; 1 is just stored
     * @param frequencyFactor use in [0, 1]
     * @param trustFactor     trust in the source in [0, 1]; scales the result
     */
    public static RetentionScore compute(String caseId, String entityId,
                                         double confidence, double recencyFactor,
                                         double frequencyFactor, double trustFactor,
                                         RetentionConfig config) {
        double base = (config.recencyWeight() * recencyFactor + config.frequencyWeight() * frequencyFactor)
                      / (config.recencyWeight() + config.frequencyWeight());
        base = Math.clamp(base, 0.0, 1.0);
        double importance = Math.clamp(confidence, 0.0, 1.0);
        double slowed     = Math.pow(base, 1.0 - IMPORTANCE_PROTECTION * importance);
        double composite  = Math.clamp(slowed * trustFactor, 0.0, 1.0);
        return new RetentionScore(caseId, entityId, confidence,
                                  recencyFactor, frequencyFactor, trustFactor, composite);
    }
}
