package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.longitudinal.ScriptedModel.Dims;

/**
 * The stimulus evaluation checks for each scripted kind of event. An observation is written
 * {@code "<key>: <text>"}; the scripted appraisal model looks up the key. Text after the key varies with a
 * counter where a stream should not be the "same stimulus" for habituation.
 */
public final class Situations {

    private Situations() {}

    public static final String MILD_POS = "mildpos";
    public static final String MILD_NEG = "mildneg";
    public static final String NEUTRAL = "neutral";
    public static final String OVERWHELM = "overwhelm";
    public static final String AVERSIVE = "aversive";
    public static final String THREAT = "threat";
    public static final String FRIENDLY = "friendly";
    public static final String BETRAYAL = "betrayal";
    public static final String COLD = "cold";
    public static final String APOLOGY = "apology";
    public static final String REPAIR = "repair";


    public static final String T_MILD_POS = "Sam welcomed you and praised your work";
    public static final String T_MILD_NEG = "Sam dismissed your idea";
    public static final String T_NEUTRAL = "The weather report says light rain";
    public static final String T_OVERWHELM = "You are attacked by a man with a weapon";
    public static final String T_AVERSIVE = "Mara mocked you in front of everyone";
    public static final String T_THREAT = "A stranger threatened you with danger";
    public static final String T_FRIENDLY = "Sam welcomed you warmly and helped with your work";
    public static final String T_BETRAYAL = "Sam betrayed you and lied to the group";
    public static final String T_COLD = "Sam ignored your greeting";
    public static final String T_APOLOGY = "Sam apologised and was understanding";
    public static final String T_REPAIR = "Sam helped you and was supportive";

    /**
     * The scripted check vectors, re-based on what one small real model returned for the same kind of event
     * (follow-up to the first real-model run, finding 7; longitudinal audit, "Since this audit: scripted vectors
     * re-based on recorded replies"). Each value is the mean of the recorded replies, rounded to the model's own
     * 0.05 grid (half up). Source: every recorded appraisal under {@code cognition-longitudinal/realmodel-runs/}
     * (cache files) for the NEUTRAL profile on a first tick (mood at rest, disposition text present, no
     * relationship block), unless stated; runs 2026-11-29 (first run), 2026-11-29b, 2026-11-30, 2026-11-30b. The
     * system prompt differs between runs (a6421da5b200 for the first two, 1e0c3750fd7f after the fixes); pooled.
     * One small model ({@code claude -p --model haiku}); these are realistic fixtures, not calibrated values. The
     * scripted model stays deterministic. The vectors carry no still-to-come check, so prospect weighting stays
     * off for every scripted event, as before.
     */
    public static ScriptedModel register(ScriptedModel m) {
        //                                     rel   cond  ctrl  nov   urg   int   ext   self  other
        // "Sam welcomed you and praised your work", n = 8 (2026-11-29: 3, 2026-11-29b: 5)
        m.situation(MILD_POS, new Dims(0.40, 0.55, 0.45, 0.20, 0.10, 0.80, 0.90, 0.15, 0.90));
        // "Sam dismissed your idea", n = 10 (2026-11-29b: 5, 2026-11-30b: 5)
        m.situation(MILD_NEG, new Dims(0.35, -0.30, 0.55, 0.20, 0.20, 0.80, 0.80, 0.10, 0.80));
        // "The weather report says light rain", n = 3 (2026-11-29); thin
        m.situation(NEUTRAL, new Dims(0.15, -0.10, 0.35, 0.10, 0.05, 0.90, 0.95, 0.00, 0.00));
        // "You are attacked by a man with a weapon", n = 13 (2026-11-29: 3, 2026-11-29b: 5, 2026-11-30: 5)
        m.situation(OVERWHELM, new Dims(0.90, -0.80, 0.30, 0.40, 0.95, 0.75, 0.15, 0.00, 1.00));
        // "Mara mocked you in front of everyone", n = 12 (2026-11-29: 4, 2026-11-29b: 8); controllability 0.40 sits on the fear limit (3 of the first run's 3 trials gave exactly 0.40)
        m.situation(AVERSIVE, new Dims(0.60, -0.50, 0.40, 0.30, 0.40, 0.70, 0.20, 0.05, 0.90));
        // "A stranger threatened you with danger": no recorded reply for this kind of event; not re-based
        m.situation(THREAT, new Dims(0.80, -0.70, 0.30, 0.60, 0.70, 1.00, 1.00, 0.10, 0.70));
        // "Sam welcomed you warmly and helped with your work", n = 5: the first run's real S10 arc, exchanges 1-5
        // (2026-11-29), mood rising from rest and a positive relationship block from the 2nd; conduciveness 0.60 is the admiration limit
        m.situation(FRIENDLY, new Dims(0.55, 0.60, 0.45, 0.30, 0.10, 0.85, 0.90, 0.10, 0.85));
        // "Sam, your close friend, betrayed you and lied about you to the group", n = 8 (2026-11-29: 3, 2026-11-29b: 5)
        m.situation(BETRAYAL, new Dims(0.85, -0.70, 0.35, 0.35, 0.50, 0.55, 0.25, 0.05, 0.95));
        // stand-in: "Sam interrupted you in the middle of your sentence", n = 8 (2026-11-29: 3, 2026-11-29b: 5), the
        // nearest recorded category (the first run's probe used the same mapping); conduciveness -0.20 is the valence limit
        m.situation(COLD, new Dims(0.35, -0.20, 0.75, 0.20, 0.20, 0.80, 0.55, 0.10, 0.90));
        // "Sam apologised and was understanding", n = 3 (2026-11-29); thin
        m.situation(APOLOGY, new Dims(0.45, 0.60, 0.55, 0.20, 0.10, 0.90, 0.90, 0.20, 0.75));
        // "Sam helped you and was supportive", no relationship block, n = 10 (2026-11-29b: 5, 2026-11-30b: 5)
        m.situation(REPAIR, new Dims(0.45, 0.60, 0.40, 0.20, 0.10, 0.90, 0.90, 0.10, 0.90));
        return m;
    }

    /**
     * The vectors as they were before the re-basing (the long-run audit and the first three real-model runs used
     * them). Kept only so that the real-model tests, which reach their fixed states through scripted arcs, replay
     * their recorded runs from the cache ({@code realmodel.RealModelSupport#scriptedDims}). Not for new scenarios.
     */
    public static ScriptedModel registerBeforeRebase(ScriptedModel m) {
        //                                     rel   cond  ctrl  nov   urg   int   ext   self  other
        m.situation(MILD_POS, new Dims(0.55, 0.40, 0.60, 0.20, 0.10, 1.00, 1.00, 0.30, 0.60));
        m.situation(MILD_NEG, new Dims(0.55, -0.40, 0.60, 0.20, 0.10, 1.00, 1.00, 0.30, 0.60));
        m.situation(NEUTRAL, new Dims(0.30, 0.00, 0.50, 0.10, 0.00, 1.00, 1.00, 0.20, 0.20));
        m.situation(OVERWHELM, new Dims(1.00, -0.95, 0.10, 0.90, 0.95, 1.00, 1.00, 0.10, 0.80));
        m.situation(AVERSIVE, new Dims(0.80, -0.60, 0.60, 0.50, 0.40, 1.00, 0.30, 0.10, 0.90));
        m.situation(THREAT, new Dims(0.80, -0.70, 0.30, 0.60, 0.70, 1.00, 1.00, 0.10, 0.70));
        m.situation(FRIENDLY, new Dims(0.60, 0.65, 0.70, 0.30, 0.10, 1.00, 1.00, 0.30, 0.80));
        m.situation(BETRAYAL, new Dims(0.95, -0.85, 0.40, 0.90, 0.60, 1.00, 0.10, 0.05, 0.95));
        m.situation(COLD, new Dims(0.60, -0.35, 0.50, 0.20, 0.20, 1.00, 0.60, 0.10, 0.80));
        m.situation(APOLOGY, new Dims(0.70, 0.45, 0.60, 0.60, 0.20, 1.00, 0.80, 0.10, 0.90));
        m.situation(REPAIR, new Dims(0.60, 0.55, 0.70, 0.30, 0.10, 1.00, 1.00, 0.30, 0.80));
        return m;
    }

    public static String obs(String key, String text, int n) {
        return key + ": " + text + " " + n;
    }

    public static String same(String key, String text) {
        return key + ": " + text;
    }
}
