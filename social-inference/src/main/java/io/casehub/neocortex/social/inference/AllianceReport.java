package io.casehub.neocortex.social.inference;

import java.util.List;

/** Structures over time derived from the observer's perceived events. Every structure carries its support. */
public record AllianceReport(List<DyadTrust> trust, List<Alliance> alliances, List<VotingBloc> blocs,
                             List<Betrayal> betrayals, List<VoteSwitch> voteSwitches, List<SayDoMismatch> sayDoMismatches) {

    public double trust(String truster, String trustee) {
        return trust.stream().filter(t -> t.truster().equals(truster) && t.trustee().equals(trustee))
                    .mapToDouble(DyadTrust::trust).findFirst().orElse(Double.NaN);
    }
}
