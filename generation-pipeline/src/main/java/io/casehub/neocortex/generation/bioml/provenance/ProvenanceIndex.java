package io.casehub.neocortex.generation.bioml.provenance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ProvenanceIndex {

    private final List<ProvenanceEntry> entries = new ArrayList<>();

    public void record(AtomAddress atom, SourceLocation source, String derivationRule) {
        entries.add(new ProvenanceEntry(atom, source, derivationRule));
    }

    public List<ProvenanceEntry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public List<ProvenanceEntry> forAtom(String id) {
        return entries.stream()
                .filter(e -> id.equals(e.atom().id()))
                .toList();
    }

    public List<ProvenanceEntry> forSource(String blockId) {
        return entries.stream()
                .filter(e -> blockId.equals(e.source().blockId()))
                .toList();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }
}
