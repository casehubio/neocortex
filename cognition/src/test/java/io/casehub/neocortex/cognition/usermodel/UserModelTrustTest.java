package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.PromptFraming;
import io.casehub.neocortex.cognition.prompt.UserModelPromptSection;
import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Trust in a specific other inside the user model: updated by observed exchanges only, an input to
 * the relationship stage, saved with the agent, persisted with the profile and described in the prompt.
 */
class UserModelTrustTest {

    static final String A = "ava", S = "sam", T = "t1";

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-03-01T09:00:00Z");
        @Override public java.time.ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(java.time.ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }

    record Rig(MutableClock clock, InMemoryCbrRecordStore cbr, UserModelOrchestrator um) {
        void exchange(QualitySignal q, double size) {
            clock.now = clock.now.plus(Duration.ofMinutes(2));
            um.record(new InteractionSignal.CustomSignal("x", q, size), A, S, T);
            um.tick(A, S, T);
        }
        UserProfile profile() {return um.currentProfile(A, S, T);}
    }

    static Rig rig(double trustFormationRate) {
        var clock = new MutableClock();
        var cbr = new InMemoryCbrRecordStore();
        var memory = new UserProfileMemory(cbr, UserModelConfig.defaults());
        memory.setClock(clock);
        var um = new UserModelOrchestrator(memory, UserModelConfig.defaults(), null, null, clock);
        um.setTrustDisposition((agent, tenant) -> new UserModelOrchestrator.TrustDisposition(
                trustFormationRate, ConflictInterpretation.NEUTRAL));
        return new Rig(clock, cbr, um);
    }

    /** The scripted relationship arc of the longitudinal S10 scenario, as appraised conduciveness. */
    static List<String> arc(Rig r) {
        var stages = new ArrayList<String>();
        for (int i = 0; i < 20; i++) {r.exchange(QualitySignal.POSITIVE, 0.65); stages.add(r.profile().relationshipStage());}
        r.exchange(QualitySignal.NEGATIVE, 0.85); stages.add(r.profile().relationshipStage());
        for (int i = 0; i < 15; i++) {r.exchange(QualitySignal.NEGATIVE, 0.35); stages.add(r.profile().relationshipStage());}
        r.exchange(QualitySignal.POSITIVE, 0.45); stages.add(r.profile().relationshipStage());
        for (int i = 0; i < 40; i++) {r.exchange(QualitySignal.POSITIVE, 0.55); stages.add(r.profile().relationshipStage());}
        return stages;
    }

    @Test
    void noTrustIsHeldBeforeAnyGoodOrBadExchange() {
        var r = rig(0.7);
        assertThat(r.um.trust(A, S, T)).isEmpty();
        r.exchange(QualitySignal.NEUTRAL, 0.0);
        assertThat(r.um.trust(A, S, T)).isEmpty();
        r.exchange(QualitySignal.POSITIVE, 0.6);
        assertThat(r.um.trust(A, S, T)).isPresent();
        assertThat(r.um.trust(A, S, T).getAsDouble()).isGreaterThan(RelationalTrust.NEUTRAL_PRIOR);
    }

    @Test
    void theStageFallsBackOnABetrayalAndComesBackWithSustainedRepair() {
        var r = rig(0.7);
        var stages = arc(r);
        int build = stages.indexOf("friend");
        assertThat(build).as("friend reached in the friendly run").isBetween(0, 19);
        assertThat(stages.get(19)).isEqualTo("friend");
        assertThat(stages.subList(21, 23)).as("two exchanges after the betrayal").doesNotContain("friend");
        int repair = -1;
        for (int i = 36; i < stages.size(); i++) {if ("friend".equals(stages.get(i))) {repair = i - 36; break;}}
        assertThat(repair).as("friend regained with sustained repair").isPositive();
        assertThat(repair).as("repair slower than the first build").isGreaterThan(build);
    }

    @Test
    void trustDoesNotDriftWithoutEvents() {
        var r = rig(0.7);
        for (int i = 0; i < 5; i++) {r.exchange(QualitySignal.POSITIVE, 0.6);}
        double before = r.um.trust(A, S, T).getAsDouble();
        for (int i = 0; i < 100; i++) {
            r.clock.now = r.clock.now.plus(Duration.ofHours(1));
            r.um.tick(A, S, T);
        }
        assertThat(r.um.trust(A, S, T).getAsDouble()).isEqualTo(before);
    }

    @Test
    void aMoreTrustingAgentTrustsSooner() {
        var trusting = rig(0.7);
        var guarded = rig(0.2);
        for (int i = 0; i < 6; i++) {
            trusting.exchange(QualitySignal.POSITIVE, 0.6);
            guarded.exchange(QualitySignal.POSITIVE, 0.6);
        }
        assertThat(trusting.um.trust(A, S, T).getAsDouble()).isGreaterThan(guarded.um.trust(A, S, T).getAsDouble());
    }

    @Test
    void trustIsSavedAndRestoredWithTheAgent() {
        var r = rig(0.7);
        for (int i = 0; i < 8; i++) {r.exchange(QualitySignal.POSITIVE, 0.6);}
        r.exchange(QualitySignal.NEGATIVE, 0.85);
        var saved = r.um.relationalTrust(A, S, T);
        var snapshot = r.um.snapshot(A, T);

        var fresh = rig(0.7);
        fresh.clock.now = r.clock.now;
        fresh.um.restore(A, T, snapshot);
        assertThat(fresh.um.relationalTrust(A, S, T)).isEqualTo(saved);
        r.exchange(QualitySignal.POSITIVE, 0.6);
        fresh.exchange(QualitySignal.POSITIVE, 0.6);
        assertThat(fresh.um.relationalTrust(A, S, T)).isEqualTo(r.um.relationalTrust(A, S, T));
    }

    @Test
    void trustIsPersistedWithTheProfile() {
        var r = rig(0.7);
        for (int i = 0; i < 8; i++) {r.exchange(QualitySignal.POSITIVE, 0.6);}
        r.exchange(QualitySignal.NEGATIVE, 0.85);
        var memory = new UserProfileMemory(r.cbr, UserModelConfig.defaults());
        var stored = memory.lookup(A, S, T).orElseThrow();
        var held = r.um.relationalTrust(A, S, T);
        assertThat(stored.trust()).isNotNull();
        assertThat(stored.trust().value()).isEqualTo(held.value());
        assertThat(stored.trust().wariness()).isEqualTo(held.wariness());
        assertThat(stored.trust().betrayedFrom()).isEqualTo(held.betrayedFrom());
    }

    @Test
    void theSameExchangesGiveTheSameTrust() {
        var a = rig(0.7);
        var b = rig(0.7);
        arc(a);
        arc(b);
        assertThat(a.um.relationalTrust(A, S, T)).isEqualTo(b.um.relationalTrust(A, S, T));
    }

    @Test
    void thePromptSaysHowFarTheCharacterTrustsTheOtherAndWhetherItHasRecovered() {
        var r = rig(0.7);
        var section = new UserModelPromptSection(r.um);
        var ctx = new CognitionRenderContext(A, T, S);
        for (int i = 0; i < 20; i++) {r.exchange(QualitySignal.POSITIVE, 0.65);}
        String warm = section.render(ctx);
        assertThat(warm).contains("You trust sam");
        assertThat(warm).doesNotContain("let you down");
        r.exchange(QualitySignal.NEGATIVE, 0.85);
        String after = section.render(ctx);
        assertThat(after).contains("let you down").contains("not come back");
        for (var text : List.of(warm, after)) {
            assertThat(PromptFraming.instructionsIn(text)).as(text).isEmpty();
        }
    }
}
