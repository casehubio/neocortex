package io.casehub.neocortex.cognition.flow.motive;

import java.util.TreeMap;

/**
 * One agent's motive state: the lasting strengths (the fixture "profile", residual already in them), the residual
 * part by itself, and what a candidate keeps between steps. Plain values in a stable order; {@link #copy()} shares
 * nothing with the original, so a copy is the save point of this state.
 */
public final class MotiveState {

    /** Lasting strength per motive (fixture map standing in for an affinity strength). */
    public final TreeMap<String, Double> strength = new TreeMap<>();
    /** The residual factor already multiplied into {@link #strength}; 1.0 when the residual is off. */
    public final TreeMap<String, Double> residual = new TreeMap<>();
    /** Steps since the last "met" mark, per motive. */
    public final TreeMap<String, Integer> sinceMet = new TreeMap<>();
    /** The cue of the last step, per motive (1 or 0). */
    public final TreeMap<String, Double> cue = new TreeMap<>();
    /** The momentary level as last computed, per motive. */
    public final TreeMap<String, Double> level = new TreeMap<>();
    /** C3: marked events since the last consolidation boundary. */
    public final TreeMap<String, Integer> unmetMarks = new TreeMap<>(), metMarks = new TreeMap<>();
    /** C4: live concerns, with the step at which each opened. */
    public final TreeMap<String, Integer> live = new TreeMap<>();
    public int step;

    public MotiveState with(String motive, double strengthValue, double residualFactor) {
        strength.put(motive, strengthValue);
        residual.put(motive, residualFactor);
        sinceMet.put(motive, 0);
        return this;
    }

    public MotiveState clock(String motive, int stepsSinceMet) {
        sinceMet.put(motive, stepsSinceMet);
        return this;
    }

    public MotiveState copy() {
        var c = new MotiveState();
        c.strength.putAll(strength);
        c.residual.putAll(residual);
        c.sinceMet.putAll(sinceMet);
        c.cue.putAll(cue);
        c.level.putAll(level);
        c.unmetMarks.putAll(unmetMarks);
        c.metMarks.putAll(metMarks);
        c.live.putAll(live);
        c.step = step;
        return c;
    }

    /** Everything, in a fixed order: two states are equal when this text is equal. */
    public String canon() {
        return "step=" + step + " strength=" + strength + " residual=" + residual + " sinceMet=" + sinceMet + " cue=" + cue
               + " level=" + level + " unmet=" + unmetMarks + " met=" + metMarks + " live=" + live;
    }

    @Override public boolean equals(Object o) {return o instanceof MotiveState s && s.canon().equals(canon());}

    @Override public int hashCode() {return canon().hashCode();}

    @Override public String toString() {return canon();}
}
