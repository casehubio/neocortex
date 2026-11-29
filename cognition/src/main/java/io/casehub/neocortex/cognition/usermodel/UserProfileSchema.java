package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.FeatureValue;
import io.casehub.neocortex.memory.cbr.CbrMatch;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

final class UserProfileSchema {

    static final String SUBJECT_ID = "subject_id";
    static final String RELATIONSHIP_STAGE = "relationship_stage";
    static final String FAMILIARITY_SCORE = "familiarity_score";
    static final String TOTAL_INTERACTIONS = "total_interactions";
    static final String POSITIVE_SIGNALS = "positive_signals";
    static final String NEGATIVE_SIGNALS = "negative_signals";
    static final String NEUTRAL_SIGNALS = "neutral_signals";
    static final String COMMUNICATION_STYLE = "communication_style";
    static final String TOPICS_OF_INTEREST = "topics_of_interest";
    static final String PREFERENCES = "preferences";
    static final String TRUST = "trust";
    static final String TRUST_WARINESS = "trust_wariness";
    static final String TRUST_EVENTS = "trust_events";
    static final String TRUST_LAST_EVENT_MS = "trust_last_event_ms";
    static final String TRUST_BETRAYED_FROM = "trust_betrayed_from";

    private UserProfileSchema() {}

    static Map<String, FeatureValue> toFeatures(UserProfile profile) {
        var features = new LinkedHashMap<String, FeatureValue>();
        features.put(SUBJECT_ID, FeatureValue.string(profile.subjectId()));
        features.put(RELATIONSHIP_STAGE, FeatureValue.string(profile.relationshipStage()));
        features.put(FAMILIARITY_SCORE, FeatureValue.number(profile.familiarityScore()));
        features.put(TOTAL_INTERACTIONS, FeatureValue.number(profile.totalInteractions()));
        features.put(POSITIVE_SIGNALS, FeatureValue.number(profile.positiveSignals()));
        features.put(NEGATIVE_SIGNALS, FeatureValue.number(profile.negativeSignals()));
        features.put(NEUTRAL_SIGNALS, FeatureValue.number(profile.neutralSignals()));
        if (profile.communicationStyle() != null) {
            features.put(COMMUNICATION_STYLE, FeatureValue.string(profile.communicationStyle()));
        }
        if (profile.topicsOfInterest() != null) {
            features.put(TOPICS_OF_INTEREST, FeatureValue.string(profile.topicsOfInterest()));
        }
        if (profile.preferences() != null) {
            features.put(PREFERENCES, FeatureValue.string(profile.preferences()));
        }
        var trust = profile.trust();
        if (trust != null) {
            features.put(TRUST, FeatureValue.number(trust.value()));
            features.put(TRUST_WARINESS, FeatureValue.number(trust.wariness()));
            features.put(TRUST_EVENTS, FeatureValue.number(trust.events()));
            if (trust.lastEvent() != null) {
                features.put(TRUST_LAST_EVENT_MS, FeatureValue.number(trust.lastEvent().toEpochMilli()));
            }
            if (trust.betrayedFrom() != null) {
                features.put(TRUST_BETRAYED_FROM, FeatureValue.number(trust.betrayedFrom()));
            }
        }
        return Map.copyOf(features);
    }

    static String toSummary(UserProfile profile) {
        return "Profile for " + profile.subjectId()
                + " [" + profile.relationshipStage()
                + ", familiarity=" + String.format("%.2f", profile.familiarityScore())
                + ", interactions=" + profile.totalInteractions() + "]";
    }

    /** {@code fallbackNow} stands in for {@code storedAt} when the store did not record one. */
    static UserProfile fromCase(CbrMatch<CbrRecord> scored, String agentId, String tenantId, Instant fallbackNow) {
        var features = scored.cbrRecord().features();
        var storedAt = scored.storedAt() != null ? scored.storedAt() : fallbackNow;

        return new UserProfile(
                agentId,
                stringVal(features, SUBJECT_ID, ""),
                tenantId,
                stringVal(features, RELATIONSHIP_STAGE, "stranger"),
                numberVal(features, FAMILIARITY_SCORE, 0.0),
                (int) numberVal(features, TOTAL_INTERACTIONS, 0),
                (int) numberVal(features, POSITIVE_SIGNALS, 0),
                (int) numberVal(features, NEGATIVE_SIGNALS, 0),
                (int) numberVal(features, NEUTRAL_SIGNALS, 0),
                storedAt,
                storedAt,
                null,
                stringVal(features, COMMUNICATION_STYLE, null),
                stringVal(features, TOPICS_OF_INTEREST, null),
                stringVal(features, PREFERENCES, null),
                null,
                Map.of(),
                trustOf(features));
    }

    private static @org.jspecify.annotations.Nullable RelationalTrust trustOf(Map<String, FeatureValue> features) {
        if (!(features.get(TRUST) instanceof FeatureValue.NumberVal v)) {return null;}
        Instant last = features.get(TRUST_LAST_EVENT_MS) instanceof FeatureValue.NumberVal ms
                       ? Instant.ofEpochMilli((long) ms.value()) : null;
        Double from = features.get(TRUST_BETRAYED_FROM) instanceof FeatureValue.NumberVal b ? b.value() : null;
        return new RelationalTrust(Math.max(0.0, Math.min(1.0, v.value())),
                                   Math.max(0.0, Math.min(1.0, numberVal(features, TRUST_WARINESS, 0.0))),
                                   (int) Math.max(0, numberVal(features, TRUST_EVENTS, 0)), last, from);
    }

    private static String stringVal(Map<String, FeatureValue> features, String key, String defaultVal) {
        var val = features.get(key);
        if (val instanceof FeatureValue.StringVal sv) {
            return sv.value();
        }
        return defaultVal;
    }

    private static double numberVal(Map<String, FeatureValue> features, String key, double defaultVal) {
        var val = features.get(key);
        if (val instanceof FeatureValue.NumberVal nv) {
            return nv.value();
        }
        return defaultVal;
    }
}
