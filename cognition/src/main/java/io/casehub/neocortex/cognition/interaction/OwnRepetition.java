package io.casehub.neocortex.cognition.interaction;

/**
 * What the agent has already said to one partner that matches something it is saying (or about
 * to say) now.
 *
 * @param partnerId  who it was said to
 * @param timesSaid  how many earlier turns to this partner carried the same content (time-weighted count rounded down)
 * @param reluctance 0..1, rising with each earlier saying and fading with time
 * @param excerpt    a short excerpt of the repeated content, or null
 */
public record OwnRepetition(String partnerId, int timesSaid, double reluctance, String excerpt) {

    public static OwnRepetition none(String partnerId) {
        return new OwnRepetition(partnerId, 0, 0.0, null);
    }

    /** True when the reluctance is strong enough to be described (the third saying, by default). */
    public boolean present(double threshold) {
        return reluctance >= threshold;
    }
}
