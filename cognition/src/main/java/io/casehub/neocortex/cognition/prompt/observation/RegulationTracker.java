package io.casehub.neocortex.cognition.prompt.observation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class RegulationTracker {

    public enum Trajectory { IMPROVING, STABLE, WORSENING }

    public record TrajectoryResult(Trajectory trajectory, double delta) {}

    private static final double THRESHOLD = 0.05;
    private static final int DISTRESSED_INDEX = 2;

    private final Map<String, List<double[]>> history = new java.util.concurrent.ConcurrentHashMap<>();

    /** Records what {@code observerId} currently infers about {@code targetId}'s emotional state. */
    public void recordPosterior(String observerId, String targetId, double[] posterior) {
        recordPosterior(key(observerId, targetId), posterior);
    }

    /** How {@code observerId}'s reading of {@code targetId} moved between the last two observations. */
    public Optional<TrajectoryResult> computeTrajectory(String observerId, String targetId) {
        return computeTrajectory(key(observerId, targetId));
    }

    /** How distressed {@code observerId} currently reads {@code targetId} to be, if they have a reading. */
    public Optional<Double> latestDistress(String observerId, String targetId) {
        var entries = history.get(key(observerId, targetId));
        if (entries == null || entries.isEmpty()) {return Optional.empty();}
        return Optional.of(entries.get(entries.size() - 1)[DISTRESSED_INDEX]);
    }

    /**
     * Everything {@code observerId} has recorded about others, by the other's id, oldest reading
     * first. Readings recorded without an observer are not included.
     */
    public Map<String, List<List<Double>>> historyOf(String observerId) {
        String prefix = observerId + "\u0000";
        var out = new java.util.TreeMap<String, List<List<Double>>>();
        history.forEach((k, entries) -> {
            if (!k.startsWith(prefix)) {return;}
            var readings = new ArrayList<List<Double>>();
            for (double[] e : entries) {
                var reading = new ArrayList<Double>(e.length);
                for (double v : e) {reading.add(v);}
                readings.add(List.copyOf(reading));
            }
            out.put(k.substring(prefix.length()), List.copyOf(readings));
        });
        return out;
    }

    /** Replaces everything {@code observerId} has recorded about others. Other observers are untouched. */
    public void restoreHistory(String observerId, Map<String, List<List<Double>>> saved) {
        String prefix = observerId + "\u0000";
        history.keySet().removeIf(k -> k.startsWith(prefix));
        saved.forEach((targetId, readings) -> {
            var list = new java.util.concurrent.CopyOnWriteArrayList<double[]>();
            for (var r : readings) {
                double[] a = new double[r.size()];
                for (int i = 0; i < a.length; i++) {a[i] = r.get(i);}
                list.add(a);
            }
            history.put(prefix + targetId, list);
        });
    }

    private static String key(String observerId, String targetId) {
        return observerId + "\u0000" + targetId;
    }

    public void recordPosterior(String targetId, double[] posterior) {
        history.computeIfAbsent(targetId, k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(posterior.clone());
    }

    public Optional<TrajectoryResult> computeTrajectory(String targetId) {
        var entries = history.get(targetId);
        if (entries == null || entries.size() < 2) { return Optional.empty(); }
        double prev = entries.get(entries.size() - 2)[DISTRESSED_INDEX];
        double curr = entries.get(entries.size() - 1)[DISTRESSED_INDEX];
        double delta = curr - prev;
        Trajectory t = delta < -THRESHOLD ? Trajectory.IMPROVING
                     : delta > THRESHOLD ? Trajectory.WORSENING
                     : Trajectory.STABLE;
        return Optional.of(new TrajectoryResult(t, delta));
    }
}
