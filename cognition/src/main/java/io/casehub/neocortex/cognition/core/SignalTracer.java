package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveJournal;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Writes {@link CognitiveEntry.SignalHop} entries to the pipeline's journal: one entry per stage a signal
 * passes, with the numbers the stage received or emitted. It exists to check, in tests and when diagnosing a
 * host, that values are conserved, bounded and modulated once from one stage to the next.
 *
 * <p>The core opens a scope around each tick and each recorded exchange (the tracer, the agent, and the tick
 * or exchange); stages deep in the pipeline (parsers of sub-model replies, the mood orchestrator) find it with
 * {@link #current()}, as a logging context would, so no stage needs the journal passed in. Outside a scope, or
 * when the journal is {@link CognitiveJournal#NOOP} (the default), nothing is built or recorded: the cost is a
 * thread-local read.
 */
public final class SignalTracer {

    /** A tracer that records nothing. */
    public static final SignalTracer OFF = new SignalTracer(() -> CognitiveJournal.NOOP, Clock.systemUTC());

    private record Scope(SignalTracer tracer, String agentId, String tenantId, EventRef ref) {}

    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    private final Supplier<CognitiveJournal> journal;
    private volatile Clock clock;

    public SignalTracer(Supplier<CognitiveJournal> journal, Clock clock) {
        this.journal = journal;
        this.clock = clock;
    }

    void setClock(Clock clock) {this.clock = clock;}

    /** Whether this tracer records anything. */
    public boolean on() {return journal.get().enabled();}

    /** The tracer of the scope open on this thread, or {@link #OFF}. */
    public static SignalTracer current() {
        var s = CURRENT.get();
        return s != null ? s.tracer : OFF;
    }

    /** Whether a scope that records is open on this thread; stages check this before building values. */
    public static boolean tracing() {
        var s = CURRENT.get();
        return s != null && s.tracer.on();
    }

    /** Opens a scope; returns the one it replaces, to pass to {@link #leave}. Opens nothing when this tracer is off. */
    @Nullable Object enter(String agentId, String tenantId, EventRef ref) {
        var previous = CURRENT.get();
        if (on()) {CURRENT.set(new Scope(this, agentId, tenantId, ref));}
        return previous;
    }

    static void leave(@Nullable Object previous) {
        if (previous instanceof Scope s) {CURRENT.set(s);} else {CURRENT.remove();}
    }

    /** Records a hop for the agent and event of the open scope; nothing when no scope records. */
    public static void here(String hop, Map<String, Double> values, Map<String, String> notes) {
        var s = CURRENT.get();
        if (s == null || !s.tracer.on()) {return;}
        s.tracer.record(s.tenantId, s.agentId, s.ref, hop, values, notes);
    }

    /** Records a hop for {@code agentId} at the event of the open scope; nothing when no scope records. */
    public static void hop(String tenantId, String agentId, String hop, Map<String, Double> values, Map<String, String> notes) {
        var s = CURRENT.get();
        if (s == null || !s.tracer.on()) {return;}
        s.tracer.record(tenantId, agentId, s.ref, hop, values, notes);
    }

    public static void hop(String tenantId, String agentId, String hop, Map<String, Double> values) {
        hop(tenantId, agentId, hop, values, Map.of());
    }

    private void record(String tenantId, String agentId, EventRef ref, String hop,
                        Map<String, Double> values, Map<String, String> notes) {
        journal.get().record(new CognitiveEntry.SignalHop(tenantId, agentId, ref, clock.instant(), hop, values, notes));
    }

    /**
     * Emotions as named numbers: {@code emotion.TYPE} for intensity and {@code pad.TYPE.p|a|d} for the
     * PAD projection; a second emotion of one type is suffixed {@code #2} and so on.
     */
    public static Map<String, Double> emotions(List<CognitiveEmotion> emotions) {
        var out = new TreeMap<String, Double>();
        var seen = new java.util.HashMap<String, Integer>();
        for (var e : emotions) {
            int n = seen.merge(e.type().name(), 1, Integer::sum);
            String key = n == 1 ? e.type().name() : e.type().name() + "#" + n;
            out.put("emotion." + key, e.intensity());
            if (e.pad() != null) {
                out.put("pad." + key + ".p", e.pad().pleasure());
                out.put("pad." + key + ".a", e.pad().arousal());
                out.put("pad." + key + ".d", e.pad().dominance());
            }
        }
        return out;
    }

    /** {@code base} with {@code extra} added; both left unchanged. */
    public static Map<String, Double> with(Map<String, Double> base, Map<String, Double> extra) {
        var out = new TreeMap<String, Double>(base);
        out.putAll(extra);
        return out;
    }

    /** The comma-joined names of {@code expected} that {@code present} lacks, sorted; empty when none. */
    public static String absent(java.util.Collection<String> expected, java.util.function.Predicate<String> present) {
        return expected.stream().filter(f -> !present.test(f)).sorted().collect(java.util.stream.Collectors.joining(","));
    }
}
