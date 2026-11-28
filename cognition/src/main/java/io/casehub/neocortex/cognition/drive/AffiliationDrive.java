package io.casehub.neocortex.cognition.drive;

import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public class AffiliationDrive implements DriveSource {

    private final UserModelOrchestrator userModelOrchestrator;
    private final double decayThreshold;
    private final Duration staleDuration;
    private volatile java.time.Clock clock;
    private final java.util.concurrent.ConcurrentHashMap<String, List<UserProfile>> lastProfilesByAgent = new java.util.concurrent.ConcurrentHashMap<>();


    public AffiliationDrive(UserModelOrchestrator userModelOrchestrator,
                            double decayThreshold, Duration staleDuration) {
        this(userModelOrchestrator, decayThreshold, staleDuration, java.time.Clock.systemUTC());
    }

    /** As the three-argument constructor, with staleness measured against {@code clock}. */
    public AffiliationDrive(UserModelOrchestrator userModelOrchestrator,
                            double decayThreshold, Duration staleDuration, java.time.Clock clock) {
        this.userModelOrchestrator = userModelOrchestrator;
        this.decayThreshold = decayThreshold;
        this.staleDuration = staleDuration;
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    /** Replaces the clock staleness is measured against. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    @Override
    public DriveIntensity evaluate(String agentId, String tenantId) {
        var profiles = userModelOrchestrator.activeProfiles(agentId, tenantId);
        lastProfilesByAgent.put(agentId, profiles);

        if (profiles.isEmpty()) {
            return new DriveIntensity(DriveAxis.AFFILIATION, 0.0, "no tracked subjects");
        }

        var now       = clock.instant();
        int neglected = 0;
        for (var profile : profiles) {
            boolean lowFamiliarity = profile.familiarityScore() < decayThreshold;
            boolean stale          = Duration.between(profile.lastInteraction(), now).compareTo(staleDuration) > 0;
            if (lowFamiliarity || stale) {neglected++;}
        }

        double intensity = Math.clamp((double) neglected / profiles.size(), 0.0, 1.0);
        String trigger   = neglected + " of " + profiles.size() + " relationships neglected";
        return new DriveIntensity(DriveAxis.AFFILIATION, intensity, trigger);}

    public @Nullable List<UserProfile> lastProfiles(String agentId) {
        return lastProfilesByAgent.get(agentId);
    }

    public @Nullable List<UserProfile> lastProfiles() {
        var values = lastProfilesByAgent.values();
        return values.isEmpty() ? null : values.iterator().next();
    }

}
