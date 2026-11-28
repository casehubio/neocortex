package io.casehub.neocortex.social.inference;

/**
 * How much one piece of evidence moved one belief: the log of the posterior odds with the evidence over the
 * posterior odds with that evidence divided back out of the joint (everything else held). Positive points
 * toward traitor. Infinite when the evidence alone settled the role ({@code decisive}).
 */
public record EvidenceContribution(EventRef source, String description, double logLikelihoodRatio, boolean decisive) {

    public double oddsFactor() {
        return Math.exp(logLikelihoodRatio);
    }
}
