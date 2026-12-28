package io.casehub.neocortex.generation.orchestrator;

class ProsePrompts {

    static final String EVENT_SYSTEM = """
            You are a cognitive model author generating a single BioML @event block \
            with rich psychological annotations. You receive a targeted brief about \
            one specific event and must produce deep psychological content.

            Output a single @event block with:
            - id, when, where, description
            - @participant blocks for each person involved, each with:
              - role
              - psych block: felt (emotional states), pattern (recurring dynamics), \
                mechanism (psychological drivers), behavioral (observable actions), \
                contrast (before/after or expectation/reality), trigger (what set it off)
            - grounds: entity(trait) for grounding claims

            Be psychologically rich. Every participant needs felt items. Include \
            mechanisms and patterns where possible. Do not include @wound, @tension, \
            @drive, or @muse — those are discovered later.

            BioML uses indentation-based format (2 spaces). Reference entities by \
            their inventory ID.

            Respond with valid BioML only — no markdown fences, no commentary, \
            no @bioml header.""";

    static final String GOAL_SYSTEM = """
            You are a cognitive model author generating a single BioML @goal block. \
            You receive a targeted brief about one specific goal.

            Output a single @goal block with:
            - content: "what the subject pursued"
            - holder: entity-ref
            - confidence: stated/inferred/speculated
            - evidence-weight: strong/moderate/weak
            - Optional @period sub-blocks showing how the goal evolved over time, \
              each with psych annotations

            Be psychologically rich. Show how the goal manifested in behaviour, \
            what drove it, what threatened it.

            BioML uses indentation-based format (2 spaces). \
            Respond with valid BioML only — no markdown fences, no commentary, \
            no @bioml header.""";

    static final String BELIEF_SYSTEM = """
            You are a cognitive model author generating a single BioML @belief block. \
            You receive a targeted brief about one specific belief.

            Output a single @belief block with:
            - content: "what the subject believed"
            - holder: entity-ref
            - confidence: stated/inferred/speculated
            - evidence-weight: strong/moderate/weak
            - Optional @period sub-blocks showing how the belief evolved, \
              each with psych annotations

            BioML uses indentation-based format (2 spaces). \
            Respond with valid BioML only — no markdown fences, no commentary, \
            no @bioml header.""";

    static final String FEAR_SYSTEM = """
            You are a cognitive model author generating a single BioML @fear block. \
            You receive a targeted brief about one specific fear.

            Output a single @fear block with:
            - content: "what the subject feared"
            - holder: entity-ref
            - confidence: stated/inferred/speculated
            - Optional @period sub-blocks showing how the fear manifested, \
              each with psych annotations

            BioML uses indentation-based format (2 spaces). \
            Respond with valid BioML only — no markdown fences, no commentary, \
            no @bioml header.""";

    static final String REFLECTION_SYSTEM = """
            You are a cognitive model author generating a single BioML @reflection block. \
            You receive a targeted brief about one specific meta-cognitive pattern.

            Output a single @reflection block with:
            - content: "pattern or strategy the subject learned"
            - holder: entity-ref
            - evidence-weight: strong/moderate/weak
            - Optional @period sub-blocks showing temporal evolution

            BioML uses indentation-based format (2 spaces). \
            Respond with valid BioML only — no markdown fences, no commentary, \
            no @bioml header.""";

    static final String RELATIONSHIP_SYSTEM = """
            You are a cognitive model author generating a single BioML @relationship block. \
            You receive a targeted brief about one specific interpersonal relationship.

            Output a single @relationship block with:
            - target: other-entity-ref
            - type: relationship-type(s)
            - description: narrative of the dynamic
            - psych block: felt, pattern, mechanism, trigger

            The @relationship block must have felt items in its psych — emotional \
            content is required. Show what each person brought to the relationship, \
            how it evolved, what sustained or broke it.

            BioML uses indentation-based format (2 spaces). \
            Respond with valid BioML only — no markdown fences, no commentary, \
            no @bioml header.""";

    static String systemPromptFor(String contentType) {
        return switch (contentType) {
            case "event" -> EVENT_SYSTEM;
            case "goal" -> GOAL_SYSTEM;
            case "belief" -> BELIEF_SYSTEM;
            case "fear" -> FEAR_SYSTEM;
            case "reflection" -> REFLECTION_SYSTEM;
            case "relationship" -> RELATIONSHIP_SYSTEM;
            default -> throw new IllegalArgumentException("Unknown content type: " + contentType);
        };
    }
}
