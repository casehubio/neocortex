package io.casehub.neocortex.memory.cbr;

import static io.casehub.neocortex.memory.cbr.FeatureValue.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;

class CbrFilterTest {

    @Test
    void contains_validValue() {
        var f = CbrFilter.contains("EARLY_AGGRESSION");
        assertThat(f).isInstanceOf(CbrFilter.Contains.class);
        assertThat(f.value()).isEqualTo("EARLY_AGGRESSION");
    }

    @Test
    void contains_nullRejected() {
        assertThatThrownBy(() -> CbrFilter.contains(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void containsAll_validValues() {
        var f = CbrFilter.containsAll(List.of("A", string("B")));
        assertThat(f.values()).containsExactly("A", string("B"));
    }

    @Test
    void containsAll_emptyRejected() {
        assertThatThrownBy(() -> CbrFilter.containsAll(List.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be empty");
    }

    @Test
    void containsAll_defensivelyCopied() {
        var list = new java.util.ArrayList<>(List.of("A"));
        var f = CbrFilter.containsAll(list);
        list.add("B");
        assertThat(f.values()).hasSize(1);
    }

    @Test
    void containsAny_validValues() {
        var f = CbrFilter.containsAny(List.of("X", string("Y")));
        assertThat(f.values()).containsExactly("X", string("Y"));
    }

    @Test
    void containsAny_emptyRejected() {
        assertThatThrownBy(() -> CbrFilter.containsAny(List.of()))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void hasMatch_validSubFields() {
        var f = CbrFilter.hasMatch(Map.of("type", string("FIRST_CONTACT"), "minute", number(3.2)));
        assertThat(f.subFields()).hasSize(2);
    }

    @Test
    void hasMatch_emptySubFieldsRejected() {
        assertThatThrownBy(() -> CbrFilter.hasMatch(Map.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be empty");
    }

    @Test
    void hasMatch_invalidSubFieldValueTypeRejected() {
        assertThatThrownBy(() -> CbrFilter.hasMatch(Map.of("bad", stringList("x"))))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must be String, Number, or NumericRange");
    }

    @Test
    void hasMatch_acceptsNumericRange() {
        var f = CbrFilter.hasMatch(Map.of("score", NumericRange.of(80, 90)));
        assertThat(f.subFields().get("score")).isInstanceOf(NumericRange.class);
    }

    @Test
    void hasMatch_defensivelyCopied() {
        var map = new java.util.HashMap<String, FeatureValue>();
        map.put("type", string("X"));
        var f = CbrFilter.hasMatch(map);
        map.put("extra", string("Y"));
        assertThat(f.subFields()).hasSize(1);
    }
}
