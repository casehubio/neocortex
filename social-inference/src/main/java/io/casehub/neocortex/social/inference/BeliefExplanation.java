package io.casehub.neocortex.social.inference;

import java.util.List;
import java.util.Locale;

/** Why the observer believes what it does about one player, from the evidence that moved the belief most. */
public record BeliefExplanation(String observer, String subject, double probability, double prior,
                                List<EvidenceContribution> contributions) {

    public BeliefExplanation {
        contributions = List.copyOf(contributions);
    }

    /** Second-person prose for a prompt. */
    public String render() {
        String verdict = verdict();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "You think %s %s (%.2f; base rate %.2f)", subject, verdict, probability, prior));
        List<EvidenceContribution> towards = contributions.stream()
                .filter(c -> probability >= prior ? c.logLikelihoodRatio() > 0 : c.logLikelihoodRatio() < 0)
                .limit(3).toList();
        List<EvidenceContribution> against = contributions.stream()
                .filter(c -> probability >= prior ? c.logLikelihoodRatio() < 0 : c.logLikelihoodRatio() > 0)
                .limit(1).toList();
        if (contributions.isEmpty() && (probability == 0.0 || probability == 1.0)) {
            return "You know " + subject + (probability == 1.0 ? " is a traitor." : " is faithful.");
        }
        if (towards.isEmpty()) {
            sb.append(", with no evidence moving you either way.");
            return sb.toString();
        }
        sb.append(" mainly because ");
        for (int i = 0; i < towards.size(); i++) {
            if (i > 0) {
                sb.append(i == towards.size() - 1 ? ", and " : ", ");
            }
            sb.append(towards.get(i).description()).append(factor(towards.get(i)));
        }
        if (!against.isEmpty()) {
            sb.append("; against that, ").append(against.get(0).description()).append(factor(against.get(0)));
        }
        sb.append('.');
        return sb.toString();
    }

    private static String factor(EvidenceContribution c) {
        if (c.decisive()) {
            return " (decisive)";
        }
        return String.format(Locale.ROOT, " (odds x%.2f)", c.oddsFactor());
    }

    private String verdict() {
        if (probability == 1.0) return "is certainly a traitor";
        if (probability == 0.0) return "is certainly faithful";
        if (probability >= 0.99) return "is almost certainly a traitor";
        if (probability <= 0.01) return "is almost certainly faithful";
        if (probability >= 0.8) return "is very likely a traitor";
        if (probability >= 0.55) return "is likely a traitor";
        if (probability >= prior * 1.25) return "is more suspect than the base rate";
        if (probability <= prior * 0.5) return "is probably faithful";
        if (probability <= prior * 0.8) return "is less suspect than the base rate";
        return "is about as suspect as anyone";
    }
}
