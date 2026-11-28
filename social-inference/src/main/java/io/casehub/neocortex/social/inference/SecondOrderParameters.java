package io.casehub.neocortex.social.inference;

/**
 * Log-odds shifts in the estimate of what X believes about Y, from X's own acts toward Y. Design choices.
 *
 * @param accuse          X accused Y, or claimed Y a traitor
 * @param vote            X voted to banish Y
 * @param defend          X defended Y, or claimed Y faithful (negative)
 * @param confer          X and Y conferred (negative, both directions)
 * @param contradictionSeen X was told a claim by Y that contradicts what X saw
 */
public record SecondOrderParameters(double accuse, double vote, double defend, double confer, double contradictionSeen) {
    public static SecondOrderParameters defaults() {
        return new SecondOrderParameters(1.0, 1.5, -1.0, -0.3, 1.5);
    }
}
