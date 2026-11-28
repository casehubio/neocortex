package io.casehub.neocortex.social.inference;

import java.util.List;

/** One observer's marginal role beliefs about every player, from the joint. */
public record RoleBeliefs(String observer, int eventsSeen, List<PlayerBelief> players) {
    public RoleBeliefs {
        players = List.copyOf(players);
    }

    public PlayerBelief of(String player) {
        return players.stream().filter(b -> b.player().equals(player)).findFirst()
                      .orElseThrow(() -> new IllegalArgumentException("unknown player " + player));
    }

    public double pTraitor(String player) {
        return of(player).pTraitor();
    }
}
