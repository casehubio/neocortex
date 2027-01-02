package io.casehub.neocortex.generation.bioml.provenance;

public record ProvenanceEntry(AtomAddress atom, SourceLocation source, String derivationRule) {}
