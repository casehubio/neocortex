package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.eidos.api.AmpdFacet;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.MindMapDriveSource;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Form;
import io.casehub.neocortex.cognition.goal.DriveGoalMapper;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.UnaryOperator;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;

/**
 * The fixtures of the scripted motive stage. None is a value: each is {@code unsourced} as a claim about people and
 * is here only so that sign and order can be tested at every point of the grid
 * (protocol sections 6 and 11.2; observables file {@code docs/research/2026-12-14-motive-scripted-observables.md}).
 */
public final class MotiveFixtures {

    private MotiveFixtures() {}

    public static final String A = "A", B = "B";
    public static final String GOAL_A = "goal-a", GOAL_B = "goal-b";
    public static final String FACET = "Withdrawal";
    public static final double BASE = 0.5, HIGH = 0.8, LOW = 0.2;
    public static final double SLOW = 0.05, FAST = 0.5;
    public static final long SEED = 20261214L;
    public static final double RESIDUAL_SPREAD = 0.2;

    /** Placeholders as written; under axis wiring A is the affiliation axis and B the competence axis (11.2). */
    public static final UnaryOperator<String> PLACEHOLDER = m -> m;
    public static final UnaryOperator<String> AXIS = m -> switch (m) {
        case "A" -> DriveAxis.AFFILIATION.name();
        case "B" -> DriveAxis.COMPETENCE.name();
        default -> m;
    };

    /** One point of the 24-point grid. */
    public record Grid(double c, double rate, boolean residual, Form form) {
        public static List<Grid> all() {
            var out = new ArrayList<Grid>();
            for (double c : new double[]{0.1, 0.5, 1.0}) {
                for (double rate : new double[]{SLOW, FAST}) {
                    for (boolean residual : new boolean[]{false, true}) {
                        for (Form form : Form.values()) {out.add(new Grid(c, rate, residual, form));}
                    }
                }
            }
            return out;
        }

        @Override public String toString() {
            return "c=" + c + ",rate=" + rate + ",residual=" + (residual ? "on" : "off") + "," + form;
        }
    }

    /** A named candidate at a grid point. C0, C1 and C4 ignore rate and form. */
    public record Named(String name, java.util.function.Function<Grid, MotiveCandidate> make) {
        public MotiveCandidate at(Grid g) {return make.apply(g);}

        @Override public String toString() {return name;}
    }

    public static final Named C0 = new Named("C0", g -> MotiveCandidate.c0());
    public static final Named C1 = new Named("C1", g -> MotiveCandidate.c1());
    public static final Named C2A = new Named("C2a", g -> MotiveCandidate.c2a(g.rate(), g.form()));
    public static final Named C2B_02 = new Named("C2b(0.2)", g -> MotiveCandidate.c2b(g.rate(), g.form(), 0.2));
    public static final Named C2B_05 = new Named("C2b(0.5)", g -> MotiveCandidate.c2b(g.rate(), g.form(), 0.5));
    public static final Named C4 = new Named("C4", g -> MotiveCandidate.c4());
    public static final List<Named> C2 = List.of(C2A, C2B_02, C2B_05);
    public static final List<Named> C3 = c3();
    /** C2a, C2b (both β) and C3 (over each, both signs). */
    public static final List<Named> LEVELLED = concat(C2, C3);
    public static final List<Named> LISTED = concat(List.of(C1), LEVELLED);

    private static List<Named> c3() {
        var out = new ArrayList<Named>();
        for (Named base : C2) {
            for (int sign : new int[]{+1, -1}) {
                out.add(new Named("C3[" + base.name() + (sign > 0 ? ",+" : ",-") + "]", g -> MotiveCandidate.c3(base.at(g), sign)));
            }
        }
        return List.copyOf(out);
    }

    @SafeVarargs
    public static <T> List<T> concat(List<T>... lists) {
        var out = new ArrayList<T>();
        for (var l : lists) {out.addAll(l);}
        return List.copyOf(out);
    }

    // ------------------------------------------------------------------ the profile (fixture map)

    /** The personality form of section 4: {@code base × clamp(1 + c × (facet − 0.5), 0.5, 1.5)}. */
    public static double strength(double base, double c, double facet) {
        return base * Math.max(0.5, Math.min(1.5, 1.0 + c * (facet - 0.5)));
    }

    /**
     * The residual draws for a cast, made once, before tick 0: {@code exp(spread × gaussian)} per (agent, motive), in
     * the order given. This is the only random source of the stage, and it lives in the profile builder.
     */
    public static double[][] residuals(long seed, int agents, int motives) {
        var random = new Random(seed);
        var out = new double[agents][motives];
        for (int a = 0; a < agents; a++) {
            for (int m = 0; m < motives; m++) {out[a][m] = Math.exp(RESIDUAL_SPREAD * random.nextGaussian());}
        }
        return out;
    }

    /** P (index 0) and Q (index 1): motive A from the facet, motive B at {@code baseB} with no facet term. */
    public static MotiveState profile(int index, double facet, Grid g, double baseB) {
        double[][] r = g.residual() ? residuals(SEED, 2, 2) : new double[][]{{1, 1}, {1, 1}};
        return new MotiveState().with(A, strength(BASE, g.c(), facet) * r[index][0], r[index][0])
                                .with(B, baseB * r[index][1], r[index][1]);
    }

    // ------------------------------------------------------------------ agents and hosts

    /** The harness's neutral descriptor (the words and facets of {@code FlowHost.NEU}), with the one facet set. */
    public static AgentDescriptor descriptor(String id, double facet) {
        return descriptor(id, facet, "collaborative");
    }

    public static AgentDescriptor descriptor(String id, double facet, String socialOrient) {
        var facets = new ArrayList<AmpdFacet>();
        boolean found = false;
        for (var f : FlowHost.neutralFacets()) {
            if (FACET.equals(f.facet())) {
                facets.add(new AmpdFacet(FACET, (int) Math.round(facet * 100)));
                found = true;
            } else {
                facets.add(f);
            }
        }
        if (!found) {throw new IllegalStateException("no facet named " + FACET);}
        var disposition = AgentDisposition.builder().socialOrient(socialOrient).ruleFollowing("principled").riskAppetite("measured")
                                          .autonomy("semi-autonomous").conflictMode("compromising").ampdFacets(facets).build();
        return AgentDescriptor.builder().agentId(id).name(id).description("flow subject").version("1.0")
                              .slot("flow").tenancyId(TENANT).disposition(disposition).build();
    }

    /** The harness as it is. */
    public static FlowHost defaultHost(FlowHost.Path path) {
        return new FlowHost(path, CognitionConfig.all());
    }

    /** The goal each bound axis proposes; description equal to the name (no prose). */
    public static final DriveGoalMapper MAPPER = (agentId, tenantId, intensity) -> switch (intensity.axis()) {
        case AFFILIATION -> new DriveGoalProposal(DriveAxis.AFFILIATION, GOAL_A, GOAL_A, "motive", MotiveCandidate.clamp01(intensity.intensity()));
        case COMPETENCE -> new DriveGoalProposal(DriveAxis.COMPETENCE, GOAL_B, GOAL_B, "motive", MotiveCandidate.clamp01(intensity.intensity()));
        default -> null;
    };

    /**
     * Axis wiring: a host {@code DriveOrchestrator} whose competence and affiliation sources are the existing
     * {@code MindMapDriveSource} (no main code constructs one), and a host {@code DriveGoalMapper}. Curiosity and
     * autonomy are constant sources with no mapper. Everything else is the production default.
     */
    public static FlowHost axisHost(FlowHost.Path path) {
        return new FlowHost(path, CognitionConfig.all(), false, h -> {
            var moodConfig = MoodConfig.defaults();
            var driveConfig = DriveConfig.defaults();
            var mood = new MoodOrchestrator(moodConfig, h.clock);
            var defaults = h.beans.get(EffectiveCognitiveDefaults.class);
            var drives = new DriveOrchestrator(
                    (a, t) -> new DriveIntensity(DriveAxis.CURIOSITY, 0.0, "none"),
                    new MindMapDriveSource(DriveAxis.COMPETENCE, h.mindMap, defaults),
                    new MindMapDriveSource(DriveAxis.AFFILIATION, h.mindMap, defaults),
                    (a, t) -> new DriveIntensity(DriveAxis.AUTONOMY, 0.0, "none"),
                    mood, new DriveComposer(), driveConfig, h.clock);
            h.beans.put(MoodConfig.class, moodConfig).put(DriveConfig.class, driveConfig)
                   .put(MoodOrchestrator.class, mood).put(DriveOrchestrator.class, drives)
                   .put(DriveGoalMapper.class, MAPPER);
        }, f -> {});
    }

    /**
     * Wires the existing drive-goal bridge. The harness wires none: the factory wants a {@code TermNormalizer} bean
     * and the harness's builder path does not make the call. The normaliser passes terms through.
     */
    public static FlowHost withBridge(FlowHost h) {
        h.core.configureDriveGoalBridge(h.mindMap, (term, domain) -> io.casehub.neocortex.knowledge.ExpandedTerm.passthrough(term));
        return h;
    }
}
