package io.casehub.neocortex.social.inference;

import java.util.List;

/**
 * The consistency of the observer's own story: what it has claimed, to whom, and what each listener is known
 * to have seen. The cost of lying accumulates here as {@code strain}.
 *
 * @param claims              own claims
 * @param claimListenerPairs  total (claim, listener) pairs
 * @param contradictedPairs   pairs where the listener saw something that contradicts the claim
 * @param conflictingClaims   pairs of own claims that contradict each other (told to different listeners)
 * @param consistency         1 - contradictedPairs / claimListenerPairs (1 with no claims)
 * @param strain              contradictedPairs + conflictingClaims: accumulated cost of the story
 */
public record StoryState(List<ClaimStatus> claims, int claimListenerPairs, int contradictedPairs,
                         int conflictingClaims, double consistency, int strain) {
}
