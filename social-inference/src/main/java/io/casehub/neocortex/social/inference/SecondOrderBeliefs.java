package io.casehub.neocortex.social.inference;

import java.util.List;

/** All second-order estimates held by one observer, holder by holder. */
public record SecondOrderBeliefs(String observer, List<SecondOrderBelief> beliefs) {
    public SecondOrderBeliefs {
        beliefs = List.copyOf(beliefs);
    }

    public SecondOrderBelief of(String holder, String about) {
        return beliefs.stream().filter(b -> b.holder().equals(holder) && b.about().equals(about)).findFirst()
                      .orElseThrow(() -> new IllegalArgumentException("no estimate for " + holder + " about " + about));
    }

    public double estimate(String holder, String about) {
        return of(holder, about).estimate();
    }
}
