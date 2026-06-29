package io.casehub.rag;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ChunkInputTest {
    @Test
    void backwardCompatibleConstructor() {
        var chunk = new ChunkInput("content", "doc-1", Map.of("key", "val"));
        assertEquals(Map.of(), chunk.listMetadata());
    }

    @Test
    void fullConstructorWithListMetadata() {
        var chunk = new ChunkInput("content", "doc-1", Map.of("domain", "jvm"),
            Map.of("tags", List.of("cdi", "quarkus")));
        assertEquals(List.of("cdi", "quarkus"), chunk.listMetadata().get("tags"));
    }

    @Test
    void listMetadataIsImmutable() {
        var chunk = new ChunkInput("content", "doc-1", Map.of(),
            Map.of("tags", List.of("one")));
        assertThrows(UnsupportedOperationException.class,
            () -> chunk.listMetadata().put("new", List.of()));
    }
}
