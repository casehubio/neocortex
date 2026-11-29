package io.casehub.neocortex.cognition.regulation;

// Personality-predicted strategy with confidence score. The personality terms are design choices; Petter et al.
// (2025) model strategy choice by intensity, not by personality.
public record RegulationPrediction(
    EmotionRegulationStrategy strategy,
    double confidence,
    double predictedEffectiveness
) {}
