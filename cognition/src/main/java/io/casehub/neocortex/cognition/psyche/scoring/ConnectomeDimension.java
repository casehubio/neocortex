package io.casehub.neocortex.cognition.psyche.scoring;

import io.casehub.neocortex.cognition.psyche.review.StoreContext;

@FunctionalInterface
public interface ConnectomeDimension {
    DimensionScore score(StoreContext ctx);
}
