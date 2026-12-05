package io.casehub.neocortex.memory.seeding.biography;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MoralFoundationsEntry(
    String id,
    @JsonProperty("entity_ref") String entityRef,
    @JsonProperty("moral_care") Double moralCare,
    @JsonProperty("moral_fairness") Double moralFairness,
    @JsonProperty("moral_loyalty") Double moralLoyalty,
    @JsonProperty("moral_authority") Double moralAuthority,
    @JsonProperty("moral_sanctity") Double moralSanctity,
    @JsonProperty("moral_liberty") Double moralLiberty,
    Map<String, String> evidence
) {}
