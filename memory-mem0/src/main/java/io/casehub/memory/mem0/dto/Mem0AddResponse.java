package io.casehub.memory.mem0.dto;

import io.casehub.memory.*;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record Mem0AddResponse(
    @JsonProperty("results") List<Mem0MemoryResult> results
) {}
