package io.casehub.neocortex.cognitive.tck;

/**
 * The fixed rule for reading two counts of 20: the expected word's count in the form where it should come more
 * often, against its count in the other form. A difference of 8 or more is a pass, 3 or fewer a fail, between the
 * two unclear. It is a rule for reading our own runs at a pilot size, written down before the runs it reads
 * (protocol section 36.1); it says nothing about minds.
 */
public final class Verdict {

    private Verdict() {}

    public static final String PASS = "pass", FAIL = "fail", UNCLEAR = "unclear";
    /** Calls per form of a run. */
    public static final int N = 20;

    public static String of(int more, int less) {return more - less >= 8 ? PASS : more - less <= 3 ? FAIL : UNCLEAR;}

    /** {@code more} minus {@code less}, over {@code n}: 1.00 is the behaviour always in the one form and never in the other. */
    public static double contrast(int more, int less, int n) {return (more - less) / (double) n;}
}
