package io.casehub.neocortex.memory.cbr;

import io.casehub.neocortex.cognitive.Confidence;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** CBR values iterate their maps by key, whatever order they were built in (the scorer sums in that order). */
class StableMapsTest {

    @Test
    void featureMapsIterateInKeyOrder() {
        var forward = new LinkedHashMap<String, FeatureValue>();
        var backward = new LinkedHashMap<String, FeatureValue>();
        for (int i = 0; i < 40; i++) {forward.put("f" + i, FeatureValue.number(i));}
        for (int i = 39; i >= 0; i--) {backward.put("f" + i, FeatureValue.number(i));}
        var a = new CbrFeatureRecord("p", "s", "o", Confidence.stated(1, Instant.EPOCH), Map.copyOf(forward), null, null);
        var b = new CbrFeatureRecord("p", "s", "o", Confidence.stated(1, Instant.EPOCH), Map.copyOf(backward), null, null);
        var keys = new ArrayList<>(a.features().keySet());
        assertThat(new ArrayList<>(b.features().keySet())).isEqualTo(keys);
        var sorted = new ArrayList<>(keys);
        sorted.sort(null);
        assertThat(keys).isEqualTo(sorted);
        assertThat(a).isEqualTo(b);
    }
}
