package io.casehub.neocortex.cognition.appraisal;

@FunctionalInterface
public interface AppraisalStrategy {
    AppraisalResult appraise(AppraisalContext context);

    /**
     * Whether this strategy's appraisal of {@code context} read the relationship with the interaction
     * partner, so that the conduciveness it returned already carries that history. When true, a good
     * exchange's trust gain is not discounted by wariness a second time (rationale §10.4,
     * {@code RelationalTrust.after(..., relationshipAppraised)}).
     *
     * <p>Default false: a strategy that does not declare it is treated as relationship-blind, and trust
     * discounts every good exchange by wariness as before. A strategy declares it only when it actually
     * presents the relationship to whatever does the appraising; a scripted strategy that ignores its
     * prompt must not.
     */
    default boolean readsRelationship(AppraisalContext context) {
        return false;
    }
}
