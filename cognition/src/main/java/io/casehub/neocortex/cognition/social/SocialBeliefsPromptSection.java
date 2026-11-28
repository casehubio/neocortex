package io.casehub.neocortex.cognition.social;

import io.casehub.neocortex.cognition.prompt.BlockTag;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.SectionTier;
import io.casehub.neocortex.social.inference.BeliefExplanation;
import io.casehub.neocortex.social.inference.Betrayal;
import io.casehub.neocortex.social.inference.EvidenceContribution;
import io.casehub.neocortex.social.inference.ExposureEntry;
import io.casehub.neocortex.social.inference.PlayerBelief;
import io.casehub.neocortex.social.inference.Role;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Describes where the agent stands with the people around it: whom it suspects and on what
 * evidence, whom it has come to think is safe, who seems to suspect it, who has turned on it,
 * and, for someone with something to hide, whether its account is holding together.
 *
 * <p>State only: what the agent believes and why. It never says whom to accuse, how to vote
 * or what to say. Beliefs are put in words, not numbers; the word boundaries are design choices.
 */
public final class SocialBeliefsPromptSection implements CognitionPromptRenderer {

    static final int MAX_SUSPECTS = 3;
    static final int MAX_CLEARED = 2;
    static final int MAX_SUSPECTING = 3;
    static final int REASONS = 2;
    /** Others' suspicion of the agent is mentioned from this far above the base rate. */
    static final double SUSPECTED_FLOOR = 0.15;

    private final SocialBeliefs social;

    public SocialBeliefsPromptSection(SocialBeliefs social) {
        this.social = social;
    }

    @Override
    public BlockTag blockTag() {
        return BlockTag.SOCIAL;
    }

    @Override
    public SectionTier sectionTier() {
        return SectionTier.CORE;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        String self = context.agentId();
        var position = social.position(self);
        if (position == null) {return null;}
        var lines = new ArrayList<String>();

        var living = position.beliefs().players().stream()
                             .filter(b -> b.alive() && !b.player().equals(self)).toList();

        living.stream().filter(b -> b.certain() && b.pTraitor() >= 1.0)
              .forEach(b -> lines.add("You know " + b.player() + " is a traitor."));

        living.stream().filter(b -> !b.certain() && suspicion(b) != null)
              .sorted(Comparator.comparingDouble(PlayerBelief::pTraitor).reversed()).limit(MAX_SUSPECTS)
              .forEach(b -> lines.add("You think " + b.player() + " " + suspicion(b)
                                      + reasons(self, b.player(), true) + "."));

        living.stream().filter(b -> !b.certain() && b.pTraitor() <= b.prior() * 0.5)
              .sorted(Comparator.comparingDouble(PlayerBelief::pTraitor)).limit(MAX_CLEARED)
              .forEach(b -> lines.add("You think " + b.player() + " is probably faithful"
                                      + reasons(self, b.player(), false) + "."));

        double base = living.isEmpty() ? 0.0 : living.getFirst().prior();
        position.exposure().entries().stream()
                .filter(e -> living.stream().anyMatch(b -> b.player().equals(e.holder())))
                .filter(e -> e.suspicionOfMe() - base >= SUSPECTED_FLOOR)
                .sorted(Comparator.comparingDouble(ExposureEntry::suspicionOfMe).reversed()).limit(MAX_SUSPECTING)
                .forEach(e -> lines.add(e.holder() + " seems to " + suspecting(e.suspicionOfMe() - base) + "."));

        for (Betrayal b : position.recentBetrayals()) {
            lines.add(b.betrayer() + " had been on your side and has turned on you.");
        }

        var knowledge = social.knowledge(self);
        var story = position.exposure().story();
        if (knowledge != null && knowledge.role() == Role.TRAITOR && story != null && story.contradictedPairs() > 0) {
            lines.add(story.contradictedPairs() == 1
                      ? "One thing you have said has been shown to be untrue to someone who heard it."
                      : "Several things you have said have been shown to be untrue to people who heard them.");
        }
        return lines.isEmpty() ? null : String.join(" ", lines);
    }

    private static @Nullable String suspicion(PlayerBelief b) {
        double p = b.pTraitor();
        if (p >= 0.99) {return "is almost certainly a traitor";}
        if (p >= 0.8) {return "is very likely a traitor";}
        if (p >= 0.55) {return "is likely a traitor";}
        if (p >= b.prior() * 1.25) {return "is more suspect than most";}
        return null;
    }

    private static String suspecting(double excess) {
        if (excess >= 0.5) {return "be convinced you are a traitor";}
        if (excess >= 0.3) {return "suspect you strongly";}
        return "have some suspicion of you";
    }

    /** The strongest pieces of evidence pointing the way the belief has gone. */
    private String reasons(String self, String subject, boolean towardsTraitor) {
        BeliefExplanation explanation = social.inference().explain(self, subject, 6);
        List<String> found = explanation.contributions().stream()
                .filter(c -> towardsTraitor ? c.logLikelihoodRatio() > 0 : c.logLikelihoodRatio() < 0)
                .map(EvidenceContribution::description).distinct().limit(REASONS).toList();
        if (found.isEmpty()) {return "";}
        return ": " + String.join("; ", found);
    }
}
