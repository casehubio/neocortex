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


    /**
     * @param decayThreshold no longer read: the drive no longer thresholds familiarity (see
     *                       {@link #evaluate}); kept so existing configurations still construct it
     * @param staleDuration  time constant of the absence term
     */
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

    /**
     * Largest share of the need one relationship's hostility can leave unmet. One person's
     * hostility frustrates the need to belong without amounting to total isolation, so it is
     * not read as maximal longing for that person. Design choice.
     */
    public static final double MAX_STRAIN = 0.5;

    /**
     * Time constant over which the strain of hostile exchanges eases once they stop: the 30
     * minutes irritation takes to ease in the interaction dynamics. Design choice.
     */
    public static final Duration STRAIN_RECOVERY = Duration.ofMinutes(30);

    /**
     * How far the need to belong is unmet, averaged over the agent's tracked relationships.
     *
     * <p>The need is satisfied by frequent, pleasant contact and frustrated by its absence or by
     * aversive contact (Baumeister &amp; Leary 1995; published model for the principle). For each
     * relationship two parts are combined, {@code u = 1 − (1 − absence)(1 − strain)}:
     * <ul>
     *   <li>absence {@code = 1 − exp(−(Δt / staleDuration)²)}, Δt the time since the last exchange:
     *       zero just after contact, barely there an hour later, 0.63 after {@code staleDuration}
     *       (a day by default) and approaching 1 with diminishing increments after that;</li>
     *   <li>strain {@code = MAX_STRAIN × negative share × exp(−Δt / STRAIN_RECOVERY)}: the share of
     *       exchanges that were negative, which rises with diminishing increments as hostile
     *       exchanges accumulate, falls as positive ones are added, and eases once they stop.</li>
     * </ul>
     * The functional forms (a slow onset for absence, exponential easing for strain) and both
     * constants are design choices.
     *
     * <p>The earlier rule counted a relationship as neglected when its familiarity was below a
     * threshold. Familiarity is low both for a new friendship and for a hostile acquaintance, and
     * with one partner the drive was 0 or 1: the long-run audit found it at 1.0 for 299 of 300
     * mildly hostile exchanges and for the first nine exchanges of a friendship going well.
     */
    @Override
    public DriveIntensity evaluate(String agentId, String tenantId) {
        // The profiles are kept as read, for the snapshot. The need is computed from what is known as of
        // now: an exchange counts from when it was recorded, not from that person's next tick (protocol
        // section 31; engineering choice, the formula is untouched).
        lastProfilesByAgent.put(agentId, userModelOrchestrator.activeProfiles(agentId, tenantId));
        var profiles = userModelOrchestrator.contacts(agentId, tenantId);

        if (profiles.isEmpty()) {
            return new DriveIntensity(DriveAxis.AFFILIATION, 0.0, "no tracked subjects");
        }

        var now = clock.instant();
        double sum = 0.0;
        Duration longestApart = Duration.ZERO;
        double worstNegativeShare = 0.0;
        for (var profile : profiles) {
            var apart = Duration.between(profile.lastExchange(), now);
            if (apart.isNegative()) {apart = Duration.ZERO;}
            sum += unmet(profile, apart);
            if (apart.compareTo(longestApart) > 0) {longestApart = apart;}
            worstNegativeShare = Math.max(worstNegativeShare, negativeShare(profile));
        }

        double intensity = Math.clamp(sum / profiles.size(), 0.0, 1.0);
        String trigger = String.format(java.util.Locale.ROOT,
                "%d relationship%s; longest without contact %s; up to %.0f%% of exchanges negative",
                profiles.size(), profiles.size() == 1 ? "" : "s", describe(longestApart), 100 * worstNegativeShare);
        return new DriveIntensity(DriveAxis.AFFILIATION, intensity, trigger);
    }

    double unmet(UserModelOrchestrator.Contact profile, Duration apart) {
        double minutesApart = apart.toMillis() / 60_000.0;
        double staleMinutes = Math.max(1e-9, staleDuration.toMillis() / 60_000.0);
        double x = minutesApart / staleMinutes;
        double absence = 1.0 - Math.exp(-x * x);
        double strain = MAX_STRAIN * negativeShare(profile)
                        * Math.exp(-minutesApart / (STRAIN_RECOVERY.toMillis() / 60_000.0));
        return 1.0 - (1.0 - absence) * (1.0 - strain);
    }

    static double negativeShare(UserModelOrchestrator.Contact profile) {
        int total = profile.positive() + profile.negative() + profile.neutral();
        return total <= 0 ? 0.0 : (double) profile.negative() / total;
    }

    private static String describe(Duration d) {
        long minutes = d.toMinutes();
        if (minutes < 1) {return "under a minute";}
        if (minutes < 120) {return minutes + " min";}
        long hours = d.toHours();
        if (hours < 48) {return hours + " h";}
        return d.toDays() + " days";
    }

    public @Nullable List<UserProfile> lastProfiles(String agentId) {
        return lastProfilesByAgent.get(agentId);
    }

    public @Nullable List<UserProfile> lastProfiles() {
        var values = lastProfilesByAgent.values();
        return values.isEmpty() ? null : values.iterator().next();
    }

}
