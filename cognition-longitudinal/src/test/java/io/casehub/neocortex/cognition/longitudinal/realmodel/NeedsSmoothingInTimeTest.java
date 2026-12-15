package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntPredicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Pipeline predictions of docs/research/2026-12-13-motive-system-protocol.md section 30.4 (the interval at one
 * minute; section 29's S6 to S9 at one hour are recorded in 30.1), on the dry run of section 27.2 (script, events and clock unchanged). Scripted; no model call. Gate:
 * {@code -Dneeds.probe=true}. The lines read are written to {@code target/needs-probe/smoothing-in-time.txt}.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsSmoothingInTimeTest {

    private static final List<String> REPORT = new ArrayList<>();

    private static double[] levels(boolean hourlyIdle, IntPredicate takeUpAfterTurn, String name) {
        var day = Day.open(NeedsProbe.WORD_B, NeedsProbe.OFFER_OBSERVATION);
        if (hourlyIdle) {day.withHourlyIdleTicks();}
        var out = new double[8];
        var sb = new StringBuilder(name);
        for (int turn = 1; turn <= 8; turn++) {
            var t = day.next();
            out[turn - 1] = t.level();
            sb.append(String.format(Locale.ROOT, " | %.4f/%s", t.level(), t.number()));
            if (takeUpAfterTurn.test(turn)) {day.takeUp();}
        }
        REPORT.add(sb.toString());
        if (hourlyIdle) {day.trace.stream().limit(40).forEach(l -> REPORT.add("    " + l));}
        return out;
    }

    private static void write() throws IOException {
        Files.createDirectories(NeedsProbe.ROOT);
        Files.write(NeedsProbe.ROOT.resolve("smoothing-in-time.txt"), REPORT);
    }

    @Test
    void takeUpRefuseAndAlternate() throws IOException {
        double[] takeUp = levels(false, turn -> true, "take-up, ticks at turns only");
        double[] refuse = levels(false, turn -> false, "refuse, ticks at turns only");
        double[] alternate = levels(false, turn -> turn % 2 == 1, "alternate, ticks at turns only");
        write();

        double[] s6 = {0.91, 0.34, 0.34, 0.34, 0.34, 0.34, 0.34, 0.34};
        double[] s7 = {0.91, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00, 1.00};
        double[] s8 = {0.91, 0.34, 0.50, 0.34, 0.50, 0.34, 0.50, 0.34};
        for (int i = 0; i < 8; i++) {
            assertThat(takeUp[i]).as("S6 turn %d", i + 1).isCloseTo(s6[i], within(0.01));
            assertThat(refuse[i]).as("S7 turn %d", i + 1).isCloseTo(s7[i], within(0.01));
            assertThat(alternate[i]).as("S8 turn %d", i + 1).isCloseTo(s8[i], within(0.01));
        }
    }

    /**
     * S9: two hosts, the same exchanges at the same clock times; one also ticks once an hour between turns.
     * Fails (sections 30.1, 30.2): an exchange is not counted by the affiliation source until the partner is
     * next present. Re-enable when that is fixed.
     */
    @Test
    @org.junit.jupiter.api.Disabled("fails: protocol section 30.2, an exchange is not counted until the partner is next present")
    void s9_aHostThatAlsoTicksHourlyBetweenTurns() throws IOException {
        double[] takeUp = levels(false, turn -> true, "take-up, ticks at turns only");
        double[] takeUpHourly = levels(true, turn -> true, "take-up, hourly idle ticks between turns");
        double worst = 0;
        for (int i = 0; i < 8; i++) {worst = Math.max(worst, Math.abs(takeUp[i] - takeUpHourly[i]));}
        REPORT.add(String.format(Locale.ROOT, "largest difference between the two hosts: take-up %.4f", worst));
        write();
        assertThat(worst).as("S9: take-up path, turns-only host against hourly host").isLessThanOrEqualTo(0.03);
    }
}
