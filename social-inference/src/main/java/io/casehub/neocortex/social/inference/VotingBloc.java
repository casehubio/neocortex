package io.casehub.neocortex.social.inference;

import java.util.List;

/** Players whose banishment votes agree pairwise at or above the bloc threshold, with the votes as support. */
public record VotingBloc(List<String> members, double meanAgreement, List<Integer> rounds, List<EventRef> supporting) {
}
