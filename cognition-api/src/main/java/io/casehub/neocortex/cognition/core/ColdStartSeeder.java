package io.casehub.neocortex.cognition.core;

@FunctionalInterface
public interface ColdStartSeeder {
    SeedResult seed(String agentId, String tenantId);
}
