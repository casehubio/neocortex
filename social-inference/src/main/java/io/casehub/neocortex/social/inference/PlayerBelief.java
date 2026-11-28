package io.casehub.neocortex.social.inference;

/**
 * The observer's belief that one player is a traitor.
 *
 * @param player     the player
 * @param pTraitor   posterior marginal from the joint
 * @param prior      marginal implied by the constraints alone
 * @param certain    whether the role is known for certain (own role, fellow traitor, revealed, murdered)
 * @param alive      whether the player is still in the game, as far as the observer knows
 */
public record PlayerBelief(String player, double pTraitor, double prior, boolean certain, boolean alive) {
}
