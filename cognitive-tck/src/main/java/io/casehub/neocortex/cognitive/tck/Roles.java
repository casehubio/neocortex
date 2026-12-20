package io.casehub.neocortex.cognitive.tck;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/**
 * Which model runs which operation in a run of the kit: role to model, one model for all unless a role says
 * otherwise. A run records the model of every role it used.
 *
 * <p>One role exists today, {@link #CHARACTER}: the model that is sent the system prompt and the situation and
 * writes the character's passage. It is the only call the kit makes. In the emergent arm the engine's own model
 * seams (appraisal and the rest) are filled by scripted stand-ins, which a run records as {@link #SCRIPTED}; when
 * a model first writes stored state, that seam becomes a role here.
 */
public record Roles(String defaultModel, Map<String, String> byRole) {

    public static final String CHARACTER = "character";
    /** What a run records for a seam of the engine that no model filled. */
    public static final String ENGINE = "engine", SCRIPTED = "scripted";

    public Roles {
        if (defaultModel == null || defaultModel.isBlank()) {throw new IllegalArgumentException("a roles file names a default model");}
        byRole = Map.copyOf(byRole);
    }

    /** One model for every role. */
    public static Roles all(String model) {return new Roles(model, Map.of());}

    /** A roles file: {@code default: <model>} and, optionally, {@code roles: {<role>: <model>}}. */
    @SuppressWarnings("unchecked")
    public static Roles load(Path file) {
        try {
            Map<String, Object> doc = new YAMLMapper().readValue(file.toFile(), new TypeReference<>() {});
            var roles = new TreeMap<String, String>();
            if (doc.get("roles") != null) {((Map<String, Object>) doc.get("roles")).forEach((k, v) -> roles.put(k, String.valueOf(v)));}
            return new Roles(doc.get("default") == null ? null : String.valueOf(doc.get("default")), roles);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A model name, or the path of a roles file (a name ending in {@code .yaml}). */
    public static Roles of(String modelOrFile) {return modelOrFile.endsWith(".yaml") ? load(Path.of(modelOrFile)) : all(modelOrFile);}

    public String model(String role) {return byRole.getOrDefault(role, defaultModel);}
}
