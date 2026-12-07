package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveSource;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ColdStartIntegrationTest {

    private static final DriveSource NOOP = (a, t) -> new DriveIntensity(DriveAxis.CURIOSITY, 0.0, "none");

    @Test
    void callsSeederOnFirstTickOnly() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            callCount.incrementAndGet();
            return new SeedResult(5, 3, false);
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(1, callCount.get());
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(1, callCount.get());
    }

    @Test
    void callsSeederPerAgent() {
        var agents = new HashSet<String>();
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            agents.add(agentId);
            return new SeedResult(1, 1, false);
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", Set.of());
        core.tick("agent2", "tenant1", Set.of());
        assertEquals(2, agents.size());
    }

    @Test
    void skipsWhenDisabled() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            callCount.incrementAndGet();
            return new SeedResult(1, 1, false);
        };
        var core = buildCore(seeder, false);
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(0, callCount.get());
    }

    @Test
    void retriesOnFailure() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            int n = callCount.incrementAndGet();
            if (n == 1) throw new RuntimeException("store failure");
            return new SeedResult(5, 3, false);
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(1, callCount.get());
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(2, callCount.get());
    }

    @Test
    void skipsWhenAlreadySeeded() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            callCount.incrementAndGet();
            return SeedResult.ALREADY_SEEDED;
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(1, callCount.get());
        core.tick("agent1", "tenant1", Set.of());
        assertEquals(1, callCount.get());
    }

    private CognitionCore buildCore(ColdStartSeeder seeder, boolean enabled) {
        var mood = new MoodOrchestrator(MoodConfig.defaults());
        var drives = new DriveOrchestrator(NOOP, NOOP, NOOP, NOOP,
                mood, new DriveComposer(), DriveConfig.defaults());
        return CognitivePipelineBuilder.create(mood, drives)
                .config(CognitionConfig.none())
                .coldStartSeeder(seeder)
                .coldStartEnabled(enabled)
                .build();
    }
}
