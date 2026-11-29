package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.cognition.interaction.StandingIrritationAsAngerTest.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Under sustained provocation the irritation state, which carries the agent's personality (its accrual and its
 * leak are derived from Hostility, Emotional Lability and reappraisal capacity), must reach the felt anger whatever
 * the sensitisation state, which carries none. Both are leaky sums of the same partner's provocations; when the
 * sensitisation state could fill the shared amplification headroom on its own, and raised irritation in the floor,
 * a higher irritation made almost no difference to the anger it produced (trace in the longitudinal audit,
 * "Since this audit: personality under sustained provocation": by the fifth insult the gain was 1.81 to 1.86 for
 * every profile, and at the fiftieth the floor was 0.96 to 0.98 of the provocation). Property: the effect of a fixed
 * irritation difference on the felt anger is not taken away by sensitisation (at least half of it survives a
 * saturated sensitisation state), on the amplified route and on the floor route. Published direction: trait anger
 * acts on aggression under provocation (Bettencourt et al. 2006, abstract), high trait anger goes with more state
 * anger across provocations (Deffenbacher et al. 1996, abstract), rumination sustains and intensifies it (Wilkowski
 * &amp; Robinson 2010, abstract). The one-half is the test's margin, not a model constant.
 */
class IrritationPassThroughTest {

    static final double LOW = 0.75;
    static final double HIGH = 0.85;
    static final double SATURATED = 5.0;   // the sensitisation reached by the fifth insult a minute apart

    @Test
    void sensitisationDoesNotEraseIrritationOnTheAmplifiedRoute() {
        double p = 0.6;
        var reproach = appraisal(e(EmotionType.REPROACH, 0.5));
        double fresh = angerFamilyPeak(amplify(reproach, HIGH, 0.0, p)) - angerFamilyPeak(amplify(reproach, LOW, 0.0, p));
        double sensitised = angerFamilyPeak(amplify(reproach, HIGH, SATURATED, p)) - angerFamilyPeak(amplify(reproach, LOW, SATURATED, p));
        System.out.printf("[pass-through, amplified] irritation %.2f -> %.2f: %.4f unsensitised, %.4f sensitised%n",
                          LOW, HIGH, fresh, sensitised);
        assertThat(fresh).isGreaterThan(0.0);
        assertThat(sensitised).isGreaterThanOrEqualTo(0.5 * fresh);
    }

    @Test
    void sensitisationDoesNotEraseIrritationOnTheFloorRoute() {
        double p = 0.6;
        var faint = appraisal(e(EmotionType.REPROACH, 0.05));
        double fresh = anger(amplify(faint, HIGH, 0.0, p)) - anger(amplify(faint, LOW, 0.0, p));
        double sensitised = anger(amplify(faint, HIGH, SATURATED, p)) - anger(amplify(faint, LOW, SATURATED, p));
        System.out.printf("[pass-through, floor] irritation %.2f -> %.2f: %.4f unsensitised, %.4f sensitised%n",
                          LOW, HIGH, fresh, sensitised);
        assertThat(fresh).isGreaterThan(0.0);
        assertThat(sensitised).isGreaterThanOrEqualTo(0.5 * fresh);
    }

    @Test
    void theAngerStaysMonotoneInIrritationAndBoundedByTheProvocation() {
        double p = 0.6;
        for (double s : new double[]{0.0, 1.0, SATURATED, 50.0}) {
            double prev = -1;
            for (double irr = 0.15; irr <= 0.999; irr += 0.05) {
                double a = anger(amplify(appraisal(e(EmotionType.REPROACH, 0.05)), irr, s, p));
                assertThat(a).as("S %.1f E %.2f", s, irr).isGreaterThanOrEqualTo(prev - 1e-12).isLessThanOrEqualTo(p + 1e-12);
                prev = a;
            }
        }
    }
}
