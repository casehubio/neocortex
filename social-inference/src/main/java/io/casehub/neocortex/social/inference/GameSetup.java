package io.casehub.neocortex.social.inference;

import java.util.HashSet;
import java.util.List;

/** The public constraints: who is playing and how many of them are traitors. */
public record GameSetup(List<String> players, int traitorCount) {
    public GameSetup {
        players = List.copyOf(players);
        if (players.size() < 2 || players.size() > 63) {
            throw new IllegalArgumentException("between 2 and 63 players supported, got " + players.size());
        }
        if (new HashSet<>(players).size() != players.size()) {
            throw new IllegalArgumentException("player ids must be unique");
        }
        if (traitorCount < 1 || traitorCount >= players.size()) {
            throw new IllegalArgumentException("traitorCount must be in [1, n-1], got " + traitorCount);
        }
    }

    int indexOf(String player) {
        int i = players.indexOf(player);
        if (i < 0) {
            throw new IllegalArgumentException("unknown player: " + player);
        }
        return i;
    }
}
