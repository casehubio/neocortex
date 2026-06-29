package io.casehub.rag;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ExtractionResultTest {
    @Test
    void backwardCompatibleConstructor() {
        var result = new ExtractionResult("body", Map.of("key", "val"));
        assertEquals(Map.of(), result.listMetadata());
    }

    @Test
    void fullConstructorWithListMetadata() {
        var result = new ExtractionResult("body", Map.of("domain", "jvm"),
            Map.of("tags", List.of("cdi", "quarkus")));
        assertEquals(List.of("cdi", "quarkus"), result.listMetadata().get("tags"));
    }

    @Test
    void listMetadataIsImmutable() {
        var result = new ExtractionResult("body", Map.of(),
            Map.of("tags", List.of("one")));
        assertThrows(UnsupportedOperationException.class,
            () -> result.listMetadata().put("new", List.of()));
    }
}
