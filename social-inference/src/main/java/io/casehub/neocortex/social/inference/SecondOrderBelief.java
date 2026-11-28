package io.casehub.neocortex.social.inference;

/**
 * The observer's estimate of what {@code holder} believes about {@code about}.
 *
 * @param holder          whose belief is estimated
 * @param about           the player the belief is about
 * @param estimate        estimated P(holder thinks {@code about} is a traitor), mixing the two branches below
 *                        by the observer's own P(holder is a traitor)
 * @param displayed       the branch where the holder is faithful: public common ground conditioned on the holder
 *                        being faithful, shifted by the holder's own acts toward {@code about}
 * @param ifHolderTraitor the branch where the holder is a traitor and so knows: the observer's P(about is a traitor |
 *                        holder is a traitor)
 * @param pHolderTraitor  the observer's P(holder is a traitor)
 * @param actOffset       accumulated log-odds shift from the holder's acts (votes, accusations, defences, contradictions)
 */
public record SecondOrderBelief(String holder, String about, double estimate, double displayed,
                                double ifHolderTraitor, double pHolderTraitor, double actOffset) {
}
