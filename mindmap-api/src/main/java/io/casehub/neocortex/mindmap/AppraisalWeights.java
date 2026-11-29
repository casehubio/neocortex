/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.mindmap;

/**
 * Personality-derived appraisal weights ({@code CognitiveDerivationEngine.deriveAppraisalWeights}); 1.0 is
 * neutral for every component.
 *
 * <p>{@code negativeReactivity} and {@code positiveReactivity} are gains on how strongly an appraised event
 * becomes felt emotion: negative-valence emotions by the first, positive-valence emotions by the second.
 * They act downstream of the appraisal (the appraisal resolves the situation into stimulus-evaluation
 * numbers, the gain scales the felt response), so they work with any appraisal strategy.
 *
 * @param negativeReactivity gain on negative-valence emotion intensity; 1.0 neutral
 * @param positiveReactivity gain on positive-valence emotion intensity; 1.0 neutral
 */
public record AppraisalWeights(
        double urgencyWeight,
        double relationshipWeight,
        double fearOnsetThreshold,
        double selfStandardsStrictness,
        double otherStandardsStrictness,
        double negativeReactivity,
        double positiveReactivity
) {
    public static final AppraisalWeights NEUTRAL =
            new AppraisalWeights(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0);

    /** As the canonical constructor with neutral reactivity (1.0, 1.0). */
    public AppraisalWeights(double urgencyWeight, double relationshipWeight, double fearOnsetThreshold,
                            double selfStandardsStrictness, double otherStandardsStrictness) {
        this(urgencyWeight, relationshipWeight, fearOnsetThreshold, selfStandardsStrictness,
             otherStandardsStrictness, 1.0, 1.0);
    }

    public AppraisalWeights {
        if (urgencyWeight <= 0.0) {throw new IllegalArgumentException("urgencyWeight must be positive");}
        if (relationshipWeight <= 0.0) {throw new IllegalArgumentException("relationshipWeight must be positive");}
        if (fearOnsetThreshold <= 0.0) {throw new IllegalArgumentException("fearOnsetThreshold must be positive");}
        if (selfStandardsStrictness < 0.5 || selfStandardsStrictness > 2.0) {
            throw new IllegalArgumentException("selfStandardsStrictness must be in [0.5, 2.0]");
        }
        if (otherStandardsStrictness < 0.5 || otherStandardsStrictness > 2.0) {
            throw new IllegalArgumentException("otherStandardsStrictness must be in [0.5, 2.0]");
        }
        if (!(negativeReactivity > 0.0) || !Double.isFinite(negativeReactivity)) {
            throw new IllegalArgumentException("negativeReactivity must be positive and finite");
        }
        if (!(positiveReactivity > 0.0) || !Double.isFinite(positiveReactivity)) {
            throw new IllegalArgumentException("positiveReactivity must be positive and finite");
        }
    }
}
