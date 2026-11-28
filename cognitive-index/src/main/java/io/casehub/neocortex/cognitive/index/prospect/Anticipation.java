package io.casehub.neocortex.cognitive.index.prospect;

import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.PadProjection;
import io.casehub.neocortex.mindmap.MindMapNode;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What an agent feels now about events that have not happened yet.
 *
 * <p>People experience emotion about the future in the present (prospection, Gilbert &amp;
 * Wilson 2007; anticipation as a source of utility in its own right, Loewenstein 1987). The
 * feeling grows as the event nears, and it grows faster for things dreaded than for things
 * hoped for (Miller 1944: the avoidance gradient is steeper than the approach gradient).
 *
 * <pre>
 *   proximity = 1 / (1 + timeUntil / scale)        scale is shorter for dread than for hope
 *   intensity = |expected valence| × certainty × proximity
 * </pre>
 *
 * The hyperbolic form is the standard description of how value changes with delay (Mazur 1987).
 * Its scales, and the product form of intensity, are design choices.
 */
public final class Anticipation {

    /** Traits that mark an event as dreaded when it carries no affect of its own. */
    static final Set<String> THREAT_TRAITS = Set.of("Threatening");
    /** Traits that mark an event as hoped for when it carries no affect of its own. */
    static final Set<String> HOPE_TRAITS = Set.of("Aspirational", "Opportunistic");
    /** Certainty assumed for an event whose confidence is unknown. */
    static final double UNKNOWN_CERTAINTY = 0.5;
    /** Valence closer to zero than this is not anticipated either way. */
    static final double NEUTRAL_BAND = 0.05;

    private Anticipation() {}

    /** How near an event is, from just above 0 (far off) to 1 (now). */
    public static double proximity(EmotionType kind, Duration timeUntil, AnticipationConfig config) {
        if (timeUntil.isNegative() || timeUntil.isZero()) {return 1.0;}
        Duration scale = kind == EmotionType.FEAR ? config.dreadScale() : config.hopeScale();
        return 1.0 / (1.0 + (double) timeUntil.toMillis() / scale.toMillis());
    }

    /**
     * The prospects among the given upcoming events, strongest first. An event is a prospect
     * when it is still ahead or its outcome is still awaited, within the horizon, and expected
     * to be good or bad.
     */
    public static List<Prospect> anticipate(List<? extends MindMapNode> upcoming, Instant now, AnticipationConfig config) {
        var prospects = new ArrayList<Prospect>();
        for (MindMapNode node : upcoming) {
            Instant due = node.validFrom();
            // An event whose time has just passed is still a prospect while its outcome is unknown.
            if (due == null || !due.isAfter(now.minus(config.awaitingOutcome()))) {continue;}
            Duration until = Duration.between(now, due);
            if (until.compareTo(config.horizon()) > 0) {continue;}

            double valence = expectedValence(node, config);
            if (Math.abs(valence) < NEUTRAL_BAND) {continue;}

            EmotionType kind = valence < 0 ? EmotionType.FEAR : EmotionType.HOPE;
            double certainty = node.confidence() != null ? clamp01(node.confidence().value()) : UNKNOWN_CERTAINTY;
            double proximity = proximity(kind, until, config);
            double intensity = clamp01(Math.abs(valence) * certainty * proximity);
            if (intensity < config.minIntensity()) {continue;}
            prospects.add(new Prospect(node.id(), node.name(), kind, intensity, proximity, valence, certainty, due));
        }
        prospects.sort(Comparator.comparingDouble(Prospect::intensity).reversed());
        return List.copyOf(prospects);
    }

    /**
     * The event's own affect when it has one; otherwise what its kind implies.
     */
    static double expectedValence(MindMapNode node, AnticipationConfig config) {
        if (node.pleasure() != null) {return Math.max(-1.0, Math.min(1.0, node.pleasure()));}
        var traits = node.traits() != null ? node.traits() : Set.<String>of();
        boolean threat = traits.stream().anyMatch(THREAT_TRAITS::contains);
        boolean hope = traits.stream().anyMatch(HOPE_TRAITS::contains);
        if (threat == hope) {return 0.0;}
        return threat ? -config.traitValence() : config.traitValence();
    }

    /**
     * The pull the agent's prospects exert on its mood, as one PAD point. Each prospect projects
     * through the ALMA table at its intensity; they are averaged by intensity, and the result is
     * scaled by the strongest, so many weak prospects do not add up to one strong one.
     */
    public static PadProjection moodPull(List<Prospect> prospects) {
        double total = prospects.stream().mapToDouble(Prospect::intensity).sum();
        if (total <= 0) {return PadProjection.NEUTRAL;}
        double p = 0, a = 0, d = 0;
        for (Prospect prospect : prospects) {
            var unit = AlmaPadTable.project(prospect.kind(), 1.0);
            double w = prospect.intensity() / total;
            p += w * unit.pleasure();
            a += w * unit.arousal();
            d += w * unit.dominance();
        }
        double peak = prospects.stream().mapToDouble(Prospect::intensity).max().orElse(0.0);
        return new PadProjection(p * peak, a * peak, d * peak);
    }

    /**
     * The prospects an observation is about. An outcome settles a prospect only when it concerns
     * that event; good news about something else is not relief from a dreaded exam.
     */
    public static List<Prospect> concerning(List<Prospect> prospects, String observation) {
        if (observation == null || observation.isBlank()) {return List.of();}
        String text = " " + normalise(observation) + " ";
        return prospects.stream().filter(p -> mentions(text, p.name())).toList();
    }

    private static boolean mentions(String normalisedText, String name) {
        if (name == null || name.isBlank()) {return false;}
        String normalisedName = normalise(name);
        if (normalisedText.contains(" " + normalisedName + " ")) {return true;}
        long distinctive = 0, found = 0;
        for (String word : normalisedName.split(" ")) {
            if (word.length() < 4) {continue;}
            distinctive++;
            if (normalisedText.contains(" " + word + " ")) {found++;}
        }
        return distinctive > 0 && found == distinctive;
    }

    private static String normalise(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
