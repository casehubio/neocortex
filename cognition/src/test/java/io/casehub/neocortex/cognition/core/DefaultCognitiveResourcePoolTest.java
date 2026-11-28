package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognitive.CognitiveResourcePoolConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DefaultCognitiveResourcePoolTest {

    private DefaultCognitiveResourcePool pool;

    @BeforeEach
    void setUp() {
        var config = CognitiveResourcePoolConfig.defaults();
        var defaults = CognitiveDefaults.empty("a1").withCognitiveResourcePoolConfig(config);
        var registry = EffectiveCognitiveDefaults.forTesting(defaults);
        pool = new DefaultCognitiveResourcePool(registry);
    }

    @Test
    void initially_zero_depletion() {
        assertEquals(0.0, pool.currentDepletion("a1", "t1"));
    }

    @Test
    void recordEffort_increases_depletion() {
        pool.recordEffort("a1", "t1", 1.0);
        assertTrue(pool.currentDepletion("a1", "t1") > 0.0);
    }

    @Test
    void depletion_uses_logarithmic_scaling() {
        pool.recordEffort("a1", "t1", 5.0);
        double depletion = pool.currentDepletion("a1", "t1");
        double expected = Math.log(1 + 5.0) / Math.log(1 + 10);
        assertEquals(expected, depletion, 1e-9);
    }

    @Test
    void recordRecovery_decreases_depletion() {
        pool.recordEffort("a1", "t1", 3.0);
        double before = pool.currentDepletion("a1", "t1");
        pool.recordRecovery("a1", "t1", 0.5);
        assertTrue(pool.currentDepletion("a1", "t1") < before);
    }

    @Test
    void recovery_floors_at_zero() {
        pool.recordEffort("a1", "t1", 0.1);
        pool.recordRecovery("a1", "t1", 10.0);
        assertEquals(0.0, pool.currentDepletion("a1", "t1"));
    }

    @Test
    void agents_are_isolated() {
        pool.recordEffort("a1", "t1", 5.0);
        assertEquals(0.0, pool.currentDepletion("a2", "t1"));
    }

    @Test
    void multi_source_effort_accumulates() {
        pool.recordEffort("a1", "t1", 1.0);
        pool.recordEffort("a1", "t1", 1.0);
        double expected = Math.log(1 + 2.0) / Math.log(1 + 10);
        assertEquals(expected, pool.currentDepletion("a1", "t1"), 1e-9);
    }

    @Test
    void net_contribution_effort_exceeds_recovery() {
        pool.recordEffort("a1", "t1", 3.0);
        double afterEffort = pool.currentDepletion("a1", "t1");
        pool.recordEffort("a1", "t1", 1.0);
        pool.recordRecovery("a1", "t1", 0.3);
        assertTrue(pool.currentDepletion("a1", "t1") > afterEffort);
    }

    @Test
    void negative_effort_ignored() {
        pool.recordEffort("a1", "t1", -5.0);
        assertEquals(0.0, pool.currentDepletion("a1", "t1"));
    }

    @Test
    void zero_effort_ignored() {
        pool.recordEffort("a1", "t1", 0.0);
        assertEquals(0.0, pool.currentDepletion("a1", "t1"));
    }

    @Test
    void anAgentLeftAloneRecoversWithTheClockHoweverOftenItIsAsked() {
        var now = new java.util.concurrent.atomic.AtomicReference<>(java.time.Instant.parse("2026-11-28T10:00:00Z"));
        var clock = new java.time.Clock() {
            @Override public java.time.ZoneId getZone() {return java.time.ZoneOffset.UTC;}
            @Override public java.time.Clock withZone(java.time.ZoneId zone) {return this;}
            @Override public java.time.Instant instant() {return now.get();}
        };
        var timed = new DefaultCognitiveResourcePool(io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults.forTesting(), clock);
        timed.recordEffort("a1", "t1", 5.0);
        double spent = timed.currentDepletion("a1", "t1");
        for (int i = 0; i < 100; i++) {timed.currentDepletion("a1", "t1");}
        assertEquals(spent, timed.currentDepletion("a1", "t1"), 1e-12, "asking does not restore anything");

        now.set(now.get().plus(java.time.Duration.ofMinutes(4)));
        double partly = timed.currentDepletion("a1", "t1");
        assertTrue(partly < spent && partly > 0.0);

        now.set(now.get().plus(java.time.Duration.ofMinutes(30)));
        assertEquals(0.0, timed.currentDepletion("a1", "t1"), 1e-12);

        timed.recordEffort("a1", "t1", 1.0);
        assertTrue(timed.currentDepletion("a1", "t1") > 0.0, "effort after a rest starts from nothing, not from before");
        assertTrue(timed.currentDepletion("a1", "t1") < partly);
    }
}
