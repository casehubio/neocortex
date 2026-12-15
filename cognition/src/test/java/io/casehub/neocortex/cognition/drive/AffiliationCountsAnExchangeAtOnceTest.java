package io.casehub.neocortex.cognition.drive;

import io.casehub.neocortex.cognition.usermodel.InteractionSignal;
import io.casehub.neocortex.cognition.usermodel.UserModelConfig;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfileMemory;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Predictions G1 to G5 of docs/research/2026-12-13-motive-system-protocol.md section 31: an exchange counts
 * for the need for company from when the host records it, not from the next tick with that person present.
 */
class AffiliationCountsAnExchangeAtOnceTest {

    static final class MovingClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
        void advance(Duration d) {now = now.plus(d);}
    }

    private final MovingClock clock = new MovingClock();
    private final UserModelOrchestrator userModel = userModel(clock);

    private static UserModelOrchestrator userModel(Clock clock) {
        var memory = mock(UserProfileMemory.class);
        when(memory.lookup(any(), any(), any())).thenReturn(Optional.empty());
        var um = new UserModelOrchestrator(memory, UserModelConfig.defaults(), null);
        um.setClock(clock);
        return um;
    }

    private AffiliationDrive drive(UserModelOrchestrator um) {
        return new AffiliationDrive(um, 0.5, Duration.ofHours(24), clock);
    }

    private void exchange(QualitySignal quality) {
        userModel.record(new InteractionSignal.CustomSignal("an exchange", quality), "W", "mara", "t");
    }

    @Test
    void g1_theContactViewShowsAnExchangeBeforeAnyTick() {
        assertThat(userModel.contacts("W", "t")).isEmpty();
        var before = userModel.activeProfiles("W", "t");
        exchange(QualitySignal.POSITIVE);
        var contacts = userModel.contacts("W", "t");
        assertThat(contacts).hasSize(1);
        assertThat(contacts.get(0).subjectId()).isEqualTo("mara");
        assertThat(contacts.get(0).lastExchange()).isEqualTo(clock.now);
        assertThat(contacts.get(0).positive()).isEqualTo(1);
        assertThat(userModel.activeProfiles("W", "t")).isEqualTo(before);
    }

    @Test
    void g2_anExchangeNotYetFoldedEndsTheAbsence() {
        exchange(QualitySignal.POSITIVE);
        userModel.tick("W", "mara", "t");
        clock.advance(Duration.ofHours(24));
        assertThat(drive(userModel).evaluate("W", "t").intensity()).as("a day apart").isCloseTo(0.632, within(0.001));

        exchange(QualitySignal.POSITIVE);
        clock.advance(Duration.ofHours(1));
        assertThat(drive(userModel).evaluate("W", "t").intensity()).as("an hour after an exchange, no tick for mara")
                .isCloseTo(1 - Math.exp(-1.0 / 576), within(1e-6));
    }

    @Test
    void g3_aFirstExchangeIsTrackedAtOnce() {
        exchange(QualitySignal.POSITIVE);
        clock.advance(Duration.ofHours(24));
        var read = drive(userModel).evaluate("W", "t");
        assertThat(read.trigger()).startsWith("1 relationship");
        assertThat(read.intensity()).isCloseTo(0.632, within(0.001));
    }

    @Test
    void g4_aNegativeExchangeNotYetFoldedShowsAsStrain() {
        exchange(QualitySignal.POSITIVE);
        userModel.tick("W", "mara", "t");
        double calm = drive(userModel).evaluate("W", "t").intensity();
        exchange(QualitySignal.NEGATIVE);
        double strained = drive(userModel).evaluate("W", "t").intensity();
        assertThat(calm).isCloseTo(0.0, within(1e-9));
        assertThat(strained).as("half the exchanges negative, just now").isCloseTo(AffiliationDrive.MAX_STRAIN * 0.5, within(1e-9));
    }

    @Test
    void g5_savedAndRestoredBetweenTheRecordAndTheFold() {
        exchange(QualitySignal.POSITIVE);
        userModel.tick("W", "mara", "t");
        clock.advance(Duration.ofHours(3));
        exchange(QualitySignal.NEGATIVE);
        var saved = userModel.snapshot("W", "t");
        var other = userModel(clock);
        other.restore("W", "t", saved);
        assertThat(other.contacts("W", "t")).isEqualTo(userModel.contacts("W", "t"));
        clock.advance(Duration.ofHours(2));
        assertThat(drive(other).evaluate("W", "t").intensity())
                .isCloseTo(drive(userModel).evaluate("W", "t").intensity(), within(1e-12));
    }
}
