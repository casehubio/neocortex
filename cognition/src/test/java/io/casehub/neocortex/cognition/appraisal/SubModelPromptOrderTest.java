package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.goal.DeductiveFormationContext;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.goal.LlmCrossAxisGoalEnricher;
import io.casehub.neocortex.cognition.goal.LlmDeductiveGoalFormationStrategy;
import io.casehub.neocortex.cognition.narrative.DerivedTheme;
import io.casehub.neocortex.cognition.narrative.NarrativeState;
import io.casehub.neocortex.cognition.strategy.StrategyLearningOrchestrator;
import io.casehub.neocortex.cognition.strategy.StrategyProfile;
import io.casehub.neocortex.memory.cbr.TrendProfile;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fix 1 beyond the appraisal: every map-driven block of a sub-model prompt in {@code cognition} prints in
 * key order and without full-precision numbers, so the same state gives the same prompt in every JVM.
 */
class SubModelPromptOrderTest {

    static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    static DriveProfile drives() {
        return new DriveProfile("ava", "t", Map.of(
                DriveAxis.CURIOSITY, new DriveIntensity(DriveAxis.CURIOSITY, 0.123456789, "gap"),
                DriveAxis.AFFILIATION, new DriveIntensity(DriveAxis.AFFILIATION, 0.7, "alone"),
                DriveAxis.COMPETENCE, new DriveIntensity(DriveAxis.COMPETENCE, 0.3, "x"),
                DriveAxis.AUTONOMY, new DriveIntensity(DriveAxis.AUTONOMY, 0.2, "y")), 0.5, DriveAxis.AFFILIATION, T0);
    }

    static Object call(Object target, Class<?> type, String name, Object... args) throws Exception {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(name);
    }

    @Test
    void deductiveGoalFormationListsDrivesInKeyOrder() throws Exception {
        var ctx = new DeductiveFormationContext("ava", "t", drives(), null, List.of(), List.of(), null, List.of(), 3);
        String msg = (String) call(null, LlmDeductiveGoalFormationStrategy.class, "buildUserMessage", ctx);
        assertThat(msg).startsWith("Drives:\n- AFFILIATION: 0.70 (alone)\n- AUTONOMY: 0.20 (y)\n"
                                   + "- COMPETENCE: 0.30 (x)\n- CURIOSITY: 0.12 (gap)\n");
    }

    @Test
    void crossAxisEnrichmentListsAxesInKeyOrderWithTwoDecimals() throws Exception {
        var theme = new DerivedTheme("th", T0, null, List.of(), "belonging", 0.5,
                                     Map.of(DriveAxis.CURIOSITY, 0.3333333333, DriveAxis.AFFILIATION, -0.25), List.of());
        var enricher = new LlmCrossAxisGoalEnricher(null);
        var proposal = proposal();
        String msg = (String) call(enricher, LlmCrossAxisGoalEnricher.class, "buildPrompt", proposal,
                                   new NarrativeState("ava", "t", io.casehub.neocortex.cognition.narrative.NarrativeScope.values()[0], List.of(), T0, 0), theme);
        assertThat(msg).contains("Axes: AFFILIATION -0.25, CURIOSITY 0.33\n");
    }

    @Test
    void strategyReflectionListsDimensionsAndTrendsInKeyOrder() throws Exception {
        var profile = new StrategyProfile("ava", "t", Map.of("warmth", 0.5, "brevity", 0.25, "formality", 0.75),
                                          List.of(), T0, 3);
        var trends = new TrendProfile(Map.of("z_metric", 0.1, "a_metric", -0.2));
        String msg = (String) call(null, StrategyLearningOrchestrator.class, "buildReflectionPromptText",
                                   profile, trends, List.of(), "");
        assertThat(msg).contains("  brevity = 0.25\n  formality = 0.75\n  warmth = 0.50\n");
        assertThat(msg.indexOf("a_metric")).isLessThan(msg.indexOf("z_metric"));
    }

    static DriveGoalProposal proposal() {
        return new DriveGoalProposal(DriveAxis.AFFILIATION, "g", "a goal", "why", 0.5, null, null);
    }
}
