package io.casehub.neocortex.cognition.psyche;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.jsontype.NamedType;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;
import com.fasterxml.jackson.databind.type.CollectionType;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * The JSON form of save points ({@link PsycheSnapshot}, the agent and store snapshots inside it) and
 * the canonical form used to compare two worlds.
 *
 * <p>{@link #mapper()} is a Jackson mapper with the {@code JavaTimeModule} (the setup
 * {@code AgentSnapshot} round-trips with), instants written as ISO strings, and type information for
 * the polymorphic value types that occur in store content: {@code CbrRecord},
 * {@code FeatureValue}, {@code FeatureField}, {@code SimilaritySpec} and {@code WarpingConstraint}
 * are written with an {@code "@type"} property naming the class ({@code CbrFeatureRecord},
 * {@code FeatureValue.StringVal}, ...).
 *
 * <p>{@link #canonical(Object)} writes a value so that equal states give byte-identical text:
 * object keys sorted at every level, map entries sorted by key, set elements sorted (by their own
 * canonical text), lists in their own order (every list in a save point is in a stable order:
 * by id, by key or by time), pretty-printed with a trailing newline. Hosts can diff two worlds by
 * diffing their canonical JSON; the tests compare runs with it.
 */
public final class PsycheJson {

    private PsycheJson() {}

    /** The mapper save points are written and read with. Thread-safe; do not reconfigure it. */
    public static ObjectMapper mapper() {
        return MAPPER;
    }

    /** {@code value} as JSON (compact). */
    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot write " + value.getClass().getName() + " as JSON", e);
        }
    }

    /** A world save point read back from {@link #write(Object)} or {@link #canonical(Object)} output. */
    public static PsycheSnapshot read(String json) {
        try {
            return MAPPER.readValue(json, PsycheSnapshot.class);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read a world save point", e);
        }
    }

    /** The canonical text of {@code value} (see the class description). */
    public static String canonical(Object value) {
        JsonNode tree = value instanceof JsonNode n ? n.deepCopy() : MAPPER.valueToTree(value);
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(sortKeys(tree)) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code value} as a detached JSON tree (how components are held inside a save point). */
    static JsonNode tree(Object value) {
        return MAPPER.valueToTree(value);
    }

    /** {@code node} written and parsed again: the form any JSON reader of it would see. */
    static JsonNode normalised(JsonNode node) {
        try {
            return MAPPER.readTree(MAPPER.writeValueAsString(node));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static <T> T fromTree(JsonNode node, Class<T> type) {
        try {
            return MAPPER.treeToValue(node, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("cannot read " + type.getName() + " from the save point: "
                                               + e.getOriginalMessage(), e);
        }
    }

    private static JsonNode sortKeys(JsonNode node) {
        if (node instanceof ObjectNode object) {
            var sorted = new TreeMap<String, JsonNode>();
            object.fields().forEachRemaining(e -> sorted.put(e.getKey(), sortKeys(e.getValue())));
            var out = MAPPER.createObjectNode();
            sorted.forEach(out::set);
            return out;
        }
        if (node instanceof ArrayNode array) {
            var out = MAPPER.createArrayNode();
            array.forEach(e -> out.add(sortKeys(e)));
            return out;
        }
        return node;
    }

    // ------------------------------------------------------------------------------------------

    /** Type information for an open or sealed hierarchy: {@code "@type": "<Outer.Inner>"}. */
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "@type")
    private interface Typed {}

    private static final List<Class<?>> TYPED_ROOTS = List.of(
            io.casehub.neocortex.memory.cbr.CbrRecord.class,
            io.casehub.neocortex.memory.cbr.FeatureValue.class,
            io.casehub.neocortex.memory.cbr.FeatureField.class,
            io.casehub.neocortex.memory.cbr.SimilaritySpec.class,
            io.casehub.neocortex.memory.cbr.WarpingConstraint.class);

    /** The record types of {@code CbrRecord}, which is not sealed. */
    private static final List<Class<?>> CBR_RECORD_TYPES = List.of(
            io.casehub.neocortex.memory.cbr.CbrFeatureRecord.class,
            io.casehub.neocortex.memory.cbr.CbrPlanRecord.class,
            io.casehub.neocortex.memory.cbr.CbrGuidanceRecord.class);

    // Declared after the type lists build() reads.
    private static final ObjectMapper MAPPER = build();

    private static ObjectMapper build() {
        var builder = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY);
        for (var root : TYPED_ROOTS) {builder.addMixIn(root, Typed.class);}
        var mapper = builder.build();
        var subtypes = new ArrayList<NamedType>();
        for (var root : TYPED_ROOTS) {
            for (var sub : root == io.casehub.neocortex.memory.cbr.CbrRecord.class ? CBR_RECORD_TYPES : permitted(root)) {
                subtypes.add(new NamedType(sub, typeName(sub)));
            }
        }
        mapper.registerSubtypes(subtypes.toArray(NamedType[]::new));
        var sets = new SimpleModule("world-sorted-sets");
        sets.setSerializerModifier(new BeanSerializerModifier() {
            @Override
            public JsonSerializer<?> modifyCollectionSerializer(SerializationConfig config, CollectionType type,
                                                               BeanDescription description, JsonSerializer<?> serializer) {
                return Set.class.isAssignableFrom(type.getRawClass()) ? new SortedSetSerializer() : serializer;
            }
        });
        mapper.registerModule(sets);
        return mapper;
    }

    private static List<Class<?>> permitted(Class<?> root) {
        var out = new ArrayList<Class<?>>();
        var subs = root.getPermittedSubclasses();
        if (subs == null) {return out;}
        for (var sub : subs) {
            if (sub.isInterface()) {out.addAll(permitted(sub));} else {out.add(sub);}
        }
        return out;
    }

    private static String typeName(Class<?> type) {
        var name = type.getName();
        return name.substring(name.lastIndexOf('.') + 1).replace('$', '.');
    }

    /** Writes a set with its elements sorted by their own JSON text, so a set's order never depends on hashing. */
    private static final class SortedSetSerializer extends JsonSerializer<Set<?>> {
        @Override
        public void serialize(Set<?> value, JsonGenerator gen, SerializerProvider provider) throws IOException {
            var elements = new ArrayList<JsonNode>();
            for (Object e : value) {elements.add(MAPPER.valueToTree(e));}
            var keyed = new TreeMap<String, List<JsonNode>>();
            for (var e : elements) {keyed.computeIfAbsent(MAPPER.writeValueAsString(sortKeys(e)), k -> new ArrayList<>()).add(e);}
            gen.writeStartArray();
            for (var group : keyed.values()) {
                for (var e : group) {gen.writeTree(e);}
            }
            gen.writeEndArray();
        }
    }
}
