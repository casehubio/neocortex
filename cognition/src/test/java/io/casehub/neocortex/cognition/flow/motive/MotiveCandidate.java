package io.casehub.neocortex.cognition.flow.motive;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * A candidate motive design of the protocol ({@code docs/research/2026-12-13-motive-system-protocol.md}, sections 4
 * and 11.2), as a writer of {@code drive-intensity} levels. Test scope only: every number here is a fixture, used to
 * test sign and order, and claims nothing about people. No candidate holds a random source.
 */
public interface MotiveCandidate {

    /** The marks the host put on one scripted event; the same for every agent. */
    record Marks(Set<String> cue, Set<String> met, Set<String> commit) {
        public static final Marks NONE = new Marks(Set.of(), Set.of(), Set.of());

        public static Marks cue(String... motives) {return new Marks(Set.of(motives), Set.of(), Set.of());}

        public static Marks met(String motive, String... cued) {return new Marks(Set.of(cued), Set.of(motive), Set.of());}

        public static Marks commit(String motive) {return new Marks(Set.of(), Set.of(), Set.of(motive));}
    }

    /** {@code internal(n)}, n = steps since last met: both fixture forms of section 11.2. */
    enum Form {
        LINEAR, SATURATING;

        double internal(double rate, int n) {
            return this == LINEAR ? Math.min(1.0, rate * n) : 1.0 - Math.exp(-rate * n);
        }
    }

    String id();

    /** After one host step: updates what the candidate keeps and the levels. */
    void afterStep(MotiveState s, Marks marks);

    /** At a consolidation boundary. Only C3 does anything, and it moves strength, never the level. */
    default void atBoundary(MotiveState s) {}

    /** Motive to level, for the motives that get a node. A motive that is absent gets no node. */
    Map<String, Double> levels(MotiveState s);

    static double clamp01(double v) {return Math.max(0.0, Math.min(1.0, v));}

    // ------------------------------------------------------------------ the candidates

    /** C0: no writer. The tick is today's. */
    static MotiveCandidate c0() {
        return new MotiveCandidate() {
            @Override public String id() {return "C0";}

            @Override public void afterStep(MotiveState s, Marks marks) {s.step++;}

            @Override public Map<String, Double> levels(MotiveState s) {return Map.of();}
        };
    }

    /** Clocks, cue and C3's mark counts: the bookkeeping every list-based candidate shares. */
    private static void book(MotiveState s, Marks marks) {
        s.step++;
        for (String m : s.strength.keySet()) {
            boolean met = marks.met().contains(m), cued = marks.cue().contains(m);
            s.sinceMet.put(m, met ? 0 : s.sinceMet.getOrDefault(m, 0) + 1);
            s.cue.put(m, cued ? 1.0 : 0.0);
            if (met) {s.metMarks.merge(m, 1, Integer::sum);} else if (cued) {s.unmetMarks.merge(m, 1, Integer::sum);}
        }
    }

    /** C1: {@code level = strength}. */
    static MotiveCandidate c1() {
        return new MotiveCandidate() {
            @Override public String id() {return "C1";}

            @Override public void afterStep(MotiveState s, Marks marks) {
                book(s, marks);
                s.strength.forEach((m, v) -> s.level.put(m, clamp01(v)));
            }

            @Override public Map<String, Double> levels(MotiveState s) {return new TreeMap<>(s.level);}
        };
    }

    /** C2a (gain): {@code level = clamp(strength × cue × internal)}. */
    static MotiveCandidate c2a(double rate, Form form) {
        return new MotiveCandidate() {
            @Override public String id() {return "C2a";}

            @Override public void afterStep(MotiveState s, Marks marks) {
                book(s, marks);
                s.strength.forEach((m, v) -> s.level.put(m, clamp01(v * s.cue.get(m) * form.internal(rate, s.sinceMet.get(m)))));
            }

            @Override public Map<String, Double> levels(MotiveState s) {return new TreeMap<>(s.level);}
        };
    }

    /** C2b (baseline): {@code level = clamp(cue × internal + β × strength)}. */
    static MotiveCandidate c2b(double rate, Form form, double beta) {
        return new MotiveCandidate() {
            @Override public String id() {return "C2b(" + beta + ")";}

            @Override public void afterStep(MotiveState s, Marks marks) {
                book(s, marks);
                s.strength.forEach((m, v) -> s.level.put(m, clamp01(s.cue.get(m) * form.internal(rate, s.sinceMet.get(m)) + beta * v)));
            }

            @Override public Map<String, Double> levels(MotiveState s) {return new TreeMap<>(s.level);}
        };
    }

    double C3_STEP = 0.05, C3_MIN = 0.05, C3_MAX = 1.0;

    /**
     * C3: {@code base}, plus a strength step at each consolidation boundary for every motive that had marked events
     * since the last one. {@code sign} +1: unmet raises strength; −1: unmet lowers it (B3 is inconclusive, so both).
     * The level is not recomputed at the boundary: it moves on the next step.
     */
    static MotiveCandidate c3(MotiveCandidate base, int sign) {
        return new MotiveCandidate() {
            @Override public String id() {return "C3[" + base.id() + (sign > 0 ? ",+" : ",-") + "]";}

            @Override public void afterStep(MotiveState s, Marks marks) {base.afterStep(s, marks);}

            @Override public void atBoundary(MotiveState s) {
                for (String m : s.strength.keySet()) {
                    int unmet = s.unmetMarks.getOrDefault(m, 0), met = s.metMarks.getOrDefault(m, 0);
                    if (unmet + met > 0) {
                        double next = s.strength.get(m) + sign * C3_STEP * Integer.signum(unmet - met);
                        s.strength.put(m, Math.max(C3_MIN, Math.min(C3_MAX, next)));
                    }
                }
                s.unmetMarks.clear();
                s.metMarks.clear();
            }

            @Override public Map<String, Double> levels(MotiveState s) {return base.levels(s);}
        };
    }

    /** C4: no list, no strength. A concern is live from its commitment mark to its "met" mark; live is written as 1.0. */
    static MotiveCandidate c4() {
        return new MotiveCandidate() {
            @Override public String id() {return "C4";}

            @Override public void afterStep(MotiveState s, Marks marks) {
                s.step++;
                for (String m : marks.commit()) {s.live.putIfAbsent(m, s.step);}
                for (String m : marks.met()) {s.live.remove(m);}
            }

            @Override public Map<String, Double> levels(MotiveState s) {
                var out = new TreeMap<String, Double>();
                s.live.keySet().forEach(m -> out.put(m, 1.0));
                return out;
            }
        };
    }
}
