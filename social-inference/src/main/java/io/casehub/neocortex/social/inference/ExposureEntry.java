package io.casehub.neocortex.social.inference;

/**
 * How much one other player is estimated to suspect the observer.
 *
 * @param holder        the other player
 * @param suspicionOfMe estimated P(holder thinks the observer is a traitor)
 * @param displayed     the faithful-holder branch of that estimate
 * @param actOffset     log-odds shift from the holder's acts and the contradictions they saw
 */
public record ExposureEntry(String holder, double suspicionOfMe, double displayed, double actOffset) {
}
