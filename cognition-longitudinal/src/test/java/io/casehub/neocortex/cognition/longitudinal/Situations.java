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

    public static ScriptedModel register(ScriptedModel m) {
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
