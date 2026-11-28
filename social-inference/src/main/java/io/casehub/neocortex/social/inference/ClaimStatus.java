package io.casehub.neocortex.social.inference;

import java.util.List;

/**
 * One claim and how it stands with each listener.
 *
 * @param claimId         id
 * @param speaker         who made it
 * @param proposition     what was claimed
 * @param listeners       who heard it
 * @param contradictedFor listeners who, as far as the observer knows, saw something that contradicts it
 * @param resolved        null if unresolved, else whether it proved true
 * @param eventIndex      index of the claim in the observer's log
 */
public record ClaimStatus(String claimId, String speaker, Proposition proposition, List<String> listeners,
                          List<String> contradictedFor, Boolean resolved, int eventIndex) {
}
