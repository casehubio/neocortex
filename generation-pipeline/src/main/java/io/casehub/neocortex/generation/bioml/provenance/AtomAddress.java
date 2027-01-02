package io.casehub.neocortex.generation.bioml.provenance;

public record AtomAddress(Kind kind, String id, String field) {
    public enum Kind {
        MEMORY_TEXT, MEMORY_ATTR, MEMORY_PAD, NODE_PROP, NODE_LABEL, EDGE
    }
}
