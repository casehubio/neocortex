package io.casehub.neocortex.cognition.prompt;

import org.jspecify.annotations.Nullable;

import java.util.Map;

public class DirectiveSection implements CognitionPromptRenderer {

    /**
     * The preface of a section without one of its own. Every preface states what the section is for the
     * character; none addresses the actor (audit finding 16, {@link PromptFraming}). Design choice.
     */
    private static final String DEFAULT_DIRECTIVE = "This is part of your present state:";

    private static final String GOALS_PREFACE =
            "These goals have emerged from your inner motivations. They are what you are working "
            + "toward, and they draw your interest to the topics and questions that bear on them:";

    private static final Map<String, String> DIRECTIVES = Map.ofEntries(
            Map.entry("MoodPromptSection",
            "Your emotional state shapes your manner — warmth in generosity of thought, "
                    + "arousal in the pace and intensity of your words, dominance in whether you assert or defer:"),
            Map.entry("DrivePromptSection",
            "These motivations pull at you right now. The strongest of them most shapes what you want "
                    + "to talk about — high curiosity draws you toward probing questions, high affiliation "
                    + "toward connection, high competence toward demonstrating mastery:"),
            Map.entry("MentalModelPromptSection",
            "This is what you have come to believe about the person in front of you, from what they "
                    + "have said and done — the values you share, the desires you sense in them, the "
                    + "intentions you read in them:"),
            Map.entry("UserModelPromptSection",
            "This is your sense of who this person is and how your relationship has developed — "
                    + "how much of a stranger or a familiar companion they are to you:"),
            Map.entry("NarrativePromptSection",
            "These are the significant moments from your shared history — the episodes that "
                    + "defined your relationship and the themes that emerged from them:"),
            Map.entry("GoalPromptSection", GOALS_PREFACE),
            Map.entry("EmergentGoalPromptSection", GOALS_PREFACE),
            Map.entry("StrategyPromptSection",
            "These are interaction strategies you have learned tend to work well for you:"),
            Map.entry("BehavioralPromptSection",
            "These are your behavioral patterns. Established patterns are deep "
                    + "tendencies shaped by accumulated experience. Transient signals are gut "
                    + "reactions to the current situation — weaker, contextual, and they may "
                    + "not apply. Where the two conflict, the established patterns are the stronger pull:"),
            Map.entry("ChannelEmphasisPromptSection",
            "This situation shifts which channels of your inner experience are most "
                    + "vivid right now, and so what you notice:"),
            Map.entry("DissonancePromptSection",
            "Internal tension from contradictory beliefs or values — this shapes your "
                    + "emotional state and may surface in conversation:")
    );

    private static final Map<String, BlockTag> TAGS = Map.ofEntries(
            Map.entry("MoodPromptSection", BlockTag.MOOD),
            Map.entry("DrivePromptSection", BlockTag.DRIVES),
            Map.entry("CharacterDrivePromptSection", BlockTag.DRIVES),
            Map.entry("MentalModelPromptSection", BlockTag.MENTAL_MODEL),
            Map.entry("UserModelPromptSection", BlockTag.SOCIAL),
            Map.entry("NarrativePromptSection", BlockTag.NARRATIVE),
            Map.entry("GoalPromptSection", BlockTag.GOALS),
            Map.entry("EmergentGoalPromptSection", BlockTag.GOALS),
            Map.entry("StrategyPromptSection", BlockTag.STRATEGY),
            Map.entry("BehavioralPromptSection", BlockTag.BEHAVIORAL),
            Map.entry("DissonancePromptSection", BlockTag.DISSONANCE),
            Map.entry("AppraisalPromptSection", BlockTag.APPRAISAL),
            Map.entry("NeedsPyramidPromptSection", BlockTag.NEEDS),
            Map.entry("AttentionPromptSection", BlockTag.ATTENTION),
            Map.entry("ConsolidationPromptSection", BlockTag.CONSOLIDATION),
            Map.entry("ReflectionPromptSection", BlockTag.REFLECTION),
            Map.entry("TemporalFocusPromptSection", BlockTag.TEMPORAL),
            Map.entry("ConstraintPromptSection", BlockTag.CONSTRAINTS),
            Map.entry("DomainActivationPromptSection", BlockTag.PERSONALITY),
            Map.entry("SocialComparisonPromptSection", BlockTag.SOCIAL),
            Map.entry("SubThoughtPromptSection", BlockTag.APPRAISAL),
            Map.entry("ChannelEmphasisPromptSection", BlockTag.APPRAISAL),
            Map.entry("EntityKnowledgePromptSection", BlockTag.MENTAL_MODEL)
    );

    private final CognitionPromptRenderer delegate;
    private final String directive;
    private final @Nullable BlockTag tag;

    private DirectiveSection(CognitionPromptRenderer delegate, String directive,
                             @Nullable BlockTag tag) {
        this.delegate = delegate;
        this.directive = directive;
        this.tag = tag;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        var content = delegate.render(context);
        if (content == null || content.isBlank()) return null;
        String body = directive + "\n" + content;
        if (tag != null) {
            return tag.render(body);
        }
        return body;
    }

    @Override
    public BlockTag blockTag() {
        if (tag != null) return tag;
        return delegate.blockTag();
    }

    public CognitionPromptRenderer delegate() {
        return delegate;
    }

    /** The preface given to a section whose class has this simple name. */
    static String directiveFor(String sectionSimpleName) {
        return DIRECTIVES.getOrDefault(sectionSimpleName, DEFAULT_DIRECTIVE);
    }

    /** The section class names that have a preface of their own. */
    static java.util.Set<String> knownSections() {
        return DIRECTIVES.keySet();
    }

    public static CognitionPromptRenderer wrap(CognitionPromptRenderer section) {
        var target = section;
        while (target instanceof DirectiveSection ds) {
            target = ds.delegate();
        }
        if (target instanceof EntityRenderingSection ers) {
            target = ers.delegate();
        }
        if (target instanceof io.casehub.neocortex.cognition.character.EmergentLintGate.LintedSection ls) {
            target = ls.delegate();
        }
        var name = target.getClass().getSimpleName();
        var directive = directiveFor(name);
        var tag = section.blockTag() != null
                  ? section.blockTag()
                  : TAGS.get(name);
        return new DirectiveSection(section, directive, tag);
    }
}
