package io.casehub.neocortex.generation.orchestrator;

public record UnresolvedRef(String refType, String refValue, String context) {

    @Override
    public String toString() {
        return refType + ":" + refValue + " (in " + context + ")";
    }
}
