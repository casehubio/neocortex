package io.casehub.neocortex.memory.seeding.biography;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DecisionMakingEntry(
    String id,
    @JsonProperty("entity_ref") String entityRef,
    @JsonProperty("risk_gains") Double riskGains,
    @JsonProperty("risk_losses") Double riskLosses,
    @JsonProperty("loss_aversion") Double lossAversion,
    @JsonProperty("temporal_discount_rate") Double temporalDiscountRate,
    @JsonProperty("domain_rates") Map<String, Double> domainRates,
    Map<String, String> evidence
) {}
