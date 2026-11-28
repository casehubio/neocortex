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
