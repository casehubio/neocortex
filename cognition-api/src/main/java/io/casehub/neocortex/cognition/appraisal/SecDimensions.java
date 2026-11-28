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

    private SecDimensions() {}
}
