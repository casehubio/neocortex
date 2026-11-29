package io.casehub.neocortex.cognition.appraisal;

public final class SecDimensions {
    public static final String RELEVANCE = "relevance";
    public static final String NOVELTY = "novelty";
    public static final String URGENCY = "urgency";
    public static final String CONDUCIVENESS = "conduciveness";
    public static final String CONTROLLABILITY = "controllability";
    public static final String ADJUSTABILITY = "adjustability";
    public static final String INTERNAL_STANDARDS = "internal-standards";
    public static final String EXTERNAL_STANDARDS = "external-standards";

    /**
     * How far the character themself caused the event, 0 to 1 (Scherer 2001 causal-attribution
     * check; Roseman 1996 agency). Pride and remorse are emotions about one's own doing.
     */
    public static final String SELF_AGENCY = "self-agency";
    /**
     * How far another person caused the event, 0 to 1. Gratitude, admiration, anger and
     * reproach are emotions about someone else's doing.
     */
    public static final String OTHER_AGENCY = "other-agency";

    /**
     * Whether what matters in the event is still to come (1) or has already happened and is settled (0),
     * in [0, 1]. Optional: an appraisal that does not supply it is mapped as before it existed.
     *
     * <p>Fear and hope are prospect-based emotions in the OCC model (Ortony, Clore &amp; Collins 1988):
     * displeasure or pleasure about the prospect of an event; the reaction to an undesirable event that
     * has occurred is distress, to a desirable one joy. Without this check the mapper cannot tell a loss
     * that has happened from a threat still ahead, and read every bad, low-control event as fear (first
     * real-model run, finding 1: 16 of 16 loss appraisals). The first-run report names Scherer's
     * outcome-probability check as the appraisal information this stands for; the repository cites
     * Scherer (2001) for the checks, whose individual names were not checked (citation audit). Published
     * model for the prospect/outcome distinction; the name and the [0, 1] scale are design choices.
     */
    public static final String STILL_TO_COME = "still-to-come";

    private SecDimensions() {}
}
