package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * What an agent holds about each person it interacts with, as plain values, by subject id.
 */
public record UserModelSnapshot(Map<String, Subject> subjects) {
    public UserModelSnapshot {
        subjects = Map.copyOf(subjects);
    }

    /**
     * The interaction record for one person: signals not yet folded in, totals so far, the profile, and
     * the trust held in them.
     *
     * <p>Format note: {@code trust} was added within format version 1. A snapshot written before it
     * has no {@code trust}; restoring it takes trust from {@code currentProfile.trust} when present,
     * otherwise the agent holds no trust in that person yet.
     */
    public record Subject(int pendingPositive, int pendingNegative, int pendingNeutral, int pendingInteractions,
                          String textBuffer, int bufferedSignals, int cumulativePositive,
                          int cumulativeNegative, int cumulativeNeutral, int totalInteractions,
                          @Nullable Instant lastInteraction, @Nullable Instant lastSynthesis,
                          @Nullable Instant lastActivity, @Nullable UserProfile currentProfile,
                          @Nullable RelationalTrust trust) {

        /** A record without trust (as written before trust was added). */
        public Subject(int pendingPositive, int pendingNegative, int pendingNeutral, int pendingInteractions,
                       String textBuffer, int bufferedSignals, int cumulativePositive,
                       int cumulativeNegative, int cumulativeNeutral, int totalInteractions,
                       @Nullable Instant lastInteraction, @Nullable Instant lastSynthesis,
                       @Nullable Instant lastActivity, @Nullable UserProfile currentProfile) {
            this(pendingPositive, pendingNegative, pendingNeutral, pendingInteractions, textBuffer, bufferedSignals,
                 cumulativePositive, cumulativeNegative, cumulativeNeutral, totalInteractions, lastInteraction,
                 lastSynthesis, lastActivity, currentProfile, null);
        }
    }
}
