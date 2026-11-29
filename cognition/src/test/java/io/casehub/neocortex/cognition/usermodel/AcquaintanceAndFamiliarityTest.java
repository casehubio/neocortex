package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.PromptFraming;
import io.casehub.neocortex.cognition.prompt.UserModelPromptSection;
import io.casehub.neocortex.cognition.relationship.RelationshipStageConfig;
import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Knowing someone is not liking them. Acquaintance (how much the agent has seen of the other) grows
 * with every exchange whatever its tone; familiarity (how warmly the agent holds them, the value the
 * stage tiers read) grows with pleasant and neutral exposure and does not grow with unpleasant
 * exposure (long-run audit, finding 9); trust is the third, separate value.
 */
class AcquaintanceAndFamiliarityTest {

    static final String A = "ava", S = "sam", T = "t1";
    static final RelationshipStageConfig CONFIG = RelationshipStageConfig.defaults();

    static UserModelTrustTest.Rig rig(double rate, ConflictInterpretation conflict) {
        var clock = new UserModelTrustTest.MutableClock();
        var cbr = new InMemoryCbrRecordStore();
        var memory = new UserProfileMemory(cbr, UserModelConfig.defaults());
        memory.setClock(clock);
        var um = new UserModelOrchestrator(memory, UserModelConfig.defaults(), null, null, clock);
        um.setTrustDisposition((agent, tenant) -> new UserModelOrchestrator.TrustDisposition(rate, conflict));
        return new UserModelTrustTest.Rig(clock, cbr, um);
    }

    static UserModelTrustTest.Rig neutral() {
        return rig(0.5, ConflictInterpretation.NEUTRAL);
    }

    /** The familiarity formula as coded before this change, the reference for runs without a bad exchange. */
    static double previousFormula(int p, int n, int u) {
        int total = p + n + u;
        if (total == 0) {return 0.0;}
        double affect = (p * CONFIG.positiveWeight() - n * CONFIG.negativeWeight()) / total;
        double affectNorm = Math.max(0.0, Math.min(1.0, (affect + 1.0) / 2.0));
        return affectNorm * (1.0 - 1.0 / (1.0 + total * 0.1));
    }

    @Test
    void theInsulterBecomesKnownButNotLiked() {
        var r = neutral();
        double fam = Double.NaN, acq = -1;
        for (int i = 0; i < 50; i++) {
            r.exchange(QualitySignal.NEGATIVE, 0.5);
            var p = r.profile();
            if (i > 0) {
                assertThat(p.familiarityScore()).as("familiarity, insult %d", i + 1).isLessThanOrEqualTo(fam);
                assertThat(p.acquaintance()).as("acquaintance, insult %d", i + 1).isGreaterThan(acq);
            }
            fam = p.familiarityScore();
            acq = p.acquaintance();
        }
        assertThat(fam).isZero();
        assertThat(acq).isCloseTo(50.0 / 60.0, within(1e-12));
        assertThat(r.profile().relationshipStage()).isEqualTo("stranger");
    }

    @Test
    void aFriendlyRunIsUnchanged() {
        var r = neutral();
        int firstFriend = -1;
        for (int i = 1; i <= 30; i++) {
            r.exchange(QualitySignal.POSITIVE, 0.65);
            var p = r.profile();
            assertThat(p.familiarityScore()).as("exchange %d", i).isEqualTo(previousFormula(i, 0, 0));
            assertThat(p.acquaintance()).isEqualTo(previousFormula(i, 0, 0));
            if (firstFriend < 0 && "friend".equals(p.relationshipStage())) {firstFriend = i;}
        }
        assertThat(firstFriend).isEqualTo(15);
        // Neutral exchanges are mere exposure, as before.
        for (int u = 1; u < 40; u++) {
            assertThat(UserModelOrchestrator.computeFamiliarity(7, 0, u, CONFIG, 0))
                    .isEqualTo(previousFormula(7, 0, u));
        }
    }

    @Test
    void aNeutralDispositionReproducesTheNeutralFormulaExactly() {
        for (int p = 0; p < 25; p++) {
            for (int n = 0; n < 25; n += 3) {
                for (int u = 0; u < 10; u += 4) {
                    double five = UserModelOrchestrator.computeFamiliarity(p, n, u, CONFIG, 2);
                    assertThat(UserModelOrchestrator.computeFamiliarity(p, n, u, CONFIG, 2, 0.5)).isEqualTo(five);
                    assertThat(UserModelOrchestrator.computeFamiliarity(p, n, u, CONFIG, 2, 0.5,
                            ConflictInterpretation.NEUTRAL)).isEqualTo(five);
                }
            }
        }
    }

    @Test
    void theUserModelReadsTheAgentsDisposition() {
        var neutral = neutral();
        var repair = rig(0.5, ConflictInterpretation.REPAIR);
        for (var r : List.of(neutral, repair)) {
            for (int i = 0; i < 6; i++) {r.exchange(QualitySignal.POSITIVE, 0.5);}
            for (int i = 0; i < 4; i++) {r.exchange(QualitySignal.NEGATIVE, 0.5);}
        }
        assertThat(neutral.profile().familiarityScore())
                .isEqualTo(UserModelOrchestrator.computeFamiliarity(6, 4, 0, CONFIG, 0));
        assertThat(repair.profile().familiarityScore())
                .isEqualTo(UserModelOrchestrator.computeFamiliarity(6, 4, 0, CONFIG, 0, 0.5,
                        ConflictInterpretation.REPAIR))
                .isGreaterThan(neutral.profile().familiarityScore());
    }

    /** Each pair of acquaintance, familiarity and trust can diverge. */
    @Test
    void acquaintanceFamiliarityAndTrustDiverge() {
        // Known well, disliked, distrusted: the insulter.
        var insulter = neutral();
        for (int i = 0; i < 50; i++) {insulter.exchange(QualitySignal.NEGATIVE, 0.5);}
        var pi = insulter.profile();
        assertThat(pi.acquaintance()).isGreaterThan(0.8);
        assertThat(pi.familiarityScore()).isZero();
        assertThat(pi.trust().value()).isLessThan(0.01);

        // Liked, trusted, barely known: a warm first meeting.
        var meeting = neutral();
        meeting.exchange(QualitySignal.POSITIVE, 0.65);
        var pm = meeting.profile();
        assertThat(pm.acquaintance()).isLessThan(0.1);
        assertThat(pm.familiarityScore()).as("as warm as one exchange allows").isEqualTo(pm.acquaintance());
        assertThat(pm.trust().value()).isGreaterThan(RelationalTrust.NEUTRAL_PRIOR)
                                      .isGreaterThan(pm.familiarityScore() + 0.4);

        // Liked but distrusted: a charming person who let you down.
        var charmer = neutral();
        for (int i = 0; i < 20; i++) {charmer.exchange(QualitySignal.POSITIVE, 0.65);}
        double trustBefore = charmer.profile().trust().value();
        charmer.exchange(QualitySignal.NEGATIVE, 0.85);
        var pc = charmer.profile();
        assertThat(pc.familiarityScore()).isGreaterThan(0.6);
        assertThat(pc.trust().value()).isLessThan(trustBefore - 0.3).isLessThan(pc.familiarityScore());
        assertThat(pc.relationshipStage()).as("the stage reads the lesser, trust").isNotEqualTo("friend");
    }

    @Test
    void oneInsultInAFriendlyHistoryDipsFamiliaritySlightly() {
        double before = UserModelOrchestrator.computeFamiliarity(20, 0, 0, CONFIG, 0);
        double after = UserModelOrchestrator.computeFamiliarity(20, 1, 0, CONFIG, 0);
        assertThat(after).isLessThan(before).isGreaterThan(before - 0.05);
    }

    /** A trusting agent's good exchanges do not bank warmth that hides a later bad one. */
    @Test
    void aBadExchangeLowersFamiliarityWhateverTheDisposition() {
        for (double rate : new double[]{0.0, 0.3, 0.5, 0.7, 0.9, 1.0}) {
            for (var conflict : ConflictInterpretation.values()) {
                double before = UserModelOrchestrator.computeFamiliarity(20, 0, 0, CONFIG, 0, rate, conflict);
                double after = UserModelOrchestrator.computeFamiliarity(20, 1, 0, CONFIG, 0, rate, conflict);
                assertThat(after).as("rate %s, %s", rate, conflict).isLessThan(before);
            }
        }
    }

    @Test
    void warmthAfterALongHostileHistoryRecoversGradually() {
        var series = new ArrayList<Double>();
        for (int p = 0; p <= 300; p++) {series.add(UserModelOrchestrator.computeFamiliarity(p, 50, 0, CONFIG, 0));}
        for (int i = 1; i < series.size(); i++) {
            assertThat(series.get(i)).isGreaterThanOrEqualTo(series.get(i - 1));
            assertThat(series.get(i) - series.get(i - 1)).as("no jump at %d", i).isLessThan(0.02);
        }
        assertThat(series.get(1)).as("not instantly").isZero();
        assertThat(series.get(10)).isLessThan(0.05);
        assertThat(series.get(300)).as("not never").isGreaterThan(0.6);
    }

    @Test
    void familiarityIsContinuousAcrossZeroNetAffect() {
        for (int p = 0; p < 60; p++) {
            for (int n = 0; n < 60; n++) {
                for (int u : new int[]{0, 5}) {
                    double c = UserModelOrchestrator.computeFamiliarity(p, n, u, CONFIG, 0);
                    // One more exchange moves familiarity by at most 1.5 / (exchanges + 10): no step anywhere.
                    double bound = 1.5 / (p + n + u + 10);
                    assertThat(Math.abs(UserModelOrchestrator.computeFamiliarity(p, n + 1, u, CONFIG, 0) - c))
                            .isLessThanOrEqualTo(bound);
                    assertThat(Math.abs(UserModelOrchestrator.computeFamiliarity(p + 1, n, u, CONFIG, 0) - c))
                            .isLessThanOrEqualTo(bound);
                }
            }
        }
    }

    @Test
    void thePromptCanSayTheCharacterKnowsSomeoneWellAndDislikesThem() {
        var r = neutral();
        var section = new UserModelPromptSection(r.um());
        var ctx = new CognitionRenderContext(A, T, S);
        r.exchange(QualitySignal.NEGATIVE, 0.5);
        String early = section.render(ctx);
        assertThat(early).contains("You barely know sam.");
        for (int i = 0; i < 49; i++) {r.exchange(QualitySignal.NEGATIVE, 0.5);}
        String late = section.render(ctx);
        assertThat(late).contains("Relationship stage: stranger").contains("You know sam well and dislike them.");

        var f = neutral();
        var fs = new UserModelPromptSection(f.um());
        for (int i = 0; i < 20; i++) {f.exchange(QualitySignal.POSITIVE, 0.65);}
        String friendly = fs.render(ctx);
        assertThat(friendly).contains("You know sam well and are close to them.");
        for (var text : List.of(early, late, friendly)) {
            assertThat(PromptFraming.instructionsIn(text)).as(text).isEmpty();
        }
    }

    @Test
    void theSameExchangesGiveTheSameValues() {
        var a = neutral();
        var b = neutral();
        for (var r : List.of(a, b)) {
            UserModelTrustTest.arc(r);
            for (int i = 0; i < 10; i++) {r.exchange(QualitySignal.NEUTRAL, 0.0);}
        }
        assertThat(a.profile().familiarityScore()).isEqualTo(b.profile().familiarityScore());
        assertThat(a.profile().acquaintance()).isEqualTo(b.profile().acquaintance());
        assertThat(a.profile().trust()).isEqualTo(b.profile().trust());
    }

    @Test
    void acquaintanceIsRestoredWithTheAgent() {
        var r = neutral();
        for (int i = 0; i < 12; i++) {r.exchange(QualitySignal.NEGATIVE, 0.5);}
        var snapshot = r.um().snapshot(A, T);
        var fresh = neutral();
        fresh.clock().now = r.clock().now;
        fresh.um().restore(A, T, snapshot);
        var restored = fresh.um().currentProfile(A, S, T);
        assertThat(restored.acquaintance()).isEqualTo(r.profile().acquaintance());
        assertThat(restored.familiarityScore()).isEqualTo(r.profile().familiarityScore());
        var stored = new UserProfileMemory(r.cbr(), UserModelConfig.defaults()).lookup(A, S, T).orElseThrow();
        assertThat(stored.acquaintance()).isEqualTo(r.profile().acquaintance());
    }
}
