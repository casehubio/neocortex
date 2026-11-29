package io.casehub.neocortex.cognition.appraisal;

import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import org.jspecify.annotations.Nullable;

/**
 * What the agent holds about its interaction partner, as the user model has it: how well it knows them
 * and how warmly it holds them ({@code profile}), and how far it trusts them and whether a betrayal has
 * been recovered from ({@code trust}). Given to the appraisal so the relationship can be described in
 * graded terms instead of by a category word. Either part may be absent (no user-model tick yet, no
 * good or bad exchange yet).
 */
public record PartnerStanding(String partnerId, @Nullable UserProfile profile, @Nullable RelationalTrust trust) {

    public PartnerStanding {
        java.util.Objects.requireNonNull(partnerId, "partnerId");
    }

    /** Trust held on the evidence of at least one good or bad exchange, else null. */
    public @Nullable RelationalTrust evidencedTrust() {
        if (trust != null && trust.events() > 0) {return trust;}
        if (profile != null && profile.trust() != null && profile.trust().events() > 0) {return profile.trust();}
        return null;
    }
}
