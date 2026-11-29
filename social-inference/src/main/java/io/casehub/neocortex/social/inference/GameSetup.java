package io.casehub.neocortex.social.inference;

import java.util.HashSet;
import java.util.List;

/**
 * The public constraints and rules: who is playing, how many of them are traitors, and whether the traitors may
 * let a night pass without attempting a murder.
 *
 * @param traitorsMayAbstain rule variant. True: the traitors may choose not to murder, so a night with no murder
 *                           need not mean a shield stopped them. False: every night they aim at one faithful player
 *                           whose shield they do not know of. Null (a snapshot written before this field existed)
 *                           reads as true, the assumption that makes fewer things certain; whether the real format
 *                           allows abstention could not be confirmed (rationale, rule 2a).
 */
public record GameSetup(List<String> players, int traitorCount, Boolean traitorsMayAbstain) {

    public GameSetup(List<String> players, int traitorCount) {
        this(players, traitorCount, null);
    }

    public GameSetup {
        traitorsMayAbstain = traitorsMayAbstain == null ? Boolean.TRUE : traitorsMayAbstain;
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
