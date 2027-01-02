package io.casehub.neocortex.generation.bioml.provenance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class ProvenanceSerializer {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ProvenanceSerializer() {}

    public static String serialize(ProvenanceIndex index) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("format", "provenance-v1");

        ArrayNode entries = root.putArray("entries");
        Map<String, Set<String>> sourceIndex = new LinkedHashMap<>();

        for (var entry : index.entries()) {
            ObjectNode e = entries.addObject();
            ObjectNode atom = e.putObject("atom");
            atom.put("kind", entry.atom().kind().name());
            atom.put("id", entry.atom().id());
            if (entry.atom().field() != null) atom.put("field", entry.atom().field());

            ObjectNode source = e.putObject("source");
            source.put("blockType", entry.source().blockType());
            source.put("blockId", entry.source().blockId());
            if (entry.source().field() != null) source.put("field", entry.source().field());

            e.put("derivationRule", entry.derivationRule());

            sourceIndex.computeIfAbsent(entry.source().blockId(), k -> new LinkedHashSet<>())
                    .add(entry.atom().id());
        }

        ObjectNode si = root.putObject("sourceIndex");
        sourceIndex.forEach((blockId, ids) -> {
            ArrayNode arr = si.putArray(blockId);
            ids.forEach(arr::add);
        });

        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize provenance", e);
        }
    }

    public static ProvenanceIndex deserialize(String json) {
        try {
            var root = MAPPER.readTree(json);
            var index = new ProvenanceIndex();
            for (var entry : root.get("entries")) {
                var atomNode = entry.get("atom");
                var sourceNode = entry.get("source");
                var atom = new AtomAddress(
                        AtomAddress.Kind.valueOf(atomNode.get("kind").asText()),
                        atomNode.get("id").asText(),
                        atomNode.has("field") && !atomNode.get("field").isNull()
                                ? atomNode.get("field").asText() : null);
                var source = new SourceLocation(
                        sourceNode.get("blockType").asText(),
                        sourceNode.get("blockId").asText(),
                        sourceNode.has("field") && !sourceNode.get("field").isNull()
                                ? sourceNode.get("field").asText() : null);
                index.record(atom, source, entry.get("derivationRule").asText());
            }
            return index;
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize provenance", e);
        }
    }
}
