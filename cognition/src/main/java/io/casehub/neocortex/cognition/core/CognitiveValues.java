package io.casehub.neocortex.cognition.core;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.yaml.jackson.YamlMappers;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The sourced values of the cognitive model, read from {@value #RESOURCE}. Each has its source beside it in that
 * file and is named by its key in {@code docs/research/provenance-register.yaml}. A value without a label or a
 * source is refused: a number that shapes a mind does not load without saying where it comes from.
 */
public final class CognitiveValues {

    public static final String RESOURCE = "cognitive-values.yaml";

    private static final CognitiveValues SHIPPED = load(RESOURCE);

    /** One value and where it comes from. */
    public record Sourced(double value, String label, String source) {}

    private final Map<String, Sourced> values;

    private CognitiveValues(Map<String, Sourced> values) {
        this.values = Map.copyOf(values);
    }

    /** The values this module ships. */
    public static CognitiveValues shipped() {return SHIPPED;}

    private static CognitiveValues load(String resource) {
        try (InputStream in = CognitiveValues.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {throw new IllegalStateException("Resource not found: " + resource);}
            return read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static CognitiveValues read(InputStream in) throws IOException {
        JsonNode root = YamlMappers.create().readTree(in);
        var out = new LinkedHashMap<String, Sourced>();
        root.fields().forEachRemaining(e -> {
            var entry = e.getValue();
            if (!entry.path("value").isNumber()) {throw new IllegalArgumentException(e.getKey() + ": no value");}
            for (String field : new String[]{"label", "source"}) {
                if (entry.path(field).asText("").isBlank()) {throw new IllegalArgumentException(e.getKey() + ": no " + field);}
            }
            out.put(e.getKey(), new Sourced(entry.get("value").asDouble(), entry.get("label").asText(), entry.get("source").asText()));
        });
        return new CognitiveValues(out);
    }

    /** The value under this register key. */
    public double value(String key) {
        var held = values.get(key);
        if (held == null) {throw new IllegalArgumentException("No value '" + key + "' in " + RESOURCE);}
        return held.value();
    }
}
