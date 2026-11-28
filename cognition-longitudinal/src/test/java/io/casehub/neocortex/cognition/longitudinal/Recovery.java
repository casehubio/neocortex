package io.casehub.neocortex.cognition.longitudinal;

import java.util.Locale;

/** Recovery of one variable after a perturbation at a known row. */
public record Recovery(String variable, double baseline, double peak, int peakRow, int halfRow, int baselineRow) {

    /**
     * @param from      first row after the perturbation
     * @param baseline  the variable's value before the perturbation
     * @param tolerance distance from baseline counted as "back"; also the minimum excursion that counts
     */
    public static Recovery of(Recorder rec, String column, int from, double baseline, double tolerance) {
        int n = rec.rows().size();
        int peakRow = from;
        double peakDev = 0;
        for (int i = from; i < Math.min(n, from + 5); i++) {
            double dev = Math.abs(rec.d(i, column) - baseline);
            if (dev > peakDev) {peakDev = dev; peakRow = i;}
        }
        double peak = rec.d(peakRow, column);
        if (peakDev < tolerance) {return new Recovery(column, baseline, peak, peakRow, peakRow, peakRow);}
        int half = -1, back = -1;
        for (int i = peakRow; i < n; i++) {
            double dev = Math.abs(rec.d(i, column) - baseline);
            if (half < 0 && dev <= peakDev / 2) {half = i;}
            if (dev <= tolerance) {back = i; break;}
        }
        return new Recovery(column, baseline, peak, peakRow, half, back);
    }

    public boolean recovered() {return baselineRow >= 0;}

    public String describe(int perturbationRow) {
        return String.format(Locale.ROOT, "%s: baseline %.3f peak %.3f, half at +%s, baseline at +%s",
                variable, baseline, peak,
                halfRow < 0 ? "never" : Integer.toString(halfRow - perturbationRow),
                baselineRow < 0 ? "never" : Integer.toString(baselineRow - perturbationRow));
    }
}
