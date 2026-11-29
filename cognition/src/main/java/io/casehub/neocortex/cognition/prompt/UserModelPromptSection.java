package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognition.usermodel.UserProfile;
import org.jspecify.annotations.Nullable;

public class UserModelPromptSection implements CognitionPromptRenderer {

    private final UserModelOrchestrator userModel;

    public UserModelPromptSection(UserModelOrchestrator userModel) {
        this.userModel = userModel;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        if (context.subjectId() == null) {
            return null;
        }
        var profile = userModel.currentProfile(context.agentId(), context.subjectId(), context.tenantId());
        if (profile == null) {
            return null;
        }
        return render(profile);
    }

    private static String render(UserProfile profile) {
        var sb = new StringBuilder("User profile (" + profile.subjectId() + "):");
        sb.append("\n- Familiarity: ").append(String.format("%.1f", profile.familiarityScore()));
        sb.append("\n- Relationship stage: ").append(profile.relationshipStage());
        sb.append("\n- Interactions: ").append(profile.totalInteractions());
        sb.append("\n- ").append(describeAcquaintance(profile));
        if (profile.communicationStyle() != null) {
            sb.append("\n- Communication style: ").append(profile.communicationStyle());
        }
        if (profile.topicsOfInterest() != null) {
            sb.append("\n- Topics of interest: ").append(profile.topicsOfInterest());
        }
        if (profile.preferences() != null) {
            sb.append("\n- Preferences: ").append(profile.preferences());
        }
        var trust = profile.trust();
        if (trust != null && trust.events() > 0) {
            sb.append("\n- ").append(describeTrust(profile.subjectId(), trust));
        }
        return sb.toString();
    }

    /**
     * How well the character knows the other and how warmly it holds them, in words. Knowing someone is
     * not liking them: a persistent insulter is known well and not cared for. Acquaintance bands: below
     * 0.2 (fewer than three exchanges) barely known, below 0.5 (fewer than ten) known a little, else known
     * well; familiarity bands use the stage cut points 0.2 and 0.4; "dislike them" when
     * familiarity is below 0.2 and the bad exchanges outnumber the good. All design choices.
     * Description only.
     */
    public static String describeAcquaintance(UserProfile profile) {
        String who = profile.subjectId();
        double known = profile.acquaintance();
        if (known < 0.2) {return "You barely know " + who + ".";}
        String knowing = known < 0.5 ? "You know " + who + " a little" : "You know " + who + " well";
        double warmth = profile.familiarityScore();
        if (warmth >= 0.4) {return knowing + " and are close to them.";}
        if (warmth >= 0.2) {return knowing + " and feel some warmth toward them.";}
        if (profile.negativeSignals() > profile.positiveSignals()) {return knowing + " and dislike them.";}
        return knowing + " but are not close to them.";
    }

    /**
     * How far the character trusts the other, in words, and whether it has recovered from a betrayal.
     * The bands use the same cut points as the relationship stage tiers (0.2, 0.4, 0.6, 0.8); design
     * choice. Description only.
     */
    public static String describeTrust(String who, io.casehub.neocortex.cognition.usermodel.RelationalTrust trust) {
        return describeTrust(who, trust.value(), trust.recovered());
    }

    /**
     * As {@link #describeTrust(String, io.casehub.neocortex.cognition.usermodel.RelationalTrust)}, from a trust
     * value in [0, 1] and whether the last betrayal has been recovered from. Used where only the value is
     * held (the relational schema). Description only.
     */
    public static String describeTrust(String who, double t, boolean recovered) {
        String level = t >= 0.8 ? "You trust " + who + " deeply."
                       : t >= 0.6 ? "You trust " + who + "."
                       : t >= 0.4 ? "You are unsure how far " + who + " can be trusted."
                       : t >= 0.2 ? "You are wary of " + who + "."
                       : "You have no trust left in " + who + ".";
        if (!recovered) {
            level += " You trusted " + who + " more before they let you down, and that trust has not come back.";
        }
        return level;
    }
}
