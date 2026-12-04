package io.casehub.neocortex.cognition.settlement;

import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.cognition.journal.EventRef;

import java.util.List;
import java.util.Map;

public record TickCapsSettlement(
        EventRef eventRef,
        Map<String, Double> inputs,
        Map<String, Double> activations,
        Map<String, Double> rest,
        List<CapsAttractor> attractors,
        int iterations,
        String convergenceType,
        double saturationRatio
) {}
