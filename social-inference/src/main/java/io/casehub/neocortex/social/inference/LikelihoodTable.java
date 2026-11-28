package io.casehub.neocortex.social.inference;

/**
 * How likely each observable act is under each role assignment. Every default is a design choice; the
 * reasons are in {@code docs/research/2026-11-28-hidden-role-inference-rationale.md}, table L.
 *
 * @param accused           X accused Y
 * @param defended          X defended Y
 * @param voted             X voted to banish Y
 * @param votedForced       X voted to banish Y with an already-decided majority
 * @param conferred         X and Y seen conferring (symmetric)
 * @param voteChangedAfter  X changed vote after Y spoke (actor = X, target = the speaker Y)
 * @param silent            X stayed silent
 * @param claimFalse        a claim by X proved false
 * @param claimTrue         a claim by X proved true
 * @param murderAccuserBoost extra relative weight (beta) of a living faithful player as a murder victim if they
 *                           have accused or voted against any traitor: weight = 1 + beta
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

    public static LikelihoodTable defaults() {
        return new LikelihoodTable(
                new DyadLikelihood(1.0, 1.4, 1.2, 0.3),   // accused
                new DyadLikelihood(1.0, 0.7, 0.8, 2.0),   // defended
                new DyadLikelihood(1.0, 1.5, 1.0, 0.15),  // voted
                new DyadLikelihood(1.0, 1.2, 1.0, 0.7),   // voted with a decided majority
                new DyadLikelihood(1.0, 1.0, 1.0, 1.8),   // conferred
                new DyadLikelihood(1.0, 1.2, 1.0, 1.5),   // vote changed after speaker
                new MonadLikelihood(1.0, 1.3),            // silent
                new MonadLikelihood(0.10, 0.35),          // claim proved false
                new MonadLikelihood(0.90, 0.65),          // claim proved true
                1.0);
    }
}
