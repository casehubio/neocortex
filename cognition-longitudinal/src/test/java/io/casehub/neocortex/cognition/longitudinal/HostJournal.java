package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveJournal;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The cognitive journal of a host-path pipeline, kept as running totals rather than entries so a
 * thousand-tick scenario costs a few kilobytes: how many entries of each kind, and for each signal hop
 * (keyed by hop name and, where the hop carries one, its {@code source} or {@code cause} note) how many
 * times it fired and the count, sum, least and greatest of each value it carried. Interaction-dynamics
 * updates are summarised the same way (irritation, patience, short-tempered turns).
 *
 * <p>It is the evidence the host-path comparison uses to say which subsystem moved a number: a mood
 * difference between the hand-built and the host-path run is attributed to the standing biases and
 * signals this journal saw only on the host path.
 */
final class HostJournal implements CognitiveJournal {

    /** Running totals of one value. */
    static final class Stat {
        long n;
        double sum, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;

        void add(double v) {
            if (Double.isNaN(v)) {return;}
            n++;
            sum += v;
            min = Math.min(min, v);
            max = Math.max(max, v);
        }

        void merge(Stat o) {
            n += o.n;
            sum += o.sum;
            min = Math.min(min, o.min);
            max = Math.max(max, o.max);
        }

        @Override public String toString() {
            return n == 0 ? "-" : String.format(Locale.ROOT, "n=%d sum=%.4f min=%.4f max=%.4f", n, sum, min, max);
        }
    }

    /** Entries by kind (record simple name). */
    final Map<String, Long> kinds = new TreeMap<>();
    /** Hop key to the number of times it fired. */
    final Map<String, Long> hops = new TreeMap<>();
    /** Hop key to value name to totals. */
    final Map<String, Map<String, Stat>> values = new TreeMap<>();

    @Override
    public synchronized void record(CognitiveEntry entry) {
        kinds.merge(entry.getClass().getSimpleName(), 1L, Long::sum);
        if (entry instanceof CognitiveEntry.SignalHop hop) {
            String key = hop.hop();
            String tag = hop.notes().getOrDefault("source", hop.notes().get("cause"));
            if (tag != null) {key = key + "[" + tag + "]";}
            hops.merge(key, 1L, Long::sum);
            var stats = values.computeIfAbsent(key, k -> new TreeMap<>());
            hop.values().forEach((name, v) -> {
                if (v != null && kept(name)) {stats.computeIfAbsent(name, k -> new Stat()).add(v);}
            });
        } else if (entry instanceof CognitiveEntry.InteractionDynamicsUpdated u) {
            String key = "interaction-dynamics";
            hops.merge(key, 1L, Long::sum);
            var stats = values.computeIfAbsent(key, k -> new TreeMap<>());
            stats.computeIfAbsent("irritation", k -> new Stat()).add(u.irritation());
            stats.computeIfAbsent("patience", k -> new Stat()).add(u.patience());
            stats.computeIfAbsent("shortTempered", k -> new Stat()).add(u.shortTempered() ? 1 : 0);
            stats.computeIfAbsent("sameActRun", k -> new Stat()).add(u.sameActRun());
        }
    }

    /**
     * Whether a hop value is kept. The per-emotion breakdowns ({@code emotion.*}, {@code pad.*}) and the
     * appraisal check components ({@code sec.*}) are dropped: the hop count still shows they fired, and the
     * aggregate values the comparison attributes with (p, a, d, push, trust, irritation, ...) are kept.
     */
    static boolean kept(String name) {
        return !(name.startsWith("emotion.") || name.startsWith("pad.") || name.startsWith("sec."));
    }

    /** Adds {@code other}'s totals to this journal's. */
    synchronized void merge(HostJournal other) {
        other.kinds.forEach((k, v) -> kinds.merge(k, v, Long::sum));
        other.hops.forEach((k, v) -> hops.merge(k, v, Long::sum));
        other.values.forEach((k, m) -> {
            var mine = values.computeIfAbsent(k, x -> new TreeMap<>());
            m.forEach((name, s) -> mine.computeIfAbsent(name, x -> new Stat()).merge(s));
        });
    }

    /** One line per hop and value, sorted. */
    synchronized String summary() {
        var sb = new StringBuilder();
        sb.append("entries ").append(kinds).append('\n');
        hops.forEach((k, n) -> {
            sb.append("hop ").append(k).append(" x").append(n).append('\n');
            values.getOrDefault(k, Map.of()).entrySet().stream().sorted(Map.Entry.comparingByKey())
                  .forEach(e -> sb.append("    ").append(e.getKey()).append(": ").append(e.getValue()).append('\n'));
        });
        return sb.toString();
    }
}
