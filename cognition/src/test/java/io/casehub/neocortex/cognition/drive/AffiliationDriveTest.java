package io.casehub.neocortex.cognition.drive;

import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AffiliationDriveTest {

    private final Instant now = Instant.now();

    /**
     * The source reads the orchestrator's view as of now (protocol section 31); the mock offers the same
     * relationships through both the profiles and that view. Assertions are as they were.
     */
    private static void given(UserModelOrchestrator orchestrator, String agentId, String tenantId, List<UserProfile> profiles) {
        when(orchestrator.activeProfiles(agentId, tenantId)).thenReturn(profiles);
        when(orchestrator.contacts(agentId, tenantId))
                .thenReturn(profiles.stream().map(UserModelOrchestrator.Contact::of).toList());
    }

    private UserProfile profile(String subjectId, double familiarity, Instant lastInteraction) {
        return new UserProfile("agent-1", subjectId, "tenant-1", "established",
                familiarity, 10, 5, 2, 3, lastInteraction, now.minus(Duration.ofDays(30)),
                null, null, null, null, null, Map.of());
    }

    @Test
    void evaluate_noProfiles_zeroIntensity() {
        var orchestrator = mock(UserModelOrchestrator.class);
        given(orchestrator, "agent-1", "tenant-1", List.of());

        var drive = new AffiliationDrive(orchestrator, 0.4, Duration.ofDays(7));
        var result = drive.evaluate("agent-1", "tenant-1");

        assertThat(result.axis()).isEqualTo(DriveAxis.AFFILIATION);
        assertThat(result.intensity()).isEqualTo(0.0);
    }

    @Test
    void evaluate_decayingRelationships_positiveIntensity() {
        var orchestrator = mock(UserModelOrchestrator.class);
        given(orchestrator, "agent-1", "tenant-1", List.of(
                profile("user-1", 0.3, now.minus(Duration.ofDays(10))),
                profile("user-2", 0.2, now.minus(Duration.ofDays(14)))));

        var drive = new AffiliationDrive(orchestrator, 0.4, Duration.ofDays(7));
        var result = drive.evaluate("agent-1", "tenant-1");

        assertThat(result.intensity()).isGreaterThan(0.0);
    }

    @Test
    void evaluate_healthyRelationships_zeroIntensity() {
        var orchestrator = mock(UserModelOrchestrator.class);
        given(orchestrator, "agent-1", "tenant-1", List.of(
                profile("user-1", 0.9, now.minus(Duration.ofHours(2))),
                profile("user-2", 0.8, now.minus(Duration.ofHours(6)))));

        var drive = new AffiliationDrive(orchestrator, 0.4, Duration.ofDays(7));
        var result = drive.evaluate("agent-1", "tenant-1");

        // Was isEqualTo(0.0) under the familiarity threshold; the need is now graded, so recent,
        // mostly pleasant contact leaves it small but not exactly zero.
        assertThat(result.intensity()).isLessThan(0.1);
    }

    @Test
    void evaluate_mixedRelationships_partialIntensity() {
        var orchestrator = mock(UserModelOrchestrator.class);
        given(orchestrator, "agent-1", "tenant-1", List.of(
                profile("user-1", 0.9, now.minus(Duration.ofHours(2))),
                profile("user-2", 0.2, now.minus(Duration.ofDays(14)))));

        var drive = new AffiliationDrive(orchestrator, 0.4, Duration.ofDays(7));
        var result = drive.evaluate("agent-1", "tenant-1");

        // Was 0.5 exactly (one of two "neglected"); now the mean of a near-zero and a fully unmet
        // need (two weeks without contact against a seven-day constant: absence 1 - e^-4 = 0.98).
        assertThat(result.intensity()).isBetween(0.45, 0.5);
    }

    private UserProfile counts(int pos, int neg, int neutral, Instant last) {
        return new UserProfile("agent-1", "user-1", "tenant-1", "acquaintance", 0.2, pos + neg + neutral,
                pos, neg, neutral, last, now.minus(Duration.ofDays(1)), null, null, null, null, null, Map.of());
    }

    private double intensity(UserProfile p, java.time.Clock clock) {
        var orchestrator = mock(UserModelOrchestrator.class);
        given(orchestrator, "agent-1", "tenant-1", List.of(p));
        return new AffiliationDrive(orchestrator, 0.3, Duration.ofHours(24), clock).evaluate("agent-1", "tenant-1").intensity();
    }

    @Test
    void aNewFriendshipGoingWellLeavesLittleUnmet() {
        var clock = java.time.Clock.fixed(now, java.time.ZoneOffset.UTC);
        assertThat(intensity(counts(3, 0, 0, now), clock)).isLessThan(0.05);
    }

    @Test
    void hostilityFromOnePersonRaisesTheNeedWithDiminishingIncrementsAndNeverToTheTop() {
        var clock = java.time.Clock.fixed(now, java.time.ZoneOffset.UTC);
        double one = intensity(counts(1, 1, 0, now), clock);
        double five = intensity(counts(1, 5, 0, now), clock);
        double fifty = intensity(counts(1, 50, 0, now), clock);
        assertThat(five).isGreaterThan(one);
        assertThat(fifty).isGreaterThan(five);
        assertThat(fifty - five).isLessThan(five - one);
        assertThat(fifty).isLessThanOrEqualTo(AffiliationDrive.MAX_STRAIN + 1e-9);
    }

    @Test
    void strainRecoversWithPositiveExchangesAndWithTime() {
        var clock = java.time.Clock.fixed(now, java.time.ZoneOffset.UTC);
        double hostile = intensity(counts(0, 20, 0, now), clock);
        assertThat(intensity(counts(20, 20, 0, now), clock)).isLessThan(hostile);
        var later = java.time.Clock.fixed(now.plus(Duration.ofHours(5)), java.time.ZoneOffset.UTC);
        assertThat(intensity(counts(0, 20, 0, now), later)).isLessThan(0.3);
    }

    @Test
    void absenceRisesWithTimeApart() {
        var clock = java.time.Clock.fixed(now, java.time.ZoneOffset.UTC);
        double day = intensity(counts(5, 0, 0, now.minus(Duration.ofDays(1))), clock);
        double week = intensity(counts(5, 0, 0, now.minus(Duration.ofDays(2))), clock);
        assertThat(day).isCloseTo(1 - Math.exp(-1), within(1e-6));
        double hour = intensity(counts(5, 0, 0, now.minus(Duration.ofHours(1))), clock);
        assertThat(hour).isLessThan(0.01);
        assertThat(week).isGreaterThan(day).isLessThan(1.0);
    }

    @Test
    void lastProfiles_nullBeforeEvaluation() {
        var orchestrator = mock(UserModelOrchestrator.class);
        var drive        = new AffiliationDrive(orchestrator, 0.4, Duration.ofDays(7));
        assertThat(drive.lastProfiles()).isNull();
    }

    @Test
    void lastProfiles_cachedAfterEvaluation() {
        var orchestrator = mock(UserModelOrchestrator.class);
        var profiles     = List.of(profile("user-1", 0.3, now.minus(Duration.ofDays(10))));
        given(orchestrator, "a1", "t1", profiles);

        var drive = new AffiliationDrive(orchestrator, 0.4, Duration.ofDays(7));
        drive.evaluate("a1", "t1");

        assertThat(drive.lastProfiles()).isSameAs(profiles);
    }
}
