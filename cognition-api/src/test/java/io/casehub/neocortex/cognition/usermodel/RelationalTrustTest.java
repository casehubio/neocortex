package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RelationalTrustTest {

    static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    static final double NEUTRAL_RATE = 0.5;

    static RelationalTrust good(RelationalTrust t, double size, double rate) {
        return t.after(QualitySignal.POSITIVE, size, rate, ConflictInterpretation.NEUTRAL, T0);
    }

    static RelationalTrust bad(RelationalTrust t, double size, double rate) {
        return t.after(QualitySignal.NEGATIVE, size, rate, ConflictInterpretation.NEUTRAL, T0);
    }

    static RelationalTrust build(int n, double rate) {
        var t = RelationalTrust.prior();
        for (int i = 0; i < n; i++) {t = good(t, 0.6, rate);}
        return t;
    }

    @Test
    void anEqualSizeBadEventMovesTrustMoreThanAGoodOne() {
        for (var start : new RelationalTrust[]{RelationalTrust.prior(), build(10, NEUTRAL_RATE), build(30, 0.9)}) {
            for (double size : new double[]{0.2, 0.5, 0.9}) {
                double gain = good(start, size, NEUTRAL_RATE).value() - start.value();
                double drop = start.value() - bad(start, size, NEUTRAL_RATE).value();
                assertThat(drop).as("from %.3f, size %.1f", start.value(), size).isGreaterThan(gain);
            }
        }
    }

    @Test
    void theSameBetrayalCostsMoreFromHighTrustThanFromLow() {
        var high = build(40, NEUTRAL_RATE);
        var low = bad(bad(RelationalTrust.prior(), 0.5, NEUTRAL_RATE), 0.5, NEUTRAL_RATE);
        assertThat(high.value()).isGreaterThan(low.value());
        double dropHigh = high.value() - bad(high, 0.85, NEUTRAL_RATE).value();
        double dropLow = low.value() - bad(low, 0.85, NEUTRAL_RATE).value();
        assertThat(dropHigh).isGreaterThan(dropLow);
        assertThat(bad(high, 0.85, NEUTRAL_RATE).betrayedFrom()).isEqualTo(high.value());
    }

    @Test
    void repairIsSlowerThanFormationAndOneActDoesNotUndoABetrayal() {
        double rate = 0.7;
        var fresh = RelationalTrust.prior();
        var built = build(20, rate);
        var betrayed = bad(built, 0.85, rate);
        // the same good acts, from the same trust level: before and after a betrayal
        var matched = new RelationalTrust(betrayed.value(), 0.0, 1, T0, null);
        double formationStep = good(matched, 0.6, rate).value() - matched.value();
        double repairStep = good(betrayed, 0.6, rate).value() - betrayed.value();
        assertThat(repairStep).isLessThan(formationStep);
        assertThat(good(betrayed, 1.0, rate).value()).isLessThan(built.value());

        int toRegain = 0;
        for (var t = betrayed; t.value() < built.value() && toRegain < 1000; toRegain++) {t = good(t, 0.6, rate);}
        int toBuild = 0;
        for (var t = fresh; t.value() < built.value(); toBuild++) {t = good(t, 0.6, rate);}
        assertThat(toRegain).isGreaterThan(0);
        assertThat(betrayed.wariness()).isGreaterThan(0.0);
        assertThat(betrayed.recovered()).isFalse();
        // sustained repair heals the wariness and trust comes back
        var repaired = betrayed;
        for (int i = 0; i < 200; i++) {repaired = good(repaired, 0.6, rate);}
        assertThat(repaired.value()).isGreaterThan(built.value());
        assertThat(repaired.recovered()).isTrue();
        assertThat(repaired.wariness()).isLessThan(betrayed.wariness());
    }

    @Test
    void aMoreTrustingDispositionFormsTrustFaster() {
        assertThat(build(10, 0.7).value()).isGreaterThan(build(10, 0.2).value());
    }

    @Test
    void conflictInterpretationScalesTheLoss() {
        var t = build(20, NEUTRAL_RATE);
        double repair = t.after(QualitySignal.NEGATIVE, 0.5, NEUTRAL_RATE, ConflictInterpretation.REPAIR, T0).value();
        double disengage = t.after(QualitySignal.NEGATIVE, 0.5, NEUTRAL_RATE, ConflictInterpretation.DISENGAGE, T0).value();
        assertThat(repair).isGreaterThan(disengage);
    }

    @Test
    void aNeutralEventIsNoEvidence() {
        var t = build(5, NEUTRAL_RATE);
        assertThat(t.after(QualitySignal.NEUTRAL, 0.9, NEUTRAL_RATE, ConflictInterpretation.NEUTRAL, T0.plusSeconds(60)))
                .isEqualTo(t);
    }

    @Test
    void valuesStayInTheUnitInterval() {
        var t = RelationalTrust.prior();
        for (int i = 0; i < 500; i++) {t = bad(t, 1.0, 0.05);}
        assertThat(t.value()).isBetween(0.0, 1.0);
        for (int i = 0; i < 5000; i++) {t = good(t, 1.0, 0.95);}
        assertThat(t.value()).isBetween(0.0, 1.0);
        assertThat(t.wariness()).isBetween(0.0, 1.0);
    }

    // --- history applied once: the appraisal that read the relationship already carries it (rationale §10.4)

    static RelationalTrust afterBetrayal() {
        var t = build(5, 0.7);
        t = t.after(QualitySignal.NEGATIVE, 0.85, 0.7, ConflictInterpretation.NEUTRAL, T0);
        return t;
    }

    @Test
    void aGoodExchangeAppraisedWithTheRelationshipInViewIsNotDiscountedByWarinessAgain() {
        var t = afterBetrayal();
        assertThat(t.wariness()).isGreaterThan(0.3);
        double m = 0.33;
        var aware = t.after(QualitySignal.POSITIVE, m, 0.7, ConflictInterpretation.NEUTRAL, T0, true);
        double expected = t.value() + RelationalTrust.FORMATION_GAIN * 0.7 * m * (1.0 - t.value());
        assertThat(aware.value()).isEqualTo(expected);
        // wariness still heals and the betrayal is still remembered
        assertThat(aware.wariness()).isEqualTo(t.wariness() * (1.0 - RelationalTrust.WARINESS_HEALING * m));
        assertThat(aware.betrayedFrom()).isEqualTo(t.betrayedFrom());
    }

    @Test
    void notDeclaredIsTodaysUpdateBitForBit() {
        var t = afterBetrayal();
        for (var q : new QualitySignal[]{QualitySignal.POSITIVE, QualitySignal.NEGATIVE, QualitySignal.NEUTRAL}) {
            assertThat(t.after(q, 0.4, 0.7, ConflictInterpretation.NEUTRAL, T0, false))
                    .isEqualTo(t.after(q, 0.4, 0.7, ConflictInterpretation.NEUTRAL, T0));
        }
    }

    @Test
    void theLossSideIsTheSameWhetherOrNotTheRelationshipWasRead() {
        var t = build(5, 0.7);
        assertThat(t.after(QualitySignal.NEGATIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, T0, true))
                .isEqualTo(t.after(QualitySignal.NEGATIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, T0));
    }

    @Test
    void aSignalDeclaresWhetherItsSizeWasAppraisedWithTheRelationshipInView() {
        assertThat(new InteractionSignal.CustomSignal("x", QualitySignal.POSITIVE, 0.3).relationshipAppraised()).isFalse();
        assertThat(new InteractionSignal.CustomSignal("x", QualitySignal.POSITIVE).relationshipAppraised()).isFalse();
        assertThat(new InteractionSignal.CustomSignal("x", QualitySignal.POSITIVE, 0.3, true).relationshipAppraised()).isTrue();
    }
}
