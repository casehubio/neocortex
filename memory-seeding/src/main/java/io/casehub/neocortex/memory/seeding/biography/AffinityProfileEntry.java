package io.casehub.neocortex.memory.seeding.biography;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AffinityProfileEntry(
    String id,
    @JsonProperty("entity_ref") String entityRef,
    Map<String, Double> affinities,
    @JsonProperty("reward_sensitivity") Double rewardSensitivity,
    @JsonProperty("reward_dependence") Double rewardDependence,
    @JsonProperty("reward_persistence") Double rewardPersistence,
    Map<String, String> evidence
) {}
