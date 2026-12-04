package io.casehub.neocortex.cognition.settlement;

import io.casehub.neocortex.caps.CapsAttractor;
import io.casehub.neocortex.cognition.journal.EventRef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TickCapsSettlementTest {

    @Test
    void constructionCarriesAllFields() {
        var eventRef = EventRef.tick(1);
        var inputs = Map.of("threat", 0.8);
        var activations = Map.of("fight", 0.6, "freeze", 0.2);
        var rest = Map.of("fight", 0.1, "freeze", 0.1);
        var attractors = List.of(new CapsAttractor("action", "fight", 0.5, false, 1L));

        var settlement = new TickCapsSettlement(
                eventRef, inputs, activations, rest,
                attractors, 15, "CONVERGED", 0.85);

        assertThat(settlement.eventRef()).isEqualTo(eventRef);
        assertThat(settlement.inputs()).isEqualTo(inputs);
        assertThat(settlement.activations()).isEqualTo(activations);
        assertThat(settlement.rest()).isEqualTo(rest);
        assertThat(settlement.attractors()).hasSize(1);
        assertThat(settlement.iterations()).isEqualTo(15);
        assertThat(settlement.convergenceType()).isEqualTo("CONVERGED");
        assertThat(settlement.saturationRatio()).isEqualTo(0.85);
    }
}
