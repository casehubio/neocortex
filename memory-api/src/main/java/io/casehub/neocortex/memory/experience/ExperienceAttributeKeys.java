package io.casehub.neocortex.memory.experience;

public final class ExperienceAttributeKeys {

    public static final String EVENT_TYPE = "event-type";
    public static final String TURN_ID = "turn-id";
    public static final String TIMESTAMP = "timestamp";
    public static final String SUBJECT = "subject";
    public static final String CAPABILITY = "capability";
    public static final String RESULT = "result";
    public static final String TARGET_AGENT = "target-agent";
    public static final String ROOM = "room";
    public static final String SOURCE_CHANNEL = "source-channel";
    public static final String OUTCOME_STATUS = "outcome-status";
    public static final String TRANSCRIPT_REF = "transcript-ref";
    public static final String TRANSCRIPT_REF_END = "transcript-ref-end";
    /**
     * Comma-separated list of related entity names. Indexed form: {@code related-entity-N} in EnrichmentAttributeKeys.
     */
    public static final String RELATED_ENTITIES = "related-entities";
    public static final String MENTIONED_ENTITIES = "mentioned-entities";
    public static final String PERIOD             = "period";
    public static final String DEVELOPMENTAL_PERIOD = "developmental-period";
    public static final String NARRATIVE_ROLE       = "narrative-role";
    public static final String AGENCY_THEMES        = "agency-themes";
    public static final String COMMUNION_THEMES     = "communion-themes";

    /**
     * Strips inline type tag from an entity reference.
     * {@code "Darwin[person]"} → {@code "Darwin"}, {@code "Bahia"} → {@code "Bahia"}, null → null.
     */
    public static String stripEntityType(String inlineTyped) {
        if (inlineTyped == null) {return null;}
        return inlineTyped.replaceAll("\\[.*?]", "").trim();
    }


    private ExperienceAttributeKeys() {}
}
