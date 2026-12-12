package io.casehub.neocortex.cognition.journal;

public interface CognitiveJournal {

    /** Records nothing and reports itself disabled, so producers can skip building entries. */
    CognitiveJournal NOOP = new CognitiveJournal() {
        @Override public void record(CognitiveEntry entry) {}

        @Override public boolean enabled() {return false;}

        @Override public String toString() {return "CognitiveJournal.NOOP";}
    };

    void record(CognitiveEntry entry);

    /**
     * Whether entries are wanted at all. Producers of costly entries (the per-hop signal trace)
     * check this first; a journal that records anything returns true.
     */
    default boolean enabled() {return true;}
}
