package io.casehub.neocortex.cognition.psyche.review;

import java.util.ArrayList;
import java.util.List;

public record GateResult(boolean passed, String reason) {

    public static GateResult evaluate(List<DimensionGrade> dimensions, DimensionGrade crossCutting) {
        var all = new ArrayList<>(dimensions);
        all.add(crossCutting);

        boolean anyCritical = all.stream().anyMatch(d -> d.grade() == Grade.CRITICAL);
        if (anyCritical) {
            var critical = all.stream()
                    .filter(d -> d.grade() == Grade.CRITICAL)
                    .map(DimensionGrade::dimension)
                    .toList();
            return new GateResult(false, "CRITICAL dimensions: " + critical);
        }

        long weakCount = all.stream().filter(d -> d.grade() == Grade.WEAK).count();
        if (weakCount > 1) {
            return new GateResult(false, weakCount + " WEAK dimensions (max 1 allowed)");
        }

        return new GateResult(true, "All dimensions pass gate");
    }
}
