package io.casehub.neocortex.social.inference;

import java.util.Objects;

/** Everything that parameterises one observer's inference. Plain data. */
public record InferenceParameters(LikelihoodTable likelihoods, InferenceBias bias, BiasGains gains,
                                  TestimonyParameters testimony, SecondOrderParameters secondOrder,
                                  TrustParameters trust, int maxHypotheses, NightParameters night) {

    /** Enumeration limit: C(25,4) = 12,650 fits easily; the default allows up to 250,000 assignments. */
    public static final int DEFAULT_MAX_HYPOTHESES = 250_000;

    /** The shape before nights were modelled; {@code night} takes its defaults. */
    public InferenceParameters(LikelihoodTable likelihoods, InferenceBias bias, BiasGains gains,
                               TestimonyParameters testimony, SecondOrderParameters secondOrder,
                               TrustParameters trust, int maxHypotheses) {
        this(likelihoods, bias, gains, testimony, secondOrder, trust, maxHypotheses, null);
    }

    public InferenceParameters {
        night = night == null ? NightParameters.defaults() : night;
        Objects.requireNonNull(likelihoods);
        Objects.requireNonNull(bias);
        Objects.requireNonNull(gains);
        Objects.requireNonNull(testimony);
        Objects.requireNonNull(secondOrder);
        Objects.requireNonNull(trust);
        if (maxHypotheses < 1) {
            throw new IllegalArgumentException("maxHypotheses must be positive");
        }
    }

    /** Default table with the mild human-like bias. */
    public static InferenceParameters defaults() {
        return new InferenceParameters(LikelihoodTable.defaults(), InferenceBias.HUMAN_DEFAULT, BiasGains.defaults(),
                TestimonyParameters.defaults(), SecondOrderParameters.defaults(), TrustParameters.defaults(),
                DEFAULT_MAX_HYPOTHESES);
    }

    /** Default table, all biases off. */
    public static InferenceParameters ideal() {
        return defaults().withBias(InferenceBias.IDEAL);
    }

    public InferenceParameters withBias(InferenceBias b) {
        return new InferenceParameters(likelihoods, b, gains, testimony, secondOrder, trust, maxHypotheses, night);
    }

    public InferenceParameters withNight(NightParameters nightParameters) {
        return new InferenceParameters(likelihoods, bias, gains, testimony, secondOrder, trust, maxHypotheses,
                nightParameters);
    }
}
