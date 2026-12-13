package io.casehub.neocortex.cognitive.index;

import java.util.List;

/**
 * Affinity settings of an agent: the affinities a host seeds, and the derived reward profile.
 *
 * <p><b>Provenance:</b> unsourced — {@code rewardProfile}: {@code CognitiveDerivationEngine.deriveRewardProfile}
 * derives it from the risk and rule-following axes and six facets; each term carries its own label there. The
 * derivation had no citation before the removal (docs/research/2026-12-12-citation-audit-2.md, section 5: "no citation
 * at all") and none is recorded in docs/research/2026-11-29-citation-audit.md or
 * docs/research/2026-12-13-decision-literature.md; not yet searched with a browser (2026-12-13).
 *
 * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). The design names
 * curiosity and habituation settings as the intended readers
 * (docs/specs/issue-1254-cold-start-seeding/2026-12-07-cold-start-seeding-design.md, "Reward Profile Usage"). The
 * component and its derivation were removed on 2026-12-12 (B7) for having no reader and no source, and restored on
 * 2026-12-13: neither is a reason to delete under the provenance rule.
 *
 * @param seeded        the affinities a host seeds; null reads as empty.
 * @param rewardProfile the derived reward profile. May be null: a host profile that sets {@code affinityProfile}
 *                      replaces the derived one whole ({@code BehavioralDefaults.mergeWith}), reward profile included.
 */
public record AffinityProfile(
        List<SeededAffinity> seeded,
        RewardProfile rewardProfile
) {
    public AffinityProfile {
        seeded = seeded != null ? List.copyOf(seeded) : List.of();
    }

    public static final AffinityProfile EMPTY =
            new AffinityProfile(List.of(), null);
}
