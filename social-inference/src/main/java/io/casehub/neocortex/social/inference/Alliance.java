package io.casehub.neocortex.social.inference;

import java.util.List;

/** Sustained mutual co-operation between two players, with the events that built it. */
public record Alliance(String a, String b, double trustAB, double trustBA, int firstRound, int lastRound,
                       List<EventRef> supporting) {
}
