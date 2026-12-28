package io.casehub.neocortex.generation.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.SituationBrief;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class EventBriefAssembler {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static SituationBrief assemble(EventSkeleton skeleton,
                                          String inventoryJson,
                                          List<EventSkeleton> otherEvents,
                                          List<Passage> passages) {
        JsonNode inventory = parseInventory(inventoryJson);
        String subjectId = inventory.path("subject").asText();
        String subjectName = lookupEntityName(inventory, subjectId);

        List<SituationBrief.ParticipantBrief> participants = new ArrayList<>();
        List<String> entityNames = new ArrayList<>();
        List<String> aliases = new ArrayList<>();

        for (String ref : skeleton.participantRefs()) {
            String name = lookupEntityName(inventory, ref);
            entityNames.add(name);
            aliases.addAll(lookupAliases(inventory, ref));
            String relationship = lookupRelationship(inventory, ref, subjectId);
            String priorContext = buildPriorContext(ref, otherEvents, skeleton.id());
            participants.add(new SituationBrief.ParticipantBrief(
                    name, "participant", relationship, priorContext));
        }

        List<Passage> relevantPassages = PassageRouter.forItem(passages, entityNames, aliases);
        String contextNarrative = relevantPassages.stream()
                .map(Passage::text)
                .collect(Collectors.joining("\n\n"));

        List<String> relatedEntityNames = skeleton.participantRefs().stream()
                .filter(ref -> !ref.equals(subjectId))
                .map(ref -> lookupEntityName(inventory, ref))
                .toList();

        return new SituationBrief(subjectName, skeleton.id(), skeleton.description(),
                skeleton.when(), skeleton.where(), participants,
                relatedEntityNames,
                contextNarrative.isBlank() ? null : contextNarrative);
    }

    private static JsonNode parseInventory(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse inventory", e);
        }
    }

    private static String lookupEntityName(JsonNode inventory, String id) {
        for (JsonNode entity : inventory.path("entities")) {
            if (id.equals(entity.path("id").asText())) {
                return entity.path("name").asText();
            }
        }
        return id;
    }

    private static List<String> lookupAliases(JsonNode inventory, String id) {
        List<String> result = new ArrayList<>();
        for (JsonNode entity : inventory.path("entities")) {
            if (id.equals(entity.path("id").asText())) {
                for (JsonNode alias : entity.path("aliases")) {
                    result.add(alias.asText());
                }
                break;
            }
        }
        return result;
    }

    private static String lookupRelationship(JsonNode inventory, String entityId, String subjectId) {
        for (JsonNode entity : inventory.path("entities")) {
            if (entityId.equals(entity.path("id").asText())) {
                for (JsonNode rel : entity.path("relationships")) {
                    if (subjectId.equals(rel.path("target").asText())) {
                        return rel.path("type").asText();
                    }
                }
                break;
            }
        }
        return null;
    }

    private static String buildPriorContext(String participantRef,
                                            List<EventSkeleton> otherEvents,
                                            String currentEventId) {
        List<String> priorRefs = otherEvents.stream()
                .filter(e -> !e.id().equals(currentEventId))
                .filter(e -> e.participantRefs().contains(participantRef))
                .map(e -> e.id() + ": " + e.description())
                .toList();
        return priorRefs.isEmpty() ? null : "Prior events: " + String.join("; ", priorRefs);
    }
}
