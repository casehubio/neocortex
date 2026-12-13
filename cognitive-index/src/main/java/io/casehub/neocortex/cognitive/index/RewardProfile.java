package io.casehub.neocortex.cognitive.index;

/**
 * Derived reward profile of an agent: three labels, each a three-way reading of a score in [0, 1].
 *
 * <p><b>Provenance:</b> unsourced — all three components. {@code CognitiveDerivationEngine.deriveRewardProfile}
 * computes each score from the risk and rule-following axes and from facets (Impulsivity, Rigid Perfectionism, Risk
 * Taking, Withdrawal, Anxiousness, Perseveration) and labels it: above 0.67 the high label, below 0.33 the low label,
 * otherwise MODERATE. Each term carries its own label there. The derivation had no citation before the removal
 * (docs/research/2026-12-12-citation-audit-2.md, section 5: "no citation at all") and none is recorded in
 * docs/research/2026-11-29-citation-audit.md or docs/research/2026-12-13-decision-literature.md; not yet searched with
 * a browser (2026-12-13). The design states a direction for each term and calls the coefficients design choices
 * (docs/specs/issue-543-affinity-profile-yaml/2026-12-07-affinity-profile-design.md, section 1).
 *
 * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). Removed on
 * 2026-12-12 (B7) for having no reader and no source, restored on 2026-12-13.
 */
public record RewardProfile(
        FeedbackSpeed feedbackSpeed,
        NoveltyDemand noveltyDemand,
        MasterySatisfaction masterySatisfaction
) {}
