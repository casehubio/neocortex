package io.casehub.neocortex.cognition.social;

import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.social.inference.InferenceBias;
import io.casehub.neocortex.social.inference.InferenceParameters;

import java.util.List;

/**
 * How a personality reads social evidence: the same events move a suspicious person further
 * toward suspicion than a trusting one.
 *
 * <p>Every mapping here is a design choice. Their directions follow the facet definitions
 * (Krueger et al. 2012, PID-5) and the findings that people default to believing others
 * (Levine 2014) and weigh evidence that agrees with them more heavily; no published mapping
 * from these facets to these parameters has been checked. A facet at its midpoint of 0.5, or
 * absent, leaves the default in place.
 */
public final class SocialBiasDerivation {

    private SocialBiasDerivation() {}

    /**
     * <ul>
     *   <li><b>suspicion</b> — Suspiciousness above the midpoint, 0 at 0.5 and 1 at 1.0. This
     *       is the facet the agent's reading of others' feelings already uses.</li>
     *   <li><b>truth bias</b> — the default, falling to zero as Suspiciousness rises to 1 and
     *       rising to twice the default as it falls to 0.</li>
     *   <li><b>confirmation</b> — the default moved by the mean of Rigid Perfectionism and
     *       Perseveration: holding to a view once formed.</li>
     *   <li><b>primacy</b> — the default; nothing in the personality description bears on it.</li>
     * </ul>
     */
    public static InferenceBias derive(List<PersonalityFacet> facets) {
        InferenceBias base = InferenceBias.HUMAN_DEFAULT;
        double suspiciousness = score(facets, PersonalityFacet.SUSPICIOUSNESS);
        double holding = 0.5 * (score(facets, PersonalityFacet.RIGID_PERFECTIONISM)
                                + score(facets, PersonalityFacet.PERSEVERATION));
        double suspicion = clamp01(2.0 * (suspiciousness - 0.5));
        double truthBias = clamp01(base.truthBias() * 2.0 * (1.0 - suspiciousness));
        double confirmation = clamp01(base.confirmation() * 2.0 * holding);
        return new InferenceBias(suspicion, truthBias, confirmation, base.primacy());
    }

    /** The default parameters with this personality's biases. */
    public static InferenceParameters parameters(List<PersonalityFacet> facets) {
        return InferenceParameters.defaults().withBias(derive(facets));
    }

    private static double score(List<PersonalityFacet> facets, String name) {
        if (facets == null) {return 0.5;}
        return facets.stream().filter(f -> name.equals(f.facet())).findFirst()
                     .map(PersonalityFacet::score).orElse(0.5);
    }

    private static double clamp01(double x) {
        return Math.max(0.0, Math.min(1.0, x));
    }
}
