package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.eidos.api.AmpdFacet;
import io.casehub.eidos.api.AmpdFacetShift;
import io.casehub.eidos.api.SituationalProfile;

import java.util.List;

/**
 * The four personality profiles of scenario 7, as eidos descriptors. The core derives each agent's
 * cognitive defaults from its descriptor on the first tick ({@code EffectiveCognitiveDefaults.updateBase}
 * via {@code EidosCognitiveProfileBridge}), which is the production route. Every profile carries the same
 * stress and flow situational profile so that differences in situational displacement come from
 * detection, not from authored deltas.
 */
public enum Profiles {

    NEUTRAL("collaborative", "principled", "measured", "semi-autonomous", "compromising", List.of()),

    ANXIOUS_CAUTIOUS("collaborative", "strict", "conservative", "directed", "avoiding", List.of(
            new AmpdFacet("Anxiousness", 85), new AmpdFacet("Emotional Lability", 60),
            new AmpdFacet("Withdrawal", 60), new AmpdFacet("Depressivity", 60),
            new AmpdFacet("Risk Taking", 15), new AmpdFacet("Suspiciousness", 50),
            new AmpdFacet("Separation Insecurity", 65), new AmpdFacet("Perseveration", 65))),

    BOLD_CALM("collaborative", "flexible", "bold", "autonomous", "collaborating", List.of(
            new AmpdFacet("Anxiousness", 15), new AmpdFacet("Emotional Lability", 15),
            new AmpdFacet("Withdrawal", 20), new AmpdFacet("Depressivity", 15),
            new AmpdFacet("Risk Taking", 75), new AmpdFacet("Suspiciousness", 20))),

    HOSTILE_LABILE("independent", "flexible", "bold", "autonomous", "competing", List.of(
            new AmpdFacet("Hostility", 85), new AmpdFacet("Emotional Lability", 85),
            new AmpdFacet("Suspiciousness", 75), new AmpdFacet("Callousness", 60),
            new AmpdFacet("Impulsivity", 70), new AmpdFacet("Anxiousness", 50)));

    final String socialOrient;
    final String ruleFollowing;
    final String riskAppetite;
    final String autonomy;
    final String conflictMode;
    final List<AmpdFacet> facets;

    Profiles(String socialOrient, String ruleFollowing, String riskAppetite, String autonomy,
             String conflictMode, List<AmpdFacet> facets) {
        this.socialOrient = socialOrient;
        this.ruleFollowing = ruleFollowing;
        this.riskAppetite = riskAppetite;
        this.autonomy = autonomy;
        this.conflictMode = conflictMode;
        this.facets = facets;
    }

    public AgentDescriptor descriptor(String agentId, String tenantId) {
        return descriptor(agentId, tenantId, socialOrient, ruleFollowing, riskAppetite, autonomy, conflictMode, facets);
    }

    /** The neutral profile's axes with the given PID-5 facets (scores 0-100), for reaction-size scenarios. */
    public static AgentDescriptor withFacets(String agentId, String tenantId, List<AmpdFacet> facets) {
        return descriptor(agentId, tenantId, "collaborative", "principled", "measured", "semi-autonomous",
                          "compromising", facets);
    }

    static AgentDescriptor descriptor(String agentId, String tenantId, String socialOrient, String ruleFollowing,
                                      String riskAppetite, String autonomy, String conflictMode, List<AmpdFacet> facets) {
        var stress = new SituationalProfile("stress", List.of(
                new AmpdFacetShift("Anxiousness", 15),
                new AmpdFacetShift("Emotional Lability", 10),
                new AmpdFacetShift("Hostility", 5)), "estimated");
        var flow = new SituationalProfile("flow", List.of(
                new AmpdFacetShift("Anxiousness", -10),
                new AmpdFacetShift("Risk Taking", 5)), "estimated");
        var disposition = AgentDisposition.builder()
                                          .socialOrient(socialOrient)
                                          .ruleFollowing(ruleFollowing)
                                          .riskAppetite(riskAppetite)
                                          .autonomy(autonomy)
                                          .conflictMode(conflictMode)
                                          .ampdFacets(facets)
                                          .situationalProfiles(stress, flow)
                                          .build();
        return AgentDescriptor.builder()
                              .agentId(agentId).name(agentId).description("longitudinal subject").version("1.0")
                              .slot("longitudinal").tenancyId(tenantId)
                              .disposition(disposition)
                              .build();
    }
}
