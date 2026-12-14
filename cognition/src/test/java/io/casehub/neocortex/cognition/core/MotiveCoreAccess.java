package io.casehub.neocortex.cognition.core;

/**
 * Test scope. Reaches the two package-private cold-start switches for the motive reader stage
 * ({@code docs/research/2026-12-13-motive-system-protocol.md}, section 13): the factory field a container sets
 * from {@code casehub.cognition.cold-start.enabled}, and the core's own registration, which the harness's builder
 * call does not make.
 */
public final class MotiveCoreAccess {

    private MotiveCoreAccess() {}

    public static void enableColdStart(CognitionCoreFactory factory) {factory.coldStartEnabledConfig = true;}

    public static void configureColdStart(CognitionCore core, ColdStartSeeder seeder) {core.configureColdStart(seeder);}
}
