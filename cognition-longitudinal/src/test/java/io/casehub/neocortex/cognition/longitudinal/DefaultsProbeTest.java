package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;

@Tag("probe")
class DefaultsProbeTest {
    @Test
    void probe() {
        for (var profile : Profiles.values()) {
            var p = pipeline(profile, null);
            var rec = Scenarios.run(p, "probe-" + profile, 20, MINUTE, steady(MILD_NEG, T_MILD_NEG, 20), "sam");
            var d = p.defaults.forAgentOrDefaults(LongRunPipeline.TENANT, AGENT);
            Report.println("DP " + profile + " pool=" + d.cognitiveResourcePoolConfig()
                    + " fatigue=" + (d.searchBudgetConfig() != null ? d.searchBudgetConfig().fatigueEffects() : null)
                    + " extremePeak=" + (d.searchBudgetConfig() != null ? d.searchBudgetConfig().extremePeak() : null)
                    + " hab=" + d.habituationConfig() + " baseline=" + d.moodBaseline()
                    + " reg=" + p.model.regulationLog.size() + " calls=" + p.model.callCounts()
                    + " poolEnd=" + rec.lastD("pool"));
        }
    }
}
