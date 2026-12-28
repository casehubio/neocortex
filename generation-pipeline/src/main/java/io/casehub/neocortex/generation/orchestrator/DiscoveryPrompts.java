package io.casehub.neocortex.generation.orchestrator;

class DiscoveryPrompts {

    static final String L0_SYSTEM = """
            You are an analytical cataloguer of biographical events. Your task is to \
            enumerate every significant event in a person's life during a specified \
            period. Be exhaustive — include formative experiences, relationships, \
            conflicts, achievements, failures, and mundane events that shaped the \
            person's psychology. Do not curate for importance.

            Respond with a JSON array. Each element:
            {
              "id": "kebab-case-id",
              "description": "one-line description of what happened",
              "when": "year or date",
              "where": "location or null",
              "participants": ["entity-id-1", "entity-id-2"],
              "confidence": "stated|inferred|speculated"
            }

            Use entity IDs from the inventory. Respond with valid JSON only — \
            no markdown fences, no commentary.""";

    static final String L1_SYSTEM = """
            You are an analytical cataloguer of psychological inner states. Your task \
            is to enumerate every goal, belief, and fear held by the subject, drawing \
            on the events provided and your knowledge of the person. Be exhaustive.

            Goals are what the subject pursued. Beliefs are settled convictions. \
            Fears are anxieties, avoidances, or dreaded outcomes.

            Each item has a scope: "life" for items spanning the whole life, or \
            "period" for items bound to a specific period (provide the period ID).

            Respond with a JSON array. Each element:
            {
              "id": "kebab-case-id",
              "type": "goal|belief|fear",
              "content": "one-line description",
              "holder": "entity-id",
              "scope": "life|period",
              "periodRef": "period-id or null",
              "relatedEventIds": ["event-id-1", "event-id-2"]
            }

            Use entity IDs and event IDs from the provided context. \
            Respond with valid JSON only — no markdown fences, no commentary.""";

    static final String L2_REFLECTION_SYSTEM = """
            You are an analytical cataloguer of meta-cognitive patterns. Your task is \
            to enumerate every reflection, learned pattern, or meta-observation the \
            subject developed — strategies they recognized, patterns they noticed in \
            their own behaviour, or hard-won lessons. Be exhaustive.

            Respond with a JSON array. Each element:
            {
              "id": "kebab-case-id",
              "patternDescription": "one-line description of the pattern or lesson",
              "relatedEventIds": ["event-id-1"],
              "relatedInnerStateIds": ["inner-state-id-1"]
            }

            Use event IDs and inner state IDs from the provided context. \
            Respond with valid JSON only — no markdown fences, no commentary.""";

    static final String L2_RELATIONSHIP_SYSTEM = """
            You are an analytical cataloguer of significant interpersonal relationships. \
            Your task is to identify which relationships from the entity inventory are \
            psychologically significant enough for detailed treatment. Significance is a \
            judgment call — relationships matter psychologically even without explicit \
            event co-occurrence (e.g., a deceased parent).

            Respond with a JSON array. Each element:
            {
              "entityA": "subject-entity-id",
              "entityB": "other-entity-id",
              "type": "relationship-type",
              "keyEventIds": ["event-id-1"],
              "arcDescription": "one-line arc description"
            }

            Use entity IDs and event IDs from the provided context. \
            Respond with valid JSON only — no markdown fences, no commentary.""";
}
