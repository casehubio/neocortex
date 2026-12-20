package io.casehub.neocortex.cognitive.tck;

/**
 * The emergent arm's one way in: the cognitive engine's own prompt for an entry and form, with no briefing. An
 * implementation seeds the engine with the entry's character in the state the form names and returns what the
 * engine's prompt sections then say. Nothing of the entry's brief may reach it: an implementation reads the entry's
 * character, people and state names, never {@link Entry#forms()}.
 */
public interface EmergentPrompt {

    /** Whether this implementation can build the character and states of {@code entry}. */
    boolean covers(Entry entry);

    /** The system prompt the engine builds for the entry's character in the state of {@code form}. */
    String build(Entry entry, String form);

    /** No emergent arm: covers nothing. */
    EmergentPrompt NONE = new EmergentPrompt() {
        @Override public boolean covers(Entry entry) {return false;}

        @Override public String build(Entry entry, String form) {throw new IllegalStateException("no emergent prompt for " + entry.id());}
    };
}
