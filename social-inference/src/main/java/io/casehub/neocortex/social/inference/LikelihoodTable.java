package io.casehub.neocortex.social.inference;

/**
 * How likely each observable act is under each role assignment. Only ratios between the cells of a row matter.
 *
 * <p>Two classes of evidence enter the joint. <b>Structural</b> evidence follows from the rules of the game alone
 * and is not in this table: a murder victim is faithful, a revealed role is certain, a resolved role claim
 * settles its subject. <b>Behavioural</b> evidence is this table: how often each kind of player does each act. No
 * cell is fitted to game data. Each is either a design choice inside the range the published evidence allows,
 * or a design choice with no evidence at all; the inventory, the sources (each confirmed by search) and the
 * allowed ranges are in {@code docs/research/2026-12-01-social-inference-evidence.md}, and the reasons in
 * {@code docs/research/2026-11-28-hidden-role-inference-rationale.md}, table L.
 *
 * <p>Bound on a faithful player's judgement. A faithful accuser, voter or defender is judging, from demeanour and
 * play, whether another player is lying about their role. Bond &amp; DePaulo (2006, meta-analysis, 24,483 judges)
 * found lies judged deceptive 47% of the time and truths judged truthful 61% of the time. A judgement
 * "deceptive" therefore carries a likelihood ratio of about 0.47 / 0.39 = 1.21 for the target being a liar, and a
 * judgement "truthful" about 0.61 / 0.53 = 1.15 against. The defaults keep the faithful-actor ratios (ft / ff of
 * {@code accused} and {@code voted}, ff / ft of {@code defended}) within 1.25; individual differences come from
 * {@link InferenceBias}, not from a sharper table. Laboratory lie judgements are not round-table accusations, so
 * the bound is an evidence-consistent ceiling, not a fitted value.
 *
 * <p>Hosts with logged games supply their own table here: build rows with {@link DyadLikelihood#fromCounts} and
 * {@link MonadLikelihood#fromCounts} and pass the table in {@link InferenceParameters}.
 *
 * @param accused           X accused Y
 * @param defended          X defended Y
 * @param voted             X voted to banish Y
 * @param votedForced       X voted to banish Y with an already-decided majority
 * @param conferred         X and Y seen conferring (symmetric)
 * @param voteChangedAfter  X changed vote after Y spoke (actor = X, target = the speaker Y)
 * @param silent            X stayed silent
 * @param claimFalse        an act claim by X proved false (a role claim's resolution is structural)
 * @param claimTrue         an act claim by X proved true
 * @param murderAccuserBoost extra relative weight (beta) of a living faithful player as a murder victim if they
 *                           have accused or voted against any traitor: weight = 1 + beta. Design choice.
 */
public record LikelihoodTable(DyadLikelihood accused, DyadLikelihood defended, DyadLikelihood voted,
                              DyadLikelihood votedForced, DyadLikelihood conferred, DyadLikelihood voteChangedAfter,
                              MonadLikelihood silent, MonadLikelihood claimFalse, MonadLikelihood claimTrue,
                              double murderAccuserBoost) {

    public LikelihoodTable {
        if (murderAccuserBoost < 0.0 || Double.isNaN(murderAccuserBoost)) {
            throw new IllegalArgumentException("murderAccuserBoost must be >= 0");
        }
        if (conferred.ft() != conferred.tf()) {
            throw new IllegalArgumentException("conferring is symmetric: ft must equal tf");
        }
    }

    /**
     * The default table. Labels as in the evidence document: [bounded] a design choice inside the range the
     * deception-detection evidence allows; [direction] a design choice whose direction has published support;
     * [unfitted] a design choice with no published evidence.
     */
    public static LikelihoodTable defaults() {
        return new LikelihoodTable(
                // accused: ft [bounded, was 1.4]; tf [unfitted]; tt [direction: hidden teammates rarely target each other]
                new DyadLikelihood(1.0, 1.2, 1.2, 0.3),
                // defended: ft [bounded, was 0.7; 0.87 = 1 / 1.15]; tf [unfitted]; tt [unfitted]
                new DyadLikelihood(1.0, 0.87, 0.8, 2.0),
                // voted: ft [bounded, was 1.5]; tt [direction: Kramer 2025, 95% of 76 votes for traitors were
                // cast by faithful players; value unfitted]
                new DyadLikelihood(1.0, 1.2, 1.0, 0.15),
                // voted with a decided majority: ft [bounded]; tt [unfitted: joining a decided vote is cheap cover]
                new DyadLikelihood(1.0, 1.2, 1.0, 0.7),
                // conferred [unfitted]
                new DyadLikelihood(1.0, 1.0, 1.0, 1.8),
                // vote changed after speaker [unfitted]
                new DyadLikelihood(1.0, 1.2, 1.0, 1.5),
                // silent: t [direction, was 1.3: in text Mafia the hidden team spoke more (Ibraheem et al. 2020)]
                new MonadLikelihood(1.0, 0.9),
                // act claim proved false / true [unfitted]
                new MonadLikelihood(0.10, 0.35),
                new MonadLikelihood(0.90, 0.65),
                // murderAccuserBoost [unfitted]
                1.0);
    }
}
