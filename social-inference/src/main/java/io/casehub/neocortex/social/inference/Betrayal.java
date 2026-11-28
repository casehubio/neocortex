package io.casehub.neocortex.social.inference;

import java.util.List;

/** A hostile act after a run of co-operation: the co-operation that preceded it and the trust it cost. */
public record Betrayal(String betrayer, String betrayed, int round, EventRef defection,
                       List<EventRef> priorCooperation, double trustBefore, double trustAfter) {
}
