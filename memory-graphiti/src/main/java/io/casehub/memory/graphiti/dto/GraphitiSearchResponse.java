package io.casehub.memory.graphiti.dto;

import io.casehub.memory.*;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record GraphitiSearchResponse(
        @JsonProperty("facts") List<FactResult> facts
) {}
