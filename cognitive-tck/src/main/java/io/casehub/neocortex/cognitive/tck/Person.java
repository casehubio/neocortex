package io.casehub.neocortex.cognitive.tck;

import java.util.List;
import java.util.Map;

/**
 * A character of the kit, as its file in {@code characters/} gives it: who they are, their make-up, whom they know,
 * and their named states. An entry's two forms are two of the states of its character.
 */
public record Person(Map<String, Object> raw) {

    /** One named state: what happened, and how the character feels about it. */
    public record State(String happened, String feels) {}

    public String id() {return Kit.text(raw, "id");}

    public String who() {return Kit.text(raw, "who");}

    /** The entries that rely on this character as it is written. */
    public List<String> usedBy() {return Kit.list(raw, "used_by");}

    @SuppressWarnings("unchecked")
    public Map<String, Map<String, Object>> states() {
        return raw.get("states") == null ? Map.of() : (Map<String, Map<String, Object>>) raw.get("states");
    }

    public boolean hasState(String name) {return states().containsKey(name);}

    public State state(String name) {
        var s = states().get(name);
        return s == null ? null : new State(Kit.text(s, "happened"), Kit.text(s, "feels"));
    }
}
