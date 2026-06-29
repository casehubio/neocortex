package io.casehub.rag;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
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

    @Test
    void nullBodyThrows() {
        assertThrows(IllegalArgumentException.class,
            () -> new ExtractionResult(null, Map.of()));
    }

    @Test
    void metadataIsDefensivelyCopied() {
        var mutable = new HashMap<String, String>();
        mutable.put("key", "value");
        var result = new ExtractionResult("body", mutable);
        mutable.put("key2", "value2");
        assertEquals(1, result.metadata().size());
        assertTrue(result.metadata().containsKey("key"));
        assertFalse(result.metadata().containsKey("key2"));
    }

    @Test
    void metadataIsUnmodifiable() {
        var result = new ExtractionResult("body", Map.of("key", "value"));
        assertThrows(UnsupportedOperationException.class,
            () -> result.metadata().put("new", "value"));
    }
}
