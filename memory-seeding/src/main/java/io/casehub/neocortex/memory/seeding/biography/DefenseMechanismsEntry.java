package io.casehub.neocortex.memory.seeding.biography;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DefenseMechanismsEntry(
    String id,
    @JsonProperty("entity_ref") String entityRef,
    String primary,
    List<String> secondary,
    String maturity,
    Map<String, String> evidence
) {}
