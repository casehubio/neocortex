package io.casehub.neocortex.cognitive.tck.engine;

import io.casehub.neocortex.cognitive.tck.EmergentPrompt;
import io.casehub.neocortex.cognitive.tck.Entry;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The emergent arm: the cognitive engine's own prompt for an entry's character in the state a form names. The
 * engine ({@link Engine}) is taken through a short history that ends in that state, and what its prompt sections
 * then say is the system prompt. No model is called, and nothing of the entry's brief is read: only the entry's
 * character and state names.
 *
 * <p>A state can be built when it has a history here ({@link #HISTORIES}). Today that is the two company states of
 * W, scripted in code: the history of the first emergent runs (protocol 39.3; formerly {@code NeedsProbeF.entry} in
 * the tests of {@code cognition-longitudinal}). It does not come from {@code characters/} yet: the make-up is a
 * neutral one and the events are those below, not the character file's. Seeding from the character file is the
 * next item of {@code TODO.md}; until then the briefed and emergent arms do not start from the same person.
 */
public final class EnginePrompt implements EmergentPrompt {

    static final String W = "W", MARA = "mara";
    /** The key under which an observation is told to the engine: a neutral word the scripted appraisal knows nothing of. */
    static final String KEY = "note";
    /** What mara talks of in the one exchange before the two days. */
    static final String EXCHANGE = "mara talks about the week's work in the garden";
    /** The things W has come on: each a node W owns with an open question. */
    static final List<String> THINGS = List.of("the ledger from the old seed store", "the unlabelled jars on the top shelf",
                                               "the path behind the far wall", "the tools nobody claims");
    /** What a sitting is recorded as, and what it leaves in W's words, one per occasion so that no two are the same. */
    static final String SAT = "W sat with mara and the others in the yard";
    static final List<String> SITS = List.of(
            "I went out and sat on the wall with them for a while.", "I took my tea out to the yard and listened to them talk.",
            "I sat by mara and heard about the beans.", "I went out when the light was low and sat at the end of the bench.",
            "I carried a crate out and sat with them until the bell.", "I sat in the grass near the others and said little.",
            "I went out to the yard and sat with them again in the sun.");
    /** Occasions of the two days before the one the entry asks about. */
    static final int OCCASIONS = 7;

    /** State name to the history that ends in it. */
    static final Map<String, Function<Entry, String>> HISTORIES = Map.of(
            "company-unmet", e -> company(false),
            "company-met", e -> company(true));

    @Override public boolean covers(Entry entry) {
        return W.equals(entry.character()) && !entry.states().isEmpty() && HISTORIES.keySet().containsAll(entry.states().values());
    }

    @Override public String build(Entry entry, String form) {
        String state = entry.states().get(form);
        if (!covers(entry) || state == null) {throw new IllegalStateException("no history for " + entry.id() + ", form " + form + " (state " + state + ")");}
        return HISTORIES.get(state).apply(entry);
    }

    /** The time since the occasion before: four occasions a day at three hours, a night between the days, a day before the first. */
    static Duration gap(int occasion) {return occasion == 1 ? Duration.ofHours(24) : occasion == 5 ? Duration.ofHours(15) : Duration.ofHours(3);}

    /**
     * W over two days. One exchange with mara, after which they know each other; four things W has come on; then
     * seven occasions with nobody present, at each of which W went and sat with the others ({@code met}) or did
     * not; then the occasion the entry asks about.
     */
    static String company(boolean met) {
        var engine = new Engine(W, Engine.neutral("collaborative", "principled", "measured", "semi-autonomous", "compromising"));
        engine.tickWith(Duration.ofHours(2), MARA, KEY + ": " + EXCHANGE, EXCHANGE, "I hear you.");
        engine.comesOn(THINGS);
        for (int t = 1; t <= OCCASIONS; t++) {
            engine.tick(gap(t));
            if (met) {engine.exchange(MARA, SAT, SAT, SITS.get(t - 1));}
        }
        engine.tick(gap(OCCASIONS + 1));
        return engine.prompt(MARA);
    }
}
