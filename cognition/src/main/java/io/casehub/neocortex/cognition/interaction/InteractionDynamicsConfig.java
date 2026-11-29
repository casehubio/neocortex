package io.casehub.neocortex.cognition.interaction;

import java.time.Duration;

/**
 * Every constant of the temporal-dynamics mechanisms. None of these values is a published
 * constant; each is a design choice whose direction follows the source cited in
 * {@code docs/research/2026-11-28-temporal-dynamics-rationale.md}.
 *
 * @param historySize               turns kept per partner (both speakers)
 * @param exchangeGap               silence after which a turn opens a new exchange
 * @param repeatThreshold           similarity at or above which two turns count as the same content
 * @param irritationTimeConstant    e-folding time of partner-specific irritation (neutral personality)
 * @param generalTimeConstant       e-folding time of general irritability (the spill-over store)
 * @param patienceTimeConstant      e-folding time of patience recovering toward 1
 * @param sensitisationTimeConstant e-folding time of sensitisation (spontaneous recovery)
 * @param ownRepetitionHalfLife     half-life of the weight of something the agent said earlier
 * @param irritationGain            fraction of the remaining headroom one full provocation adds
 * @param spillFraction             share of each provocation that also feeds general irritability
 * @param spillReach                how much general irritability reaches any one partner (k in 1-(1-I)(1-kG))
 * @param positiveDrain             fraction of irritation a fully positive exchange removes
 * @param repairRelease             fraction of partner irritation an apology or concession releases
 * @param repairGeneralRelease      fraction of general irritability an apology or concession releases
 * @param repeatRequestCost         patience drawn per extra time a request has been made (capped at three)
 * @param answeredRequestCost       patience drawn when a request the agent had already answered comes again
 * @param tangentCost               patience drawn per turn of a run of tangents (capped at three)
 * @param interruptionCost          patience drawn by an interruption
 * @param aversiveCost              patience drawn by an aversive, other-caused turn at full aversiveness
 * @param patienceRestore           fraction of lost patience a fair, relevant, responsive turn restores
 * @param repairPatienceRestore     fraction of lost patience a repair restores
 * @param sensitisationCeiling      not read since 2026-11-29: sensitisation no longer adds to the anger-family
 *                                  gain or floor (it acts through the habituation decrement; see
 *                                  {@code InteractionModulation.angerGain}); kept so existing configurations load
 * @param irritationAngerGain       extra anger-family gain per unit of effective irritation
 * @param depletionAngerGain        extra anger-family gain per unit of depletion, scaled by provocation
 * @param shortTemperThreshold      effective irritation at which the agent is short-tempered (fresh pool)
 * @param depletionThresholdDrop    fraction by which full depletion lowers that threshold
 * @param depletionIrritationGain   extra irritation gain per unit of depletion
 * @param impatienceConducivenessShift conduciveness removed at zero patience
 * @param impatienceUrgencyShift    urgency added at zero patience
 * @param boredomRate               EMA rate at which boredom follows the low-novelty, low-relevance signal
 * @param boredomTimeConstant       e-folding time of boredom between exchanges
 * @param offTopicRelevance         relevance below which a turn counts as off the point
 * @param ownReluctanceThreshold    reluctance at which "I have said this already" is described
 * @param moodBiasScale             size of the standing mood bias at full irritation
 * @param regulationTemperLoad      fraction of the remaining resource that full irritation takes from regulation
 * @param suppressionLeak           fraction of suppression's effectiveness lost at full irritation
 */
public record InteractionDynamicsConfig(
        int historySize,
        Duration exchangeGap,
        double repeatThreshold,
        Duration irritationTimeConstant,
        Duration generalTimeConstant,
        Duration patienceTimeConstant,
        Duration sensitisationTimeConstant,
        Duration ownRepetitionHalfLife,
        double irritationGain,
        double spillFraction,
        double spillReach,
        double positiveDrain,
        double repairRelease,
        double repairGeneralRelease,
        double repeatRequestCost,
        double answeredRequestCost,
        double tangentCost,
        double interruptionCost,
        double aversiveCost,
        double patienceRestore,
        double repairPatienceRestore,
        double sensitisationCeiling,
        double irritationAngerGain,
        double depletionAngerGain,
        double shortTemperThreshold,
        double depletionThresholdDrop,
        double depletionIrritationGain,
        double impatienceConducivenessShift,
        double impatienceUrgencyShift,
        double boredomRate,
        Duration boredomTimeConstant,
        double offTopicRelevance,
        double ownReluctanceThreshold,
        double moodBiasScale,
        double regulationTemperLoad,
        double suppressionLeak) {

    public InteractionDynamicsConfig {
        if (historySize < 4) {throw new IllegalArgumentException("historySize must be >= 4");}
    }

    public static InteractionDynamicsConfig defaults() {
        return new InteractionDynamicsConfig(
                24, Duration.ofMinutes(10), 0.6,
                Duration.ofMinutes(30), Duration.ofMinutes(10), Duration.ofMinutes(30), Duration.ofMinutes(15),
                Duration.ofMinutes(30),
                0.30, 0.35, 0.5, 0.30, 0.5, 0.25,
                0.08, 0.10, 0.06, 0.12, 0.08, 0.10, 0.30,
                1.0, 1.0, 0.5,
                0.45, 0.4, 0.8,
                0.4, 0.3,
                0.3, Duration.ofMinutes(20), 0.15, 0.5,
                0.4, 0.5, 0.5);
    }
}
