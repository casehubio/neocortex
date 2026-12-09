package io.casehub.neocortex.cognition.world.scoring;

import io.casehub.neocortex.cognition.world.review.StoreContext;

@FunctionalInterface
public interface ConnectomeDimension {
    DimensionScore score(StoreContext ctx);
}
