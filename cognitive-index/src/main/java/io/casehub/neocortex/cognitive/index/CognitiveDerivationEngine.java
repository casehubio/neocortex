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
package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.ChannelModulationConfig;
import io.casehub.neocortex.cognitive.CognitiveCapacityConfig;
import io.casehub.neocortex.cognitive.CognitiveResourcePoolConfig;
import io.casehub.neocortex.cognitive.ExtremeInteractionConfig;
import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.RecurringThoughtConfig;
import io.casehub.neocortex.cognitive.SearchBudgetConfig;
import io.casehub.neocortex.cognitive.SearchFatigueEffects;
import io.casehub.neocortex.cognitive.observability.DerivationObserver;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.RetrievalMode;
import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.memory.personality.PersonalityWeights;
import io.casehub.neocortex.mindmap.AppraisalWeights;
import io.casehub.neocortex.mindmap.CuriosityConfig;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Derives {@link CognitiveDefaults} from a {@link DescriptorView}. Disposition axes are first
 * canonicalised through {@link DispositionVocabulary} (unknown terms are logged and treated as
 * neutral); every axis map is centred so the midpoint term yields the documented default.
 * Directions are asserted by {@code DerivationDirectionTest}; vocabulary coverage by
 * {@code DispositionVocabularyContractTest}.
 */
public final class CognitiveDerivationEngine {

    private static final Map<String, Map<String, Double>> FUNCTION_WEIGHTS = Map.of(
        "ni", Map.of("reflection", 1.5, "experience", 0.8),
        "te", Map.of("experience", 1.3, "reflection", 1.0),
        "fi", Map.of("reflection", 1.2, "relationship", 1.1),
        "fe", Map.of("relationship", 1.4, "engagement", 1.3),
        "se", Map.of("experience", 1.5, "mood", 0.7),
        "si", Map.of("experience", 1.2, "reflection", 0.9),
        "ne", Map.of("reflection", 1.3, "experience", 1.1),
        "ti", Map.of("reflection", 1.4, "experience", 0.9)
    );

    // All axis maps are keyed on canonical eidos terms (see DispositionVocabulary); every input is
    // canonicalised first. Ordered axes are centred so the midpoint term contributes nothing.

    // PAD baseline from axes. Design heuristic, loosely after Mehrabian (1996) PAD temperament
    // (extraversion -> +P +A +D; sense of control -> +D). Magnitudes are not empirical.
    private static final Map<String, Double> RISK_PLEASURE = Map.of(
        "conservative", -0.1,
        "measured", 0.0,
        "bold", 0.1
    );

    private static final Map<String, Double> SOCIAL_AROUSAL = Map.of(
        "independent", -0.1,
        "collaborative", 0.1,
        "facilitative", 0.05
    );

    private static final Map<String, Double> AUTONOMY_DOMINANCE = Map.of(
        "directed", -0.2,
        "semi-autonomous", 0.0,
        "autonomous", 0.2
    );
    // Curiosity category weights from axes: design heuristic.
    private static final Map<String, Double> AUTONOMY_STRUCTURAL = Map.of(
        "directed", 0.8,
        "semi-autonomous", 1.0,
        "autonomous", 1.2
    );

    private static final Map<String, Double> RULE_QUALITY = Map.of(
        "flexible", 0.8,
        "principled", 1.0,
        "strict", 1.2
    );

    private static final Map<String, Double> SOCIAL_CENTRALITY = Map.of(
        "independent", 0.8,
        "collaborative", 1.2,
        "facilitative", 1.2
    );

    private static final Map<String, String> GOAL_SUBGRAPH_MAPPING = Map.of(
        "career", "PROJECT",
        "professional", "PROJECT",
        "work", "PROJECT",
        "family", "PERSON",
        "personal", "PERSON",
        "relationship", "PERSON",
        "research", "RESEARCH_AREA",
        "academic", "RESEARCH_AREA",
        "business", "ORGANISATION"
    );

    private static final Map<String, Double> RULE_MIN_SIMILARITY = Map.of(
        "flexible", 0.35,
        "principled", 0.5,
        "strict", 0.65
    );

    // Design heuristic: bolder agents keep older, less certain cases in play.
    private static final Map<String, Integer> RISK_DECAY_DAYS = Map.of(
        "conservative", 60,
        "measured", 90,
        "bold", 120
    );
    // PROVENANCE(deriveHabituationConfig.habituationRate.riskAppetite): contested — the risk axis sets the base
    //   habituation rate: a bolder agent habituates faster (conservative 0.1, measured 0.2, bold 0.3).
    //   For: LaRowe, Patrick, Curtin & Kline (2006). Biol. Psychol. 72(3), 257–264; 10.1016/j.biopsycho.2005.11.008;
    //     PMID 16406215 — abstract seen: "Higher EPQ Extraversion and higher SSS scores were associated with faster,
    //     more rapid startle habituation"; lower Constraint likewise, "within the initial study sample" only.
    //   Against: Neary & Zuckerman (1976). Psychophysiology 13(3), 205–211; 10.1111/j.1469-8986.1976.tb00098.x —
    //     abstract seen: high sensation seekers "not differing in habituation on subsequent trials".
    //     Ridgeway & Hare (1981). Psychophysiology 18(6), 613–618; 10.1111/j.1469-8986.1981.tb01833.x — abstract
    //     seen: "no significant differences between groups ... in the rate at which these responses habituated"
    //     (n = 16, 15).
    //     Blanch, Balada & Aluja (2014). Int. J. Psychophysiol. 91(3), 232–239; 10.1016/j.ijpsycho.2014.01.001;
    //     PMID 24412342 — abstract seen: "Extraversion and Sensation Seeking did not relate with habituation in ASR".
    //     Jiang, Mei, Yi & Zheng (2019). Neuropsychologia 129, 133–140; 10.1016/j.neuropsychologia.2019.03.011;
    //     PMID 30922831 — abstract seen, reversed on the novelty P3: it "decreased from the first to the second half
    //     for LSS but not for HSS" (n = 20 + 20).
    //   No full text was read for any of the five (docs/research/2026-12-13-decision-literature.md Q1 and Q2e;
    //   docs/research/2026-12-12-citation-audit-2.md §16). Before the removal this map cited Zuckerman 1994: the
    //   book's record is confirmed, the claim "habituates faster" remains unsupported (citation audit 2, §3).
    //   Open question: these sources measure physiological habituation; whether that is the right human measure for
    //   this model variable is not yet settled. Resolution: habituation experiment (provenance process step 1–4).
    //   Magnitudes (0.1 / 0.2 / 0.3): unsourced — no effect size is visible in any abstract seen (metadata and
    //   abstract search only, 2026-12-13); not yet searched with a browser (2026-12-13).
    //   History: removed on 2026-12-12 (B9, flat 0.2 for every risk position) and restored on 2026-12-13: a contested
    //   term stays until it is shown wrong, and a neutral value is also a claim (CLAUDE.md, Provenance).
    private static final Map<String, Double>  RISK_HABITUATION_RATE = Map.of(
            "conservative", 0.1,
            "measured", 0.2,
            "bold", 0.3);
    // Novelty threshold by risk axis — design choice. High sensation seekers give a larger initial orienting response to
    // novel stimuli (Neary & Zuckerman 1976, abstract), which does not by itself determine a novelty threshold.
    private static final Map<String, Double>  RISK_NOVELTY_THRESHOLD = Map.of(
            "conservative", 0.2,
            "measured", 0.3,
            "bold", 0.4);
    // Design heuristic.
    private static final Map<String, Double>  RULE_REPETITION_TOLERANCE = Map.of(
            "flexible", 3.0,
            "principled", 5.0,
            "strict", 7.0);
    private static final Map<String, Double>  AUTONOMY_REPETITION_TOLERANCE = Map.of(
            "directed", 1.0,
            "semi-autonomous", 0.0,
            "autonomous", -1.0);


    private static final Map<String, RetrievalMode> RULE_RETRIEVAL_MODE = Map.of(
        "flexible", RetrievalMode.SEMANTIC_ONLY,
        "principled", RetrievalMode.HYBRID,
        "strict", RetrievalMode.FEATURE_ONLY
    );

    // Trust propensity is an Agreeableness facet (Costa & McCrae 1992); magnitudes heuristic.
    private static final Map<String, Double> SOCIAL_TRUST_RATE = Map.of(
        "independent", 0.3,
        "collaborative", 0.7,
        "facilitative", 0.7
    );

    private static final Map<String, ConflictInterpretation> CONFLICT_INTERPRETATION = Map.of(
        "collaborating", ConflictInterpretation.REPAIR,
        "competing", ConflictInterpretation.INFORMATION,
        "compromising", ConflictInterpretation.NEUTRAL,
        "avoiding", ConflictInterpretation.DISENGAGE,
        // Accommodating: unassertive and cooperative, yields to preserve the relationship (Thomas 1992).
        "accommodating", ConflictInterpretation.REPAIR
    );
    // Regulation tendencies from axes. Centred on the midpoint (compromising, semi-autonomous, principled,
    // measured; social orientation unset). Directions follow Gross & John (2003): reappraisal goes with
    // flexibility and engagement, suppression with low expressivity and avoidance; attentional redirection
    // goes with avoidance; social regulation with affiliation (Rime 2009). All magnitudes are design heuristics.
    private static final Map<String, Double> REAPPRAISAL_CONFLICT = Map.of(
            "collaborating", 0.10, "compromising", 0.0, "accommodating", -0.05, "avoiding", -0.15, "competing", -0.05);
    private static final Map<String, Double> REAPPRAISAL_AUTONOMY = Map.of(
            "autonomous", 0.10, "semi-autonomous", 0.0, "directed", -0.10);
    private static final Map<String, Double> REAPPRAISAL_RULES    = Map.of(
            "flexible", 0.10, "principled", 0.0, "strict", -0.10);
    private static final Map<String, Double> REAPPRAISAL_RISK     = Map.of(
            "bold", 0.05, "measured", 0.0, "conservative", -0.05);
    private static final Map<String, Double> REAPPRAISAL_SOCIAL   = Map.of(
            "collaborative", 0.05, "facilitative", 0.05, "independent", -0.05);

    private static final Map<String, Double> SUPPRESSION_CONFLICT = Map.of(
            "avoiding", 0.10, "accommodating", 0.10, "compromising", 0.0, "collaborating", -0.05, "competing", -0.05);
    private static final Map<String, Double> SUPPRESSION_SOCIAL   = Map.of(
            "independent", 0.05, "collaborative", -0.05, "facilitative", 0.0);
    private static final Map<String, Double> SUPPRESSION_RISK     = Map.of(
            "conservative", 0.10, "measured", 0.0, "bold", -0.10);
    private static final Map<String, Double> SUPPRESSION_AUTONOMY = Map.of(
            "directed", 0.05, "semi-autonomous", 0.0, "autonomous", -0.05);
    private static final Map<String, Double> SUPPRESSION_RULES    = Map.of(
            "strict", 0.05, "principled", 0.0, "flexible", -0.05);

    private static final Map<String, Double> REDIRECT_CONFLICT = Map.of(
            "avoiding", 0.15, "accommodating", 0.05, "compromising", 0.0, "collaborating", -0.05, "competing", -0.10);
    private static final Map<String, Double> REDIRECT_RISK     = Map.of(
            "conservative", 0.10, "measured", 0.0, "bold", -0.10);
    private static final Map<String, Double> REDIRECT_AUTONOMY = Map.of(
            "directed", 0.05, "semi-autonomous", 0.0, "autonomous", -0.05);
    private static final Map<String, Double> REDIRECT_SOCIAL   = Map.of(
            "independent", 0.05, "collaborative", 0.0, "facilitative", 0.0);
    private static final Map<String, Double> REDIRECT_RULES    = Map.of(
            "strict", 0.0, "principled", 0.0, "flexible", -0.05);
    private static final Map<String, Double> SOCIAL_REG_SOCIAL = Map.of(
            "collaborative", 0.10, "facilitative", 0.10, "independent", -0.10);
    private static final Map<String, Double> SOCIAL_REG_CONFLICT = Map.of(
            "accommodating", 0.10, "collaborating", 0.05, "compromising", 0.0, "avoiding", -0.10, "competing", -0.05);
    private static final Map<String, Double> SOCIAL_REG_AUTONOMY = Map.of(
            "directed", 0.05, "semi-autonomous", 0.0, "autonomous", -0.05);

    private static DispositionAxes canon(DispositionAxes axes) {
        return DispositionVocabulary.canonicalise(axes);
    }


    private CognitiveDerivationEngine() {}


    static final class Ctx {
        static final  Ctx                                                 NOOP         = new Ctx("", "", DerivationObserver.NOOP);
        final         String                                              agentId;
        final         String                                              eventRef;
        final         DerivationObserver                                  observer;
        private final boolean                                             active;
        private       String                                              currentMethod;
        private final java.util.LinkedHashMap<String, Double>             baseValues   = new java.util.LinkedHashMap<>();
        private final java.util.ArrayList<DerivationObserver.FacetEffect> facetEffects = new java.util.ArrayList<>();
        private final java.util.LinkedHashMap<String, Double>             finalValues  = new java.util.LinkedHashMap<>();

        Ctx(String agentId, String eventRef, DerivationObserver observer) {
            this.agentId  = agentId;
            this.eventRef = eventRef;
            this.observer = observer;
            this.active   = observer != DerivationObserver.NOOP;
        }

        void stageStart(String method) {
            if (!active) {return;}
            currentMethod = method;
            baseValues.clear();
            facetEffects.clear();
            finalValues.clear();
        }

        void base(String field, double value) {if (active) {baseValues.put(field, value);}}

        void mod(String facet, double facetScore, String field, double before, double after) {
            if (active && before != after) {
                facetEffects.add(new DerivationObserver.FacetEffect(facet, facetScore, field, before, after));
            }
        }

        void output(String field, double value) {if (active) {finalValues.put(field, value);}}

        void stageEnd() {
            if (!active) {return;}
            observer.onStageComputation(agentId, eventRef,
                                        new DerivationObserver.StageComputation(currentMethod,
                                                                                java.util.Map.copyOf(baseValues),
                                                                                java.util.List.copyOf(facetEffects),
                                                                                java.util.Map.copyOf(finalValues)));
        }

        void flow(String sourceMethod, String sourceField, String targetMethod, String targetField, double value) {
            if (!active) {return;}
            observer.onDataFlow(agentId, eventRef,
                                new DerivationObserver.DataFlow(sourceMethod, sourceField, targetMethod, targetField, value));
        }
    }

    public static CognitiveDefaults derive(DescriptorView descriptor) {
        return derive(descriptor, DerivationObserver.NOOP);
    }

    public static CognitiveDefaults derive(DescriptorView descriptor, DerivationObserver observer) {
        return derive(descriptor, "init", observer);
    }

    public static CognitiveDefaults derive(DescriptorView descriptor, String eventRef, DerivationObserver observer) {
        var ctx    = new Ctx(descriptor.agentId(), eventRef, observer);
        var facets = descriptor.personalityFacets();
        var axes   = canon(descriptor.disposition());

        observer.onPipelineStart(descriptor.agentId(), eventRef, new DerivationObserver.PipelineInput(
                descriptor.disposition() != null ? descriptor.disposition().toString() : null,
                descriptor.dispositionProfile().stream().map(t -> t.term() + "=" + t.weight()).toList(),
                facets.stream().map(f -> f.facet() + "=" + f.score()).toList(),
                descriptor.goals()));

        PersonalityWeights      personality     = derivePersonality(descriptor.dispositionProfile());
        MoodBaseline            mood            = deriveMoodBaseline(axes, facets, ctx);
        CuriosityConfig         curiosity       = deriveCuriosity(axes, descriptor.goals(), facets, ctx);
        TemporalFocusConfig     temporalFocus   = deriveTemporalFocus(descriptor.goals());
        CbrStrategyDefaults     cbrStrategy     = deriveCbrStrategy(axes, facets, ctx);
        SocialCognitionDefaults socialCognition = deriveSocialCognition(axes, facets, ctx);
        GraphStructureDefaults  graphStructure  = deriveGraphStructure(descriptor.dispositionProfile(), facets, ctx);
        ExtractionBiasDefaults  extractionBias  = deriveExtractionBias(descriptor.dispositionProfile(), facets, ctx);
        AppraisalWeights        appraisal       = deriveAppraisalWeights(descriptor.dispositionProfile(), axes, facets, ctx);
        HabituationConfig       habituation     = deriveHabituationConfig(axes, descriptor.goals(), facets, ctx);
        RegulationDefaults      regulation      = deriveRegulationDefaults(axes, facets, ctx);
        CopingDefaults          coping          = deriveCopingDefaults(axes, facets, ctx);
        HabitDefaults           habitDefaults   = deriveHabitDefaults(axes, facets, ctx);
        RewardProfile           rewardProfile   = deriveRewardProfile(axes, facets, ctx);

        if (graphStructure != null) {
            ctx.flow("deriveGraphStructure", "connectiveBias", "deriveSearchBudgetDefaults", "connectiveBias", graphStructure.connectiveBias());
        }
        SearchBudgetConfig          searchBudget     = deriveSearchBudgetDefaults(facets, axes, graphStructure != null ? graphStructure.connectiveBias() : 0.5, ctx);
        CognitiveResourcePoolConfig poolConfig       = derivePoolConfig(facets, axes, ctx);
        RecurringThoughtConfig      recurringThought = deriveRecurringThoughtConfig(facets, axes, ctx);
        CognitiveCapacityConfig     capacity         = deriveCapacity(descriptor.dispositionProfile(), facets, ctx);
        double                      personalityDom   = derivePersonalityDominance(descriptor.formationPadSummary());
        ExpressionStyleDefaults     expressionStyles = deriveExpressionStyles(facets, ctx);
        PersonalityProfile          personalityProf  = new PersonalityProfile(personality, personalityDom, expressionStyles, null, facets);

        var emotionDefaults = new EmotionDefaults(mood, appraisal, regulation, coping);
        var resourceDefaults = new CognitiveResourceDefaults(capacity, poolConfig, searchBudget, recurringThought, habituation);
        var graphDefs = new GraphDefaults(null, Map.of(), null, null, graphStructure, extractionBias);
        double beliefResistance = deriveBeliefResistanceFactor(facets, ctx);
        var behavioralDefaults = new BehavioralDefaults(curiosity, temporalFocus, socialCognition, cbrStrategy, habitDefaults,
                // The derived affinity profile carries the derived reward profile and no seeded affinities: those are
                // seeded by the host. (Set to null on 2026-12-12, B7; restored on 2026-12-13.)
                rewardProfile != null ? new AffinityProfile(List.of(), rewardProfile) : null, beliefResistance);

        observer.onPipelineComplete(descriptor.agentId(), eventRef);

        return new CognitiveDefaults(descriptor.agentId(), null, personalityProf, descriptor,
                emotionDefaults, resourceDefaults, graphDefs, behavioralDefaults, null);
    }


    static CognitiveCapacityConfig deriveCapacity(List<WeightedTerm> profile) {
        return deriveCapacity(profile, List.of());
    }

    // Impulsivity lowers working memory span: design choice for the direction and size. The sources only show an
    // association: Kofler et al. (2024) report working-memory load causing inhibition errors in ADHD (the opposite
    // causal direction); Heydarloo, Issazadeghan & Soleymani (2024, Memory 33(2)) find lack of perseverance partly
    // mediates the link from working memory to prospective memory (cross-sectional).
// Tier 2: Anxiousness narrows associative reach — attentional narrowing via Negative Affectivity (McCrae & Costa 1989, Gore & Widiger 2013)
    static CognitiveCapacityConfig deriveCapacity(List<WeightedTerm> profile, List<PersonalityFacet> facets) {
        return deriveCapacity(profile, facets, Ctx.NOOP);
    }

    static CognitiveCapacityConfig deriveCapacity(List<WeightedTerm> profile, List<PersonalityFacet> facets, Ctx ctx) {
        if (profile == null || profile.isEmpty()) {return null;}
        ctx.stageStart("deriveCapacity");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveCapacity.relationalComplexity.functions): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCapacity.associativeReach.functions): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCapacity.workingMemorySpan.functions): unsourced — register entry in docs/research/provenance-register.yaml
        double tiWeight = 0.0, teWeight = 0.0, neWeight = 0.0, niWeight = 0.0, siWeight = 0.0;
        for (WeightedTerm term : profile) {
            String fn = term.term().toLowerCase();
            double w  = clamp01(term.weight()); // per-function strength in [0,1]
            switch (fn) {
                case "ti" -> tiWeight = w;
                case "te" -> teWeight = w;
                case "ne" -> neWeight = w;
                case "ni" -> niWeight = w;
                case "si" -> siWeight = w;
            }
        }
        double relational  = compressCapacity(0.5 * (tiWeight + teWeight));
        double associative = compressCapacity(0.5 * (neWeight + niWeight));
        double wmSpan      = compressCapacity(0.5 * (teWeight + siWeight));
        ctx.base("relationalComplexity", relational);
        ctx.base("associativeReach", associative);
        ctx.base("workingMemorySpan", wmSpan);
        if (facets != null && !facets.isEmpty()) {
            double im  = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double ax  = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
            double wm0 = wmSpan, ar0 = associative;
            wmSpan -= (im - 0.5) * 0.2;
            associative -= (ax - 0.5) * 0.2;
            // PROVENANCE(deriveCapacity.workingMemorySpan.impulsivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "workingMemorySpan", wm0, wmSpan);
            // PROVENANCE(deriveCapacity.associativeReach.anxiousness): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "associativeReach", ar0, associative);
            // Depressivity — n-back working-memory deficit in depression (Nikolin et al. 2021 meta-analysis; effect sizes not checked)
            double dp = facetScore(facets, PersonalityFacet.DEPRESSIVITY, 0.5);
            wm0 = wmSpan; wmSpan -= (dp - 0.5) * 0.1;
            // PROVENANCE(deriveCapacity.workingMemorySpan.depressivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.DEPRESSIVITY, dp, "workingMemorySpan", wm0, wmSpan);
            // Distractibility — Martinussen et al. 2005 meta-analysis (children with ADHD): spatial working-memory deficits
            // larger than verbal (spatial storage d = 0.85). Mapping ADHD to this facet, and the size, are design choices.
            double dt = facetScore(facets, PersonalityFacet.DISTRACTIBILITY, 0.5);
            wm0 = wmSpan; wmSpan -= (dt - 0.5) * 0.2;
            // PROVENANCE(deriveCapacity.workingMemorySpan.distractibility): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.DISTRACTIBILITY, dt, "workingMemorySpan", wm0, wmSpan);
            // Cognitive Perceptual Dysregulation — Siddi 2017 meta (67 studies)
            double cd = facetScore(facets, PersonalityFacet.COGNITIVE_PERCEPTUAL_DYSREGULATION, 0.5);
            wm0 = wmSpan; wmSpan -= (cd - 0.5) * 0.1;
            // PROVENANCE(deriveCapacity.workingMemorySpan.cognitivePerceptualDysregulation): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.COGNITIVE_PERCEPTUAL_DYSREGULATION, cd, "workingMemorySpan", wm0, wmSpan);
            // Perseveration — better set-shifting predicts more divergent thinking (Fischer et al. 2026, BMC Psychology
            // 14, doi:10.1186/s40359-026-04584-5; 344 adolescents); the size is a design choice.
            double pv = facetScore(facets, PersonalityFacet.PERSEVERATION, 0.5);
            ar0 = associative; associative -= (pv - 0.5) * 0.1;
            // PROVENANCE(deriveCapacity.associativeReach.perseveration): contested — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.PERSEVERATION, pv, "associativeReach", ar0, associative);
        }
        // Facet terms can push a strong profile past 1.0, which CognitiveCapacityConfig rejects.
        relational  = clamp01(relational);
        associative = clamp01(associative);
        wmSpan      = clamp01(wmSpan);
        ctx.output("relationalComplexity", relational);
        ctx.output("associativeReach", associative);
        ctx.output("workingMemorySpan", wmSpan);
        ctx.stageEnd();
        return new CognitiveCapacityConfig(relational, associative, wmSpan);
    }


    private static double compressCapacity(double raw) {
        return 0.55 + raw * 0.4;
    }


    static PersonalityWeights derivePersonality(List<WeightedTerm> profile) {
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(derivePersonality.domainWeights.functions): unsourced — register entry in docs/research/provenance-register.yaml
        if (profile == null || profile.isEmpty()) {
            return null;
        }

        // Collect all domains mentioned by any function in the profile
        var    allDomains  = new LinkedHashSet<String>();
        double totalWeight = 0.0;
        for (WeightedTerm term : profile) {
            Map<String, Double> functionMap = FUNCTION_WEIGHTS.get(term.term().toLowerCase());
            if (functionMap != null) {
                allDomains.addAll(functionMap.keySet());
                totalWeight += term.weight();
            }
        }
        if (totalWeight == 0.0) {return null;}

        // Weighted average per domain — absent function defaults to 1.0 (neutral)
        Map<MemoryDomain, Double> domainWeights = new HashMap<>();
        for (String domain : allDomains) {
            double weightedSum = 0.0;
            for (WeightedTerm term : profile) {
                Map<String, Double> functionMap = FUNCTION_WEIGHTS.get(term.term().toLowerCase());
                if (functionMap == null) {continue;}
                double domainValue = functionMap.getOrDefault(domain, 1.0);
                weightedSum += term.weight() * domainValue;
            }
            double result = weightedSum / totalWeight;
            if (result > 0.0) {
                domainWeights.put(new MemoryDomain(domain), result);
            }
        }

        return domainWeights.isEmpty() ? null : new PersonalityWeights(domainWeights);
    }

    static MoodBaseline deriveMoodBaseline(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveMoodBaseline(axes, facets, Ctx.NOOP);
    }

    static MoodBaseline deriveMoodBaseline(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveMoodBaseline");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveMoodBaseline.pleasure.riskAppetite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveMoodBaseline.arousal.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveMoodBaseline.dominance.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        double pleasure  = RISK_PLEASURE.getOrDefault(lower(axes.riskAppetite()), 0.0);
        double arousal   = SOCIAL_AROUSAL.getOrDefault(lower(axes.socialOrient()), 0.0);
        double dominance = AUTONOMY_DOMINANCE.getOrDefault(lower(axes.autonomy()), 0.0);
        ctx.base("pleasure", pleasure);
        ctx.base("arousal", arousal);
        ctx.base("dominance", dominance);
        if (facets != null && !facets.isEmpty()) {
            double rt = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
            double el = facetScore(facets, PersonalityFacet.EMOTIONAL_LABILITY, 0.5);
            double wd = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
            double p0 = pleasure;
            pleasure += (rt - 0.5) * 0.4;
            double a0 = arousal;
            arousal += (el - 0.5) * 0.4;
            double d0 = dominance;
            dominance -= (wd - 0.5) * 0.4;
            // PROVENANCE(deriveMoodBaseline.pleasure.riskTaking): contested — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RISK_TAKING, rt, "pleasure", p0, pleasure);
            // PROVENANCE(deriveMoodBaseline.arousal.emotionalLability): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.EMOTIONAL_LABILITY, el, "arousal", a0, arousal);
            // PROVENANCE(deriveMoodBaseline.dominance.withdrawal): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.WITHDRAWAL, wd, "dominance", d0, dominance);
            // Anhedonia — Meehl 1975; Germans & Kring 2000
            double an = facetScore(facets, PersonalityFacet.ANHEDONIA, 0.5);
            p0 = pleasure; pleasure -= (an - 0.5) * 0.4;
            // PROVENANCE(deriveMoodBaseline.pleasure.anhedonia): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANHEDONIA, an, "pleasure", p0, pleasure);
            a0 = arousal; arousal -= (an - 0.5) * 0.3;
            // PROVENANCE(deriveMoodBaseline.arousal.anhedonia): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANHEDONIA, an, "arousal", a0, arousal);
            // Depressivity — Mehrabian 1996; Seligman 1975
            double dp = facetScore(facets, PersonalityFacet.DEPRESSIVITY, 0.5);
            p0 = pleasure; pleasure -= (dp - 0.5) * 0.4;
            // PROVENANCE(deriveMoodBaseline.pleasure.depressivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.DEPRESSIVITY, dp, "pleasure", p0, pleasure);
            d0 = dominance; dominance -= (dp - 0.5) * 0.4;
            // PROVENANCE(deriveMoodBaseline.dominance.depressivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.DEPRESSIVITY, dp, "dominance", d0, dominance);
            // Separation Insecurity — Mikulincer & Shaver 2003
            double si = facetScore(facets, PersonalityFacet.SEPARATION_INSECURITY, 0.5);
            a0 = arousal; arousal += (si - 0.5) * 0.15;
            // PROVENANCE(deriveMoodBaseline.arousal.separationInsecurity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.SEPARATION_INSECURITY, si, "arousal", a0, arousal);
            // Attention Seeking — design choice. The one record found (King et al. 1988, abstract: histrionic traits went
            // with activity level, not heart rate, n=35 panic patients) does not support a felt-arousal term.
            double as = facetScore(facets, PersonalityFacet.ATTENTION_SEEKING, 0.5);
            a0 = arousal; arousal += (as - 0.5) * 0.1;
            // PROVENANCE(deriveMoodBaseline.arousal.attentionSeeking): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ATTENTION_SEEKING, as, "arousal", a0, arousal);
            // Anxiousness — Mehrabian (1996): trait anxiety = -P +A -D
            double ax = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
            p0 = pleasure; pleasure -= (ax - 0.5) * 0.3;
            // PROVENANCE(deriveMoodBaseline.pleasure.anxiousness): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "pleasure", p0, pleasure);
            a0 = arousal; arousal += (ax - 0.5) * 0.3;
            // PROVENANCE(deriveMoodBaseline.arousal.anxiousness): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "arousal", a0, arousal);
            d0 = dominance; dominance -= (ax - 0.5) * 0.3;
            // PROVENANCE(deriveMoodBaseline.dominance.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "dominance", d0, dominance);
        }
        pleasure  = Math.clamp(pleasure, -1.0, 1.0);
        arousal   = Math.clamp(arousal, -1.0, 1.0);
        dominance = Math.clamp(dominance, -1.0, 1.0);
        ctx.output("pleasure", pleasure);
        ctx.output("arousal", arousal);
        ctx.output("dominance", dominance);
        ctx.stageEnd();
        return new MoodBaseline(pleasure, arousal, dominance);
    }


    static CuriosityConfig deriveCuriosity(DispositionAxes axes, List<String> goals, List<PersonalityFacet> facets) {
        return deriveCuriosity(axes, goals, facets, Ctx.NOOP);
    }

    static CuriosityConfig deriveCuriosity(DispositionAxes axes, List<String> goals, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveCuriosity");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveCuriosity.STRUCTURAL.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCuriosity.QUALITY.ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCuriosity.CENTRALITY.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCuriosity.STRUCTURAL.anhedonia): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCuriosity.QUALITY.anhedonia): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCuriosity.CENTRALITY.anhedonia): unsourced — register entry in docs/research/provenance-register.yaml
        Map<String, Double> weights = new HashMap<>();
        weights.put("STRUCTURAL", AUTONOMY_STRUCTURAL.getOrDefault(lower(axes.autonomy()), 1.0));
        weights.put("QUALITY", RULE_QUALITY.getOrDefault(lower(axes.ruleFollowing()), 1.0));
        weights.put("CENTRALITY", SOCIAL_CENTRALITY.getOrDefault(lower(axes.socialOrient()), 1.0));
        if (goals != null) {
            for (String goal : goals) {
                if (goal != null && goal.toLowerCase().contains("strategic")) {
                    weights.merge("CENTRALITY", 0.2, Double::sum);
                    weights.merge("STRUCTURAL", 0.2, Double::sum);
                    break;
                }
            }
        }
        ctx.base("STRUCTURAL", weights.get("STRUCTURAL"));
        ctx.base("QUALITY", weights.get("QUALITY"));
        ctx.base("CENTRALITY", weights.get("CENTRALITY"));
        if (facets != null && !facets.isEmpty()) {
            double wd = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
            double im = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double rt = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
            double s0 = weights.get("STRUCTURAL"), q0 = weights.get("QUALITY"), c0 = weights.get("CENTRALITY");
            weights.merge("STRUCTURAL", -(wd - 0.5) * 0.2, Double::sum);
            weights.merge("QUALITY", -(im - 0.5) * 0.2, Double::sum);
            weights.merge("CENTRALITY", (rt - 0.5) * 0.2, Double::sum);
            // PROVENANCE(deriveCuriosity.STRUCTURAL.withdrawal): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.WITHDRAWAL, wd, "STRUCTURAL", s0, weights.get("STRUCTURAL"));
            // PROVENANCE(deriveCuriosity.QUALITY.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "QUALITY", q0, weights.get("QUALITY"));
            // PROVENANCE(deriveCuriosity.CENTRALITY.riskTaking): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RISK_TAKING, rt, "CENTRALITY", c0, weights.get("CENTRALITY"));
            // Anhedonia — Silvia 2006: reduced hedonic tone dampens curiosity uniformly
            double an = facetScore(facets, PersonalityFacet.ANHEDONIA, 0.5);
            double delta = -(an - 0.5) * 0.15;
            for (String key : List.of("STRUCTURAL", "QUALITY", "CENTRALITY")) {
                double before = weights.get(key);
                weights.merge(key, delta, Double::sum);
                ctx.mod(PersonalityFacet.ANHEDONIA, an, key, before, weights.get(key));
            }
        }
        ctx.output("STRUCTURAL", weights.get("STRUCTURAL"));
        ctx.output("QUALITY", weights.get("QUALITY"));
        ctx.output("CENTRALITY", weights.get("CENTRALITY"));
        ctx.stageEnd();
        return CuriosityConfig.defaults().withCategoryWeights(weights);
    }


    static TemporalFocusConfig deriveTemporalFocus(List<String> goals) {
        if (goals == null || goals.isEmpty()) {return null;}

        Map<String, Double> weights = new HashMap<>();
        for (String goal : goals) {
            if (goal == null) {continue;}
            String lowerGoal = goal.toLowerCase();
            for (var entry : GOAL_SUBGRAPH_MAPPING.entrySet()) {
                if (lowerGoal.contains(entry.getKey())) {
                    weights.merge(entry.getValue(), 0.3, Double::sum);
                }
            }
        }

        if (weights.isEmpty()) {return null;}

        weights.replaceAll((k, v) -> 1.0 + v);
        return TemporalFocusConfig.defaults().withSubgraphProximityWeights(weights);
    }

    static CbrStrategyDefaults deriveCbrStrategy(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveCbrStrategy(axes, facets, Ctx.NOOP);
    }

    static CbrStrategyDefaults deriveCbrStrategy(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveCbrStrategy");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveCbrStrategy.minSimilarity.ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCbrStrategy.temporalDecayDays.riskAppetite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCbrStrategy.retrievalMode.ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCbrStrategy.temporalDecayDays.riskTaking): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCbrStrategy.temporalDecayDays.anhedonia): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCbrStrategy.temporalDecayDays.irresponsibility): unsourced — register entry in docs/research/provenance-register.yaml
        double        minSimilarity = RULE_MIN_SIMILARITY.getOrDefault(lower(axes.ruleFollowing()), 0.5);
        int           decayDays     = RISK_DECAY_DAYS.getOrDefault(lower(axes.riskAppetite()), 90);
        RetrievalMode mode          = RULE_RETRIEVAL_MODE.getOrDefault(lower(axes.ruleFollowing()), RetrievalMode.HYBRID);
        ctx.base("minSimilarity", minSimilarity);
        ctx.base("decayDays", decayDays);
        if (facets != null && !facets.isEmpty()) {
            double im  = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double rt  = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
            double ms0 = minSimilarity;
            int    dd0 = decayDays;
            minSimilarity -= (im - 0.5) * 0.2;
            minSimilarity = Math.max(0.1, Math.min(0.9, minSimilarity));
            decayDays += (int) Math.round((rt - 0.5) * 60); // design heuristic
            decayDays     = Math.max(30, decayDays);
            // PROVENANCE(deriveCbrStrategy.minSimilarity.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "minSimilarity", ms0, minSimilarity);
            ctx.mod(PersonalityFacet.RISK_TAKING, rt, "decayDays", dd0, decayDays);
            // Anhedonia — steeper delay discounting in current depression, tracking hopelessness (Pulcu et al. 2014):
            // shorter horizon. The study is of depression, not of anhedonia alone; applying it to this facet is a design choice.
            // Mapping discounting onto case recency is a design heuristic.
            double an = facetScore(facets, PersonalityFacet.ANHEDONIA, 0.5);
            dd0 = decayDays; decayDays -= (int) Math.round((an - 0.5) * 30);
            decayDays = Math.max(30, decayDays);
            ctx.mod(PersonalityFacet.ANHEDONIA, an, "decayDays", dd0, decayDays);
            // Irresponsibility — low Conscientiousness, less patience (Manning et al. 2014): shorter horizon.
            double ir = facetScore(facets, PersonalityFacet.IRRESPONSIBILITY, 0.5);
            dd0 = decayDays; decayDays -= (int) Math.round((ir - 0.5) * 20);
            decayDays = Math.max(30, decayDays);
            ctx.mod(PersonalityFacet.IRRESPONSIBILITY, ir, "decayDays", dd0, decayDays);
        }
        ctx.output("minSimilarity", minSimilarity);
        ctx.output("decayDays", decayDays);
        ctx.stageEnd();
        return new CbrStrategyDefaults(minSimilarity, decayDays, mode);
    }


    static SocialCognitionDefaults deriveSocialCognition(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveSocialCognition(axes, facets, Ctx.NOOP);
    }

    static SocialCognitionDefaults deriveSocialCognition(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveSocialCognition");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveSocialCognition.trustFormationRate.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSocialCognition.trustFormationRate.suspiciousness): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSocialCognition.conflictInterpretation.conflictMode): unsourced — register entry in docs/research/provenance-register.yaml
        double trustRate = SOCIAL_TRUST_RATE.getOrDefault(lower(axes.socialOrient()), 0.5);
        ctx.base("trustRate", trustRate);
        if (facets != null && !facets.isEmpty()) {
            double su = facetScore(facets, PersonalityFacet.SUSPICIOUSNESS, 0.5);
            double t0 = trustRate;
            trustRate -= (su - 0.5) * 0.4;
            trustRate = Math.max(0.05, Math.min(0.95, trustRate));
            ctx.mod(PersonalityFacet.SUSPICIOUSNESS, su, "trustRate", t0, trustRate);
        }
        ctx.output("trustRate", trustRate);
        ctx.stageEnd();
        return new SocialCognitionDefaults(trustRate, CONFLICT_INTERPRETATION.getOrDefault(lower(axes.conflictMode()), ConflictInterpretation.NEUTRAL));
    }

    static HabitDefaults deriveHabitDefaults(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveHabitDefaults(axes, facets, Ctx.NOOP);
    }

    static HabitDefaults deriveHabitDefaults(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveHabitDefaults");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveHabitDefaults.base): engineering choice — register entry in docs/research/provenance-register.yaml
        // All terms in this stage are design choices (no source). Their form (integer threshold, additive offsets) is not
        // the 1 + Σ c × (facet − 0.5) multiplier form; left as is and reported for the owner.

        int    habitThreshold = 10;
        double arousalOnset   = 0.3;
        double arousalWidth   = 0.3;

        ctx.base("habitThreshold", habitThreshold);
        ctx.base("arousalOnset", arousalOnset);
        ctx.base("arousalWidth", arousalWidth);

        if (facets != null && !facets.isEmpty()) {
            double imp = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            int    t0  = habitThreshold;
            habitThreshold = (int) Math.round(habitThreshold - (imp - 0.5) * 10);
            habitThreshold = Math.max(3, Math.min(20, habitThreshold));
            // PROVENANCE(deriveHabitDefaults.habitThreshold.impulsivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.IMPULSIVITY, imp, "habitThreshold", t0, habitThreshold);

            double anx = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
            double ao0 = arousalOnset;
            arousalOnset += (anx - 0.5) * 0.4;
            arousalOnset = Math.max(0.1, Math.min(0.7, arousalOnset));
            // PROVENANCE(deriveHabitDefaults.arousalOnset.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, anx, "arousalOnset", ao0, arousalOnset);
        }

        ctx.output("habitThreshold", habitThreshold);
        ctx.output("arousalOnset", arousalOnset);
        ctx.output("arousalWidth", arousalWidth);
        ctx.stageEnd();
        return new HabitDefaults(habitThreshold, arousalOnset, arousalWidth, null);
    }

    static RewardProfile deriveRewardProfile(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveRewardProfile(axes, facets, Ctx.NOOP);
    }

    /**
     * Derives the reward profile: a feedback-speed, a novelty-demand and a mastery-satisfaction label, each a
     * three-way reading of a score computed from the risk and rule-following axes and from facets.
     *
     * <p><b>Provenance:</b> unsourced — every term in this stage; each carries its own PROVENANCE comment. The code
     * carried no citation before the removal (docs/research/2026-12-12-citation-audit-2.md, section 5: "no citation at
     * all"). The design (docs/specs/issue-543-affinity-profile-yaml/2026-12-07-affinity-profile-design.md, section 1)
     * states a direction for each term and calls the coefficients design choices; the sources it names are not
     * recorded as seen for these claims in the citation audits or in docs/research/2026-12-13-decision-literature.md,
     * so none is cited here. Not yet searched with a browser (2026-12-13). The terms are additive on a score in
     * [0, 1], not in the 1 + Σ c × (facet − 0.5) multiplier form (noted in citation audit 2, section 5); they are
     * restored in the form they had.
     *
     * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). Removed on
     * 2026-12-12 (B7) for having no reader and no source, restored on 2026-12-13.
     */
    static RewardProfile deriveRewardProfile(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveRewardProfile");

        // feedbackSpeed (axis terms: RISK_FEEDBACK_SPEED and RULE_FEEDBACK_SPEED, labelled at the maps)
        double fs = RISK_FEEDBACK_SPEED.getOrDefault(lower(axes.riskAppetite()), 0.5)
                    + RULE_FEEDBACK_SPEED.getOrDefault(lower(axes.ruleFollowing()), 0.0);
        ctx.base("feedbackSpeed", fs);
        if (facets != null && !facets.isEmpty()) {
            double im  = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double rp  = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
            double rt  = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
            double fs0 = fs;
            // PROVENANCE(deriveRewardProfile.feedbackSpeed.impulsivity): unsourced — higher Impulsivity, feedback
            //   wanted sooner (+0.3 × (facet − 0.5)). No source recorded in the citation audits; not yet searched
            //   with a browser (2026-12-13).
            fs += (im - 0.5) * 0.3;
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "feedbackSpeed", fs0, fs);
            fs0 = fs;
            // PROVENANCE(deriveRewardProfile.feedbackSpeed.rigidPerfectionism): unsourced — higher Rigid
            //   Perfectionism, slower feedback accepted (−0.2 × (facet − 0.5)). No source recorded in the citation
            //   audits; not yet searched with a browser (2026-12-13).
            fs -= (rp - 0.5) * 0.2;
            ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rp, "feedbackSpeed", fs0, fs);
            fs0 = fs;
            // PROVENANCE(deriveRewardProfile.feedbackSpeed.riskTaking): unsourced — higher Risk Taking, feedback
            //   wanted sooner (+0.2 × (facet − 0.5)). No source recorded in the citation audits; not yet searched
            //   with a browser (2026-12-13).
            fs += (rt - 0.5) * 0.2;
            ctx.mod(PersonalityFacet.RISK_TAKING, rt, "feedbackSpeed", fs0, fs);
        }
        fs = clamp01(fs);
        ctx.output("feedbackSpeed", fs);

        // noveltyDemand (axis term: RISK_NOVELTY_DEMAND, labelled at the map)
        double nd = RISK_NOVELTY_DEMAND.getOrDefault(lower(axes.riskAppetite()), 0.5);
        ctx.base("noveltyDemand", nd);
        if (facets != null && !facets.isEmpty()) {
            double rt  = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
            double im  = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double wd  = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
            double ax  = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
            double nd0 = nd;
            // PROVENANCE(deriveRewardProfile.noveltyDemand.riskTaking): unsourced — higher Risk Taking, more novelty
            //   demanded (+0.3 × (facet − 0.5)). No source recorded in the citation audits; not yet searched with a
            //   browser (2026-12-13).
            nd += (rt - 0.5) * 0.3;
            ctx.mod(PersonalityFacet.RISK_TAKING, rt, "noveltyDemand", nd0, nd);
            nd0 = nd;
            // PROVENANCE(deriveRewardProfile.noveltyDemand.impulsivity): unsourced — higher Impulsivity, more novelty
            //   demanded (+0.2 × (facet − 0.5)). No source recorded in the citation audits; not yet searched with a
            //   browser (2026-12-13).
            nd += (im - 0.5) * 0.2;
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "noveltyDemand", nd0, nd);
            nd0 = nd;
            // PROVENANCE(deriveRewardProfile.noveltyDemand.withdrawal): unsourced — higher Withdrawal, less novelty
            //   demanded (−0.3 × (facet − 0.5)). No source recorded in the citation audits; not yet searched with a
            //   browser (2026-12-13).
            nd -= (wd - 0.5) * 0.3;
            ctx.mod(PersonalityFacet.WITHDRAWAL, wd, "noveltyDemand", nd0, nd);
            nd0 = nd;
            // PROVENANCE(deriveRewardProfile.noveltyDemand.anxiousness): unsourced — higher Anxiousness, less novelty
            //   demanded (−0.2 × (facet − 0.5)). No source recorded in the citation audits; not yet searched with a
            //   browser (2026-12-13).
            nd -= (ax - 0.5) * 0.2;
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "noveltyDemand", nd0, nd);
        }
        nd = clamp01(nd);
        ctx.output("noveltyDemand", nd);

        // masterySatisfaction (axis term: RULE_MASTERY_SATISFACTION, labelled at the map)
        double ms = RULE_MASTERY_SATISFACTION.getOrDefault(lower(axes.ruleFollowing()), 0.5);
        ctx.base("masterySatisfaction", ms);
        if (facets != null && !facets.isEmpty()) {
            double rp  = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
            double pe  = facetScore(facets, PersonalityFacet.PERSEVERATION, 0.5);
            double im  = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double ms0 = ms;
            // PROVENANCE(deriveRewardProfile.masterySatisfaction.rigidPerfectionism): unsourced — higher Rigid
            //   Perfectionism, more satisfaction from mastery (+0.3 × (facet − 0.5)). No source recorded in the
            //   citation audits; not yet searched with a browser (2026-12-13).
            ms += (rp - 0.5) * 0.3;
            ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rp, "masterySatisfaction", ms0, ms);
            ms0 = ms;
            // PROVENANCE(deriveRewardProfile.masterySatisfaction.perseveration): unsourced — higher Perseveration,
            //   more satisfaction from mastery (+0.2 × (facet − 0.5)). No source recorded in the citation audits or
            //   in docs/research/2026-12-13-decision-literature.md, Q2(f), which lists the term without a status; not
            //   yet searched with a browser (2026-12-13).
            ms += (pe - 0.5) * 0.2;
            ctx.mod(PersonalityFacet.PERSEVERATION, pe, "masterySatisfaction", ms0, ms);
            ms0 = ms;
            // PROVENANCE(deriveRewardProfile.masterySatisfaction.impulsivity): unsourced — higher Impulsivity, less
            //   satisfaction from mastery (−0.2 × (facet − 0.5)). No source recorded in the citation audits; not yet
            //   searched with a browser (2026-12-13).
            ms -= (im - 0.5) * 0.2;
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "masterySatisfaction", ms0, ms);
        }
        ms = clamp01(ms);
        ctx.output("masterySatisfaction", ms);

        ctx.stageEnd();

        return new RewardProfile(
                // PROVENANCE(deriveRewardProfile.feedbackSpeed.score): unsourced — the score is labelled FAST above
                //   0.67, SLOW below 0.33, otherwise MODERATE. No source recorded for the cut points; not yet searched
                //   with a browser (2026-12-13).
                fs > 0.67 ? FeedbackSpeed.FAST : fs < 0.33 ? FeedbackSpeed.SLOW : FeedbackSpeed.MODERATE,
                // PROVENANCE(deriveRewardProfile.noveltyDemand.score): unsourced — the score is labelled HIGH above
                //   0.67, LOW below 0.33, otherwise MODERATE. No source recorded for the cut points; not yet searched
                //   with a browser (2026-12-13).
                nd > 0.67 ? NoveltyDemand.HIGH : nd < 0.33 ? NoveltyDemand.LOW : NoveltyDemand.MODERATE,
                // PROVENANCE(deriveRewardProfile.masterySatisfaction.score): unsourced — the score is labelled HIGH
                //   above 0.67, LOW below 0.33, otherwise MODERATE. No source recorded for the cut points; not yet
                //   searched with a browser (2026-12-13).
                ms > 0.67 ? MasterySatisfaction.HIGH : ms < 0.33 ? MasterySatisfaction.LOW : MasterySatisfaction.MODERATE);
    }


    // PROVENANCE(deriveRewardProfile.feedbackSpeed.riskAppetite): unsourced — a bolder agent wants feedback sooner
    //   (conservative 0.2, measured 0.5, bold 0.8). No source recorded in the citation audits; not yet searched with
    //   a browser (2026-12-13).
    private static final Map<String, Double> RISK_FEEDBACK_SPEED = Map.of(
            "bold", 0.8, "measured", 0.5, "conservative", 0.2);

    // PROVENANCE(deriveRewardProfile.feedbackSpeed.ruleFollowing): unsourced — a flexible agent wants feedback sooner,
    //   a strict one accepts it later (flexible +0.15, principled 0, strict −0.15). No source recorded in the citation
    //   audits; not yet searched with a browser (2026-12-13).
    private static final Map<String, Double> RULE_FEEDBACK_SPEED = Map.of(
            "flexible", 0.15, "principled", 0.0, "strict", -0.15);

    // PROVENANCE(deriveRewardProfile.noveltyDemand.riskAppetite): unsourced — a bolder agent demands more novelty
    //   (conservative 0.2, measured 0.5, bold 0.8). No source recorded in the citation audits; not yet searched with
    //   a browser (2026-12-13).
    private static final Map<String, Double> RISK_NOVELTY_DEMAND = Map.of(
            "bold", 0.8, "measured", 0.5, "conservative", 0.2);

    // PROVENANCE(deriveRewardProfile.masterySatisfaction.ruleFollowing): unsourced — a stricter agent gets more
    //   satisfaction from mastery (flexible 0.35, principled 0.6, strict 0.8). The design gives 0.3 for flexible; the
    //   code has had 0.35 since the derivation was added (commit d70360d), and it is restored as it was. No source
    //   recorded in the citation audits; not yet searched with a browser (2026-12-13).
    private static final Map<String, Double> RULE_MASTERY_SATISFACTION = Map.of(
            "strict", 0.8, "principled", 0.6, "flexible", 0.35);
    private static final Set<String> HOLISTIC_FUNCTIONS = Set.of("ni", "fe", "ne", "fi");

    // Tier 2: Withdrawal reduces connective bias — Detachment → reduced social node connectivity (McCrae & Costa 1989, Gore & Widiger 2013)
    static GraphStructureDefaults deriveGraphStructure(List<WeightedTerm> profile, List<PersonalityFacet> facets) {
        return deriveGraphStructure(profile, facets, Ctx.NOOP);
    }

    static GraphStructureDefaults deriveGraphStructure(List<WeightedTerm> profile, List<PersonalityFacet> facets, Ctx ctx) {
        if (profile == null || profile.isEmpty()) {return null;}
        ctx.stageStart("deriveGraphStructure");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveGraphStructure.connectiveBias.functions): unsourced — register entry in docs/research/provenance-register.yaml
        double holisticWeight = 0.0, totalWeight = 0.0;
        for (WeightedTerm term : profile) {
            totalWeight += term.weight();
            if (HOLISTIC_FUNCTIONS.contains(term.term().toLowerCase())) {holisticWeight += term.weight();}
        }
        if (totalWeight == 0.0) {return null;}
        double connectiveBias = holisticWeight / totalWeight;
        ctx.base("connectiveBias", connectiveBias);
        if (facets != null && !facets.isEmpty()) {
            double wd = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
            double cb0 = connectiveBias;
            connectiveBias -= (wd - 0.5) * 0.2;
            connectiveBias = Math.max(0.0, Math.min(1.0, connectiveBias));
            // PROVENANCE(deriveGraphStructure.connectiveBias.withdrawal): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.WITHDRAWAL, wd, "connectiveBias", cb0, connectiveBias);
        }
        // PROVENANCE(deriveGraphStructure.inferenceStyle.connectiveBias): unsourced — the connective bias is given a
        //   three-way label: above 0.6 CONNECTIVE, below 0.4 CATEGORICAL, otherwise BALANCED. The label is named as a
        //   derived output in the design (docs/specs/issue-758-pipeline-wiring-and-corpus/
        //   2026-11-02-cognitive-eidos-bridge-design.md, derivation pathway 7); no source is recorded for the
        //   three-way split or for the cut points 0.6 and 0.4 in the citation audits or in
        //   docs/research/2026-12-13-decision-literature.md; not yet searched with a browser (2026-12-13).
        //   Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance).
        //   Removed on 2026-12-12 (B7), restored on 2026-12-13.
        GraphStructureDefaults.InferenceStyle style;
        if (connectiveBias > 0.6) {
            style = GraphStructureDefaults.InferenceStyle.CONNECTIVE;
        } else if (connectiveBias < 0.4) {style = GraphStructureDefaults.InferenceStyle.CATEGORICAL;} else {
            style = GraphStructureDefaults.InferenceStyle.BALANCED;
        }
        ctx.output("connectiveBias", connectiveBias);
        ctx.stageEnd();
        return new GraphStructureDefaults(style, connectiveBias);
    }


    private static final Set<String> ANALYTICAL_FUNCTIONS = Set.of("ni", "te", "ti", "si");
    private static final Set<String> EMPATHETIC_FUNCTIONS = Set.of("fe", "fi");

    // Tier 1: Callousness reduces relationship bias — Blair (2005, 2008, 2013) Nature Reviews Neuroscience
// Tier 2: Emotional Lability amplifies affect sensitivity — McCrae & Costa 1989, Gore & Widiger 2013
    static ExtractionBiasDefaults deriveExtractionBias(List<WeightedTerm> profile, List<PersonalityFacet> facets) {
        return deriveExtractionBias(profile, facets, Ctx.NOOP);
    }

    static ExtractionBiasDefaults deriveExtractionBias(List<WeightedTerm> profile, List<PersonalityFacet> facets, Ctx ctx) {
        if (profile == null || profile.isEmpty()) {return null;}
        ctx.stageStart("deriveExtractionBias");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveExtractionBias.relationshipBias.functions): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveExtractionBias.affectSensitivity.functions): unsourced — register entry in docs/research/provenance-register.yaml
        double analyticalWeight = 0.0, empatheticWeight = 0.0, totalWeight = 0.0;
        for (WeightedTerm term : profile) {
            String fn = term.term().toLowerCase();
            totalWeight += term.weight();
            if (ANALYTICAL_FUNCTIONS.contains(fn)) {analyticalWeight += term.weight();}
            if (EMPATHETIC_FUNCTIONS.contains(fn)) {empatheticWeight += term.weight();}
        }
        if (totalWeight == 0.0) {return null;}
        double relationshipBias  = 0.8 + 0.6 * (analyticalWeight / totalWeight);
        double affectSensitivity = 0.8 + 0.6 * (empatheticWeight / totalWeight);
        ctx.base("relationshipBias", relationshipBias);
        ctx.base("affectSensitivity", affectSensitivity);
        if (facets != null && !facets.isEmpty()) {
            double ca  = facetScore(facets, PersonalityFacet.CALLOUSNESS, 0.5);
            double el  = facetScore(facets, PersonalityFacet.EMOTIONAL_LABILITY, 0.5);
            double rb0 = relationshipBias, as0 = affectSensitivity;
            relationshipBias -= (ca - 0.5) * 0.2;
            affectSensitivity += (el - 0.5) * 0.2;
            // PROVENANCE(deriveExtractionBias.relationshipBias.callousness): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.CALLOUSNESS, ca, "relationshipBias", rb0, relationshipBias);
            // PROVENANCE(deriveExtractionBias.affectSensitivity.emotionalLability): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.EMOTIONAL_LABILITY, el, "affectSensitivity", as0, affectSensitivity);
            // Separation Insecurity — Mikulincer & Shaver 2003
            double si = facetScore(facets, PersonalityFacet.SEPARATION_INSECURITY, 0.5);
            rb0 = relationshipBias; relationshipBias += (si - 0.5) * 0.15;
            // PROVENANCE(deriveExtractionBias.relationshipBias.separationInsecurity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.SEPARATION_INSECURITY, si, "relationshipBias", rb0, relationshipBias);
            // Restricted Affectivity — alexithymia goes with lower interoceptive awareness (Trevisan et al. 2019
            // meta-analysis, 66 samples, r = -.162). Using it for this facet, and the size, are design choices.
            double ra = facetScore(facets, PersonalityFacet.RESTRICTED_AFFECTIVITY, 0.5);
            as0 = affectSensitivity; affectSensitivity -= (ra - 0.5) * 0.2;
            // PROVENANCE(deriveExtractionBias.affectSensitivity.restrictedAffectivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RESTRICTED_AFFECTIVITY, ra, "affectSensitivity", as0, affectSensitivity);
            // Cognitive Perceptual Dysregulation — difficulty identifying feelings: Ozdemir, Xiao, Griffiths & MacBeth 2025
            // (J. Clinical Psychology 81(6)) report r = 0.32 with disorganized symptoms in schizophrenia samples, not
            // significant (k = 3, n = 2827). No schizotypy estimate is given. Direction and size are design choices.
            double cd = facetScore(facets, PersonalityFacet.COGNITIVE_PERCEPTUAL_DYSREGULATION, 0.5);
            as0 = affectSensitivity; affectSensitivity -= (cd - 0.5) * 0.1;
            // PROVENANCE(deriveExtractionBias.affectSensitivity.cognitivePerceptualDysregulation): contested — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.COGNITIVE_PERCEPTUAL_DYSREGULATION, cd, "affectSensitivity", as0, affectSensitivity);
        }
        ctx.output("relationshipBias", relationshipBias);
        ctx.output("affectSensitivity", affectSensitivity);
        ctx.stageEnd();
        return new ExtractionBiasDefaults(relationshipBias, affectSensitivity);
    }


    /** Every appraisal weight is clamped to this band; nominal span before clamping is about +-0.5 to +-0.6. */
    static final double APPRAISAL_MIN = 0.5;
    static final double APPRAISAL_MAX = 1.5;

    // Jungian function terms are a small modifier only. MBTI S/N correlates with Openness, not
    // Neuroticism (McCrae & Costa 1989), so it has no established link to threat sensitivity; the
    // fear and urgency function terms are design heuristics capped at +-0.05. T/F correlates with
    // Agreeableness (McCrae & Costa 1989, r ~ .3, not checked), hence the slightly larger relationship term.
    private static final double JUNG_URGENCY      = 0.05;
    private static final double JUNG_RELATIONSHIP = 0.075;
    private static final double JUNG_FEAR         = 0.05;

    private static final Map<String, Double> URGENCY_CONTRIBUTION = Map.of(
        "te", 1.0,  "fe", 1.0,
        "ne", -1.0, "se", -1.0
    );

    private static final Map<String, Double> RELATIONSHIP_CONTRIBUTION = Map.of(
        "fe", 1.0,   "fi", 0.665,
        "ti", -1.0,  "te", -0.665
    );

    private static final Map<String, Double> FEAR_CONTRIBUTION = Map.of(
        "ni", -1.0,  "ne", -0.747,
        "si", 0.747,  "se", 1.0
    );

    // Harm avoidance: risk-averse agents are frightened sooner (Cloninger 1987). Magnitude heuristic.
    private static final Map<String, Double> RISK_FEAR      = Map.of("conservative", -0.075, "measured", 0.0, "bold", 0.075);
    // Rule-following axis is the eidos conscientiousness axis; magnitudes heuristic.
    private static final Map<String, Double> RULE_SELF      = Map.of("strict", 0.15, "principled", 0.0, "flexible", -0.15);
    private static final Map<String, Double> RULE_OTHER     = Map.of("strict", 0.10, "principled", 0.0, "flexible", -0.10);
    // Affiliative orientation: more empathic weighting, less other-blame. Heuristic.
    private static final Map<String, Double> SOCIAL_REL     = Map.of("collaborative", 0.05, "facilitative", 0.075, "independent", -0.05);
    private static final Map<String, Double> SOCIAL_OTHER   = Map.of("collaborative", -0.05, "facilitative", -0.075, "independent", 0.05);


    static AppraisalWeights deriveAppraisalWeights(List<WeightedTerm> profile, DispositionAxes axes) {
        return deriveAppraisalWeights(profile, axes, List.of());
    }

    static AppraisalWeights deriveAppraisalWeights(List<WeightedTerm> profile, DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveAppraisalWeights(profile, axes, facets, Ctx.NOOP);
    }

    /**
     * Appraisal weights, each {@code 1 + sum of centred terms}, clamped to [0.5, 1.5]. The dominant term
     * of each is the trait the literature ties to it:
     * <ul>
     * <li>fearOnsetThreshold (lower = fear sooner): Anxiousness -0.5 (threat bias, Bar-Haim et al. 2007;
     *     BIS, Gray &amp; McNaughton 2000), Emotional Lability -0.15 and Depressivity -0.15 (Negative
     *     Affectivity), Risk Taking +0.2 (low harm avoidance, Cloninger 1987; Zuckerman 1994).</li>
     * <li>urgencyWeight (scales fear/distress, damps hope): Emotional Lability +0.4 and Impulsivity +0.3
     *     (negative urgency, Whiteside &amp; Lynam 2001; Cyders &amp; Smith 2008), Anxiousness +0.2.</li>
     * <li>relationshipWeight (empathic pity): Callousness -0.5 (low empathic concern, Blair 2005),
     *     Separation Insecurity +0.2 (Downey &amp; Feldman 1996), Withdrawal -0.1 (Detachment).</li>
     * <li>selfStandardsStrictness (shame/pride bar): Rigid Perfectionism +0.5 (self-oriented
     *     perfectionism, Hewitt &amp; Flett 1991), Irresponsibility -0.2 (low Conscientiousness).</li>
     * <li>otherStandardsStrictness (reproach, the anger-like other-blame path): Hostility +0.4 (trait
     *     anger and other-blame appraisal, Kuppens et al. 2007), Rigid Perfectionism +0.2 (other-oriented
     *     perfectionism, Hewitt &amp; Flett 1991), Suspiciousness +0.1 (hostile attribution, Crick &amp; Dodge 1994).</li>
     * <li>negativeReactivity (gain on negative-valence felt emotion): Anxiousness +0.5, Emotional
     *     Lability +0.5, Hostility +0.3, Depressivity +0.2. Published finding for the direction only:
     *     neuroticism goes with stronger negative-affect reactivity (Larsen &amp; Ketelaar 1991) and BIS
     *     sensitivity with stronger response to punishment cues (Carver &amp; White 1994). Which PID-5
     *     facets stand in for neuroticism / BIS, and every magnitude, are design choices.</li>
     * <li>positiveReactivity (gain on positive-valence felt emotion): Anhedonia -0.5, Withdrawal -0.3.
     *     Published finding for the direction only: extraversion goes with stronger positive-affect
     *     reactivity (Larsen &amp; Ketelaar 1991) and BAS sensitivity with stronger response to reward cues
     *     (Carver &amp; White 1994). Low Detachment (low Anhedonia, low Withdrawal) standing in for
     *     extraversion / BAS, and every magnitude, are design choices.</li>
     * </ul>
     * Coefficients are per unit facet score centred at 0.5. The cited works support the direction of each
     * term; none gives an effect size for these weights, so the coefficients and their order are design choices. Axis and Jungian
     * terms are at most +-0.15 and +-0.075 and do not enter the two reactivity gains (facets only), so
     * a profile with no PID-5 facets reacts at gain 1.0.
     */
    static AppraisalWeights deriveAppraisalWeights(List<WeightedTerm> profile, DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        boolean hasProfile = profile != null && !profile.isEmpty();
        boolean hasFacets  = facets != null && !facets.isEmpty();
        if (!hasProfile && !hasFacets && axes == null) {return null;}
        ctx.stageStart("deriveAppraisalWeights");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveAppraisalWeights.fearOnsetThreshold.functions): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.urgencyWeight.functions): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.relationshipWeight.functions): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.fearOnsetThreshold.riskAppetite): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.selfStandardsStrictness.ruleFollowing): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.otherStandardsStrictness.ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.relationshipWeight.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.otherStandardsStrictness.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.fearOnsetThreshold.anxiousness): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.fearOnsetThreshold.emotionalLability): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.fearOnsetThreshold.depressivity): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.fearOnsetThreshold.riskTaking): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.urgencyWeight.emotionalLability): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.urgencyWeight.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.urgencyWeight.anxiousness): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.relationshipWeight.callousness): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.relationshipWeight.separationInsecurity): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.relationshipWeight.withdrawal): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.selfStandardsStrictness.rigidPerfectionism): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.selfStandardsStrictness.irresponsibility): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.otherStandardsStrictness.hostility): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.otherStandardsStrictness.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.otherStandardsStrictness.suspiciousness): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.negativeReactivity.anxiousness): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.negativeReactivity.emotionalLability): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.negativeReactivity.hostility): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.negativeReactivity.depressivity): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.positiveReactivity.anhedonia): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveAppraisalWeights.positiveReactivity.withdrawal): contested — register entry in docs/research/provenance-register.yaml
        double urgencyJ = 0.0, relJ = 0.0, fearJ = 0.0, totalWeight = 0.0;
        if (hasProfile) {
            for (WeightedTerm term : profile) {
                String fn = term.term().toLowerCase();
                double w  = term.weight();
                totalWeight += w;
                urgencyJ += w * URGENCY_CONTRIBUTION.getOrDefault(fn, 0.0);
                relJ += w * RELATIONSHIP_CONTRIBUTION.getOrDefault(fn, 0.0);
                fearJ += w * FEAR_CONTRIBUTION.getOrDefault(fn, 0.0);
            }
            if (totalWeight > 0.0) {
                urgencyJ /= totalWeight;
                relJ /= totalWeight;
                fearJ /= totalWeight;
            }
        }
        List<PersonalityFacet> f = hasFacets ? facets : List.of();
        String risk   = axes != null ? lower(axes.riskAppetite()) : "";
        String rules  = axes != null ? lower(axes.ruleFollowing()) : "";
        String social = axes != null ? lower(axes.socialOrient()) : "";

        double fear = 1.0 + JUNG_FEAR * fearJ + RISK_FEAR.getOrDefault(risk, 0.0);
        ctx.base("fearOnsetThreshold", fear);
        fear = term(ctx, f, PersonalityFacet.ANXIOUSNESS, -0.5, "fearOnsetThreshold", fear);
        fear = term(ctx, f, PersonalityFacet.EMOTIONAL_LABILITY, -0.15, "fearOnsetThreshold", fear);
        fear = term(ctx, f, PersonalityFacet.DEPRESSIVITY, -0.15, "fearOnsetThreshold", fear);
        fear = term(ctx, f, PersonalityFacet.RISK_TAKING, 0.2, "fearOnsetThreshold", fear);

        double urgency = 1.0 + JUNG_URGENCY * urgencyJ;
        ctx.base("urgencyWeight", urgency);
        urgency = term(ctx, f, PersonalityFacet.EMOTIONAL_LABILITY, 0.4, "urgencyWeight", urgency);
        urgency = term(ctx, f, PersonalityFacet.IMPULSIVITY, 0.3, "urgencyWeight", urgency);
        urgency = term(ctx, f, PersonalityFacet.ANXIOUSNESS, 0.2, "urgencyWeight", urgency);

        double rel = 1.0 + JUNG_RELATIONSHIP * relJ + SOCIAL_REL.getOrDefault(social, 0.0);
        ctx.base("relationshipWeight", rel);
        rel = term(ctx, f, PersonalityFacet.CALLOUSNESS, -0.5, "relationshipWeight", rel);
        rel = term(ctx, f, PersonalityFacet.SEPARATION_INSECURITY, 0.2, "relationshipWeight", rel);
        rel = term(ctx, f, PersonalityFacet.WITHDRAWAL, -0.1, "relationshipWeight", rel);

        double self = 1.0 + RULE_SELF.getOrDefault(rules, 0.0);
        ctx.base("selfStandardsStrictness", self);
        self = term(ctx, f, PersonalityFacet.RIGID_PERFECTIONISM, 0.5, "selfStandardsStrictness", self);
        self = term(ctx, f, PersonalityFacet.IRRESPONSIBILITY, -0.2, "selfStandardsStrictness", self);

        double other = 1.0 + RULE_OTHER.getOrDefault(rules, 0.0) + SOCIAL_OTHER.getOrDefault(social, 0.0);
        ctx.base("otherStandardsStrictness", other);
        other = term(ctx, f, PersonalityFacet.HOSTILITY, 0.4, "otherStandardsStrictness", other);
        other = term(ctx, f, PersonalityFacet.RIGID_PERFECTIONISM, 0.2, "otherStandardsStrictness", other);
        other = term(ctx, f, PersonalityFacet.SUSPICIOUSNESS, 0.1, "otherStandardsStrictness", other);

        double negative = 1.0;
        ctx.base("negativeReactivity", negative);
        negative = term(ctx, f, PersonalityFacet.ANXIOUSNESS, 0.5, "negativeReactivity", negative);
        negative = term(ctx, f, PersonalityFacet.EMOTIONAL_LABILITY, 0.5, "negativeReactivity", negative);
        negative = term(ctx, f, PersonalityFacet.HOSTILITY, 0.3, "negativeReactivity", negative);
        negative = term(ctx, f, PersonalityFacet.DEPRESSIVITY, 0.2, "negativeReactivity", negative);

        double positive = 1.0;
        ctx.base("positiveReactivity", positive);
        positive = term(ctx, f, PersonalityFacet.ANHEDONIA, -0.5, "positiveReactivity", positive);
        positive = term(ctx, f, PersonalityFacet.WITHDRAWAL, -0.3, "positiveReactivity", positive);

        var w = new AppraisalWeights(clampAppraisal(urgency), clampAppraisal(rel), clampAppraisal(fear),
                                     clampAppraisal(self), clampAppraisal(other),
                                     clampAppraisal(negative), clampAppraisal(positive));
        ctx.output("urgencyWeight", w.urgencyWeight());
        ctx.output("relationshipWeight", w.relationshipWeight());
        ctx.output("fearOnsetThreshold", w.fearOnsetThreshold());
        ctx.output("selfStandardsStrictness", w.selfStandardsStrictness());
        ctx.output("otherStandardsStrictness", w.otherStandardsStrictness());
        ctx.output("negativeReactivity", w.negativeReactivity());
        ctx.output("positiveReactivity", w.positiveReactivity());
        ctx.stageEnd();
        return w;
    }

    private static double term(Ctx ctx, List<PersonalityFacet> facets, String facet, double coefficient,
                               String field, double value) {
        double score = facetScore(facets, facet, 0.5);
        double next  = value + coefficient * (score - 0.5);
        ctx.mod(facet, score, field, value, next);
        return next;
    }

    private static double clampAppraisal(double v) {
        return Math.clamp(v, APPRAISAL_MIN, APPRAISAL_MAX);
    }


    static HabituationConfig deriveHabituationConfig(DispositionAxes axes, List<String> goals, List<PersonalityFacet> facets) {
        return deriveHabituationConfig(axes, goals, facets, Ctx.NOOP);
    }

    static HabituationConfig deriveHabituationConfig(DispositionAxes axes, List<String> goals, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveHabituationConfig");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveHabituationConfig.noveltyThreshold.riskAppetite): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveHabituationConfig.repetitionTolerance.ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveHabituationConfig.repetitionTolerance.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        double habRate = RISK_HABITUATION_RATE.getOrDefault(lower(axes.riskAppetite()), 0.2);
        double novelty = RISK_NOVELTY_THRESHOLD.getOrDefault(lower(axes.riskAppetite()), 0.3);
        double repTol  = RULE_REPETITION_TOLERANCE.getOrDefault(lower(axes.ruleFollowing()), 5.0)
                         + AUTONOMY_REPETITION_TOLERANCE.getOrDefault(lower(axes.autonomy()), 0.0);
        ctx.base("habituationRate", habRate);
        ctx.base("noveltyThreshold", novelty);
        ctx.base("repetitionTolerance", repTol);
        if (facets != null && !facets.isEmpty()) {
            double im = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
            double rt = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
            double hr0 = habRate, nt0 = novelty, rt0 = repTol;
            // Impulsivity / Risk Taking → habituation, novelty, repetition tolerance — design choice (no source).
            habRate += (im - 0.5) * 0.2;
            novelty += (rt - 0.5) * 0.2;
            repTol -= (im - 0.5) * 2.0;
            // PROVENANCE(deriveHabituationConfig.habituationRate.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "habituationRate", hr0, habRate);
            // PROVENANCE(deriveHabituationConfig.noveltyThreshold.riskTaking): contested — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RISK_TAKING, rt, "noveltyThreshold", nt0, novelty);
            // PROVENANCE(deriveHabituationConfig.repetitionTolerance.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.IMPULSIVITY, im, "repetitionTolerance", rt0, repTol);
            // Perseveration — design choice: slower habituation, more tolerance of repetition.
            double pv = facetScore(facets, PersonalityFacet.PERSEVERATION, 0.5);
            hr0 = habRate; habRate -= (pv - 0.5) * 0.1;
            // PROVENANCE(deriveHabituationConfig.habituationRate.perseveration): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.PERSEVERATION, pv, "habituationRate", hr0, habRate);
            rt0 = repTol; repTol += (pv - 0.5) * 1.0;
            // PROVENANCE(deriveHabituationConfig.repetitionTolerance.perseveration): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.PERSEVERATION, pv, "repetitionTolerance", rt0, repTol);
            // Rigid Perfectionism — perfectionism goes with altered error processing (Stahl et al. 2015, ERP). The link to
            // slower habituation and repetition tolerance is a design choice.
            double rp = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
            hr0 = habRate; habRate -= (rp - 0.5) * 0.1;
            // PROVENANCE(deriveHabituationConfig.habituationRate.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rp, "habituationRate", hr0, habRate);
            rt0 = repTol; repTol += (rp - 0.5) * 1.0;
            // PROVENANCE(deriveHabituationConfig.repetitionTolerance.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rp, "repetitionTolerance", rt0, repTol);
            // Anxiousness — inhibited temperament habituates more slowly to repeated novel stimuli
            // (Blackford et al. 2013; Avery & Blackford 2016): slower rate, novelty persists at a lower bar.
            double ax = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
            // Magnitude is a design heuristic, kept small because it stacks with the risk axis.
            hr0 = habRate; habRate -= (ax - 0.5) * 0.1;
            // PROVENANCE(deriveHabituationConfig.habituationRate.anxiousness): contested — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "habituationRate", hr0, habRate);
            nt0 = novelty; novelty -= (ax - 0.5) * 0.1;
            // PROVENANCE(deriveHabituationConfig.noveltyThreshold.anxiousness): contested — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.ANXIOUSNESS, ax, "noveltyThreshold", nt0, novelty);
        }
        habRate = Math.clamp(habRate, 0.01, 1.0);
        novelty = Math.clamp(novelty, 0.0, 1.0);
        ctx.output("habituationRate", habRate);
        ctx.output("noveltyThreshold", novelty);
        ctx.output("repetitionTolerance", Math.max(2.0, repTol));
        // PROVENANCE(deriveHabituationConfig.domainModulation.goals): unsourced — each subgraph type a goal names
        //   (GOAL_SUBGRAPH_MAPPING keywords) gets the factor 0.5. Design intent only: "repetition within an active
        //   drive's domain habituates slower" (docs/specs/issue-428-cognitive-appraisal-arch, section 4.5); the design
        //   keys the factor by drive, this code by the subgraph types the goals name. No source is recorded for the
        //   direction or for 0.5 in the citation audits or in docs/research/2026-12-13-decision-literature.md; not yet
        //   searched with a browser (2026-12-13).
        //   Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance).
        //   Removed on 2026-12-12 (B7), restored on 2026-12-13.
        Map<String, Double> domainMod = new HashMap<>();
        if (goals != null) {
            for (String goal : goals) {
                if (goal == null) {continue;}
                String lowerGoal = goal.toLowerCase();
                for (var entry : GOAL_SUBGRAPH_MAPPING.entrySet()) {
                    if (lowerGoal.contains(entry.getKey())) {domainMod.put(entry.getValue(), 0.5);}
                }
            }
        }
        ctx.stageEnd();
        return new HabituationConfig(habRate, novelty, Math.max(2.0, repTol), domainMod);
    }


    public static RegulationDefaults deriveRegulationDefaults(DispositionAxes axes) {
        return deriveRegulationDefaults(axes, List.of());
    }

    public static RegulationDefaults deriveRegulationDefaults(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveRegulationDefaults(axes, facets, Ctx.NOOP);
    }

    public static RegulationDefaults deriveRegulationDefaults(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (axes == null) {return null;}
        ctx.stageStart("deriveRegulationDefaults");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.conflictMode): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.ruleFollowing): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.riskAppetite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.suppressionCapacity.conflictMode): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.suppressionCapacity.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.suppressionCapacity.riskAppetite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.suppressionCapacity.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.suppressionCapacity.ruleFollowing): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.redirectTendency.conflictMode): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.redirectTendency.riskAppetite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.redirectTendency.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.redirectTendency.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.redirectTendency.ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.socialRegulationTendency.socialOrient): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.socialRegulationTendency.conflictMode): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRegulationDefaults.socialRegulationTendency.autonomy): unsourced — register entry in docs/research/provenance-register.yaml
        double reappraisal = 0.5 + REAPPRAISAL_CONFLICT.getOrDefault(lower(axes.conflictMode()), 0.0) + REAPPRAISAL_AUTONOMY.getOrDefault(lower(axes.autonomy()), 0.0) + REAPPRAISAL_RULES.getOrDefault(lower(axes.ruleFollowing()), 0.0) + REAPPRAISAL_RISK.getOrDefault(lower(axes.riskAppetite()), 0.0) + REAPPRAISAL_SOCIAL.getOrDefault(lower(axes.socialOrient()), 0.0);
        double suppression = 0.5 + SUPPRESSION_CONFLICT.getOrDefault(lower(axes.conflictMode()), 0.0) + SUPPRESSION_SOCIAL.getOrDefault(lower(axes.socialOrient()), 0.0) + SUPPRESSION_RISK.getOrDefault(lower(axes.riskAppetite()), 0.0) + SUPPRESSION_AUTONOMY.getOrDefault(lower(axes.autonomy()), 0.0) + SUPPRESSION_RULES.getOrDefault(lower(axes.ruleFollowing()), 0.0);
        double redirect    = 0.3 + REDIRECT_CONFLICT.getOrDefault(lower(axes.conflictMode()), 0.0) + REDIRECT_RISK.getOrDefault(lower(axes.riskAppetite()), 0.0) + REDIRECT_AUTONOMY.getOrDefault(lower(axes.autonomy()), 0.0) + REDIRECT_SOCIAL.getOrDefault(lower(axes.socialOrient()), 0.0) + REDIRECT_RULES.getOrDefault(lower(axes.ruleFollowing()), 0.0);
        double social      = 0.5 + SOCIAL_REG_SOCIAL.getOrDefault(lower(axes.socialOrient()), 0.0) + SOCIAL_REG_CONFLICT.getOrDefault(lower(axes.conflictMode()), 0.0) + SOCIAL_REG_AUTONOMY.getOrDefault(lower(axes.autonomy()), 0.0);
        ctx.base("reappraisalCapacity", reappraisal);
        ctx.base("socialRegulationTendency", social);
        if (facets != null && !facets.isEmpty()) {
            double el = facetScore(facets, PersonalityFacet.EMOTIONAL_LABILITY, 0.5);
            double ca = facetScore(facets, PersonalityFacet.CALLOUSNESS, 0.5);
            double wd = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
            double r0 = reappraisal, s0 = social;
            reappraisal -= (el - 0.5) * 0.2;
            social -= (ca - 0.5) * 0.3;
            double s1 = social;
            social -= (wd - 0.5) * 0.2;
            // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.emotionalLability): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.EMOTIONAL_LABILITY, el, "reappraisalCapacity", r0, reappraisal);
            // PROVENANCE(deriveRegulationDefaults.socialRegulationTendency.callousness): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.CALLOUSNESS, ca, "socialRegulationTendency", s0, s1);
            // PROVENANCE(deriveRegulationDefaults.socialRegulationTendency.withdrawal): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.WITHDRAWAL, wd, "socialRegulationTendency", s1, social);
            // Depressivity — Joormann & Gotlib 2010: reduced inhibition of negative material in depression goes with
            // more rumination and less use of reappraisal
            double dp = facetScore(facets, PersonalityFacet.DEPRESSIVITY, 0.5);
            r0 = reappraisal; reappraisal -= (dp - 0.5) * 0.1;
            // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.depressivity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.DEPRESSIVITY, dp, "reappraisalCapacity", r0, reappraisal);
            // Rigid Perfectionism — perfectionistic concerns and suppression are related over time at the group level in a
            // three-wave study (Vois, Damian & Negru-Subtirica 2026, J. Personality; no within-person effect was found).
            // The term acts on reappraisal; the study links reappraisal to strivings, not concerns: design choice.
            double rp = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
            r0 = reappraisal; reappraisal -= (rp - 0.5) * 0.1;
            // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rp, "reappraisalCapacity", r0, reappraisal);
            // Separation Insecurity — attachment anxiety goes with less reappraisal, which partly mediates its link to
            // social anxiety (Read et al. 2018, PLOS ONE); the size is a design choice.
            double si = facetScore(facets, PersonalityFacet.SEPARATION_INSECURITY, 0.5);
            r0 = reappraisal; reappraisal -= (si - 0.5) * 0.1;
            // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.separationInsecurity): published finding — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.SEPARATION_INSECURITY, si, "reappraisalCapacity", r0, reappraisal);
            // Restricted Affectivity — Preece et al. 2023 (N=501, cross-sectional): high alexithymia goes with less
            // reappraisal and more expressive suppression
            double ra = facetScore(facets, PersonalityFacet.RESTRICTED_AFFECTIVITY, 0.5);
            r0 = reappraisal; reappraisal -= (ra - 0.5) * 0.15;
            // PROVENANCE(deriveRegulationDefaults.reappraisalCapacity.restrictedAffectivity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RESTRICTED_AFFECTIVITY, ra, "reappraisalCapacity", r0, reappraisal);
            // Restricted Affectivity is reduced emotional expression; expressive suppression (Gross & John 2003)
            double sp0 = suppression; suppression += (ra - 0.5) * 0.2;
            // PROVENANCE(deriveRegulationDefaults.suppressionCapacity.restrictedAffectivity): unsourced — register entry in docs/research/provenance-register.yaml
            ctx.mod(PersonalityFacet.RESTRICTED_AFFECTIVITY, ra, "suppressionCapacity", sp0, suppression);
        }
        ctx.output("reappraisalCapacity", Math.max(0.0, Math.min(1.0, reappraisal)));
        ctx.output("socialRegulationTendency", Math.max(0.0, Math.min(1.0, social)));
        ctx.stageEnd();
        return new RegulationDefaults(Math.max(0.0, Math.min(1.0, reappraisal)), Math.max(0.0, Math.min(1.0, suppression)), Math.max(0.0, Math.min(1.0, redirect)), Math.max(0.0, Math.min(1.0, social)));
    }

    // Connor-Smith & Flachsbart (2007) meta-analysis: Big Five → coping strategy correlations
// Big Five composites derived from PID-5 facets following existing CDE patterns
    public static CopingDefaults deriveCopingDefaults(DispositionAxes axes, List<PersonalityFacet> facets) {
        return deriveCopingDefaults(axes, facets, Ctx.NOOP);
    }

    public static CopingDefaults deriveCopingDefaults(DispositionAxes axes, List<PersonalityFacet> facets, Ctx ctx) {
        axes = canon(axes);
        if (facets == null || facets.isEmpty()) {return null;}
        ctx.stageStart("deriveCopingDefaults");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveCopingDefaults.planfulTendency.conscientiousnessComposite): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.reinterpretationTendency.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.avoidanceTendency.neuroticismComposite): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.supportSeekingTendency.agreeablenessComposite+extraversionComposite): contested — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.acceptanceTendency.neuroticismComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.confrontationTendency.extraversionComposite+conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.disengagementTendency.neuroticismComposite+conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveCopingDefaults.suppressionTendency.neuroticismComposite+ruleFollowing): unsourced — register entry in docs/research/provenance-register.yaml

        double impulsivity       = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
        double anxiousness       = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
        double emotionalLability = facetScore(facets, PersonalityFacet.EMOTIONAL_LABILITY, 0.5);
        double withdrawal        = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
        double riskTaking        = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
        double suspiciousness    = facetScore(facets, PersonalityFacet.SUSPICIOUSNESS, 0.5);
        double callousness       = facetScore(facets, PersonalityFacet.CALLOUSNESS, 0.5);
        double hostility         = facetScore(facets, PersonalityFacet.HOSTILITY, 0.5);
        double intimacyAvoidance = facetScore(facets, PersonalityFacet.INTIMACY_AVOIDANCE, 0.5);
        double manipulativeness  = facetScore(facets, PersonalityFacet.MANIPULATIVENESS, 0.5);

        double ruleFollowingNumeric = axes != null
                                      ? RULE_FOLLOWING_NUMERIC.getOrDefault(lower(axes.ruleFollowing()), 0.5) : 0.5;

        double conscientiousness = (ruleFollowingNumeric + 1.0 - impulsivity) / 2.0;
        double neuroticism       = (anxiousness + emotionalLability) / 2.0;
        double openness          = (1.0 - withdrawal + 1.0 - suspiciousness + riskTaking) / 3.0;
        double agreeableness     = (1.0 - callousness + 1.0 - hostility + 1.0 - manipulativeness) / 3.0;
        double extraversion      = (1.0 - withdrawal + 1.0 - intimacyAvoidance) / 2.0;

        ctx.base("conscientiousness", conscientiousness);
        ctx.base("neuroticism", neuroticism);
        ctx.base("openness", openness);
        ctx.base("agreeableness", agreeableness);
        ctx.base("extraversion", extraversion);

        // Each of the three traits stands for another part of conscientiousness (Watson & Clark 2020: deliberation,
        // dutifulness, self-discipline), so the score reads the plain mean of those the character states.
        // The other two scores below keep the narrower composite: neither is sourced, and disengagement reads
        // irresponsibility on its own already.
        // PROVENANCE(deriveCopingDefaults.planfulTendency.carelessness): published finding — register entry in docs/research/provenance-register.yaml
        double carelessness     = meanOfStated(facets, 0.5, PersonalityFacet.IMPULSIVITY,
                                               PersonalityFacet.IRRESPONSIBILITY, PersonalityFacet.DISTRACTIBILITY);
        ctx.base("carelessness", carelessness);
        double planful          = (ruleFollowingNumeric + 1.0 - carelessness) / 2.0;
        double reinterpretation = openness;
        double avoidance        = neuroticism;
        double supportSeeking   = (agreeableness + extraversion) / 2.0;
        double acceptance       = 1.0 - neuroticism;
        double confrontation    = (extraversion + conscientiousness) / 2.0;
        double disengagement    = (neuroticism + (1.0 - conscientiousness)) / 2.0;
        double suppression      = (neuroticism + ruleFollowingNumeric) / 2.0;
        // Irresponsibility — Connor-Smith 2007 meta (N=33,094): low C -> disengagement coping
        double irresponsibility = facetScore(facets, PersonalityFacet.IRRESPONSIBILITY, 0.5);
        double dg0 = disengagement;
        disengagement += (irresponsibility - 0.5) * 0.2;
        // PROVENANCE(deriveCopingDefaults.disengagementTendency.irresponsibility): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.IRRESPONSIBILITY, irresponsibility, "disengagementTendency", dg0, disengagement);

        planful          = clamp01(planful);
        reinterpretation = clamp01(reinterpretation);
        avoidance        = clamp01(avoidance);
        supportSeeking   = clamp01(supportSeeking);
        acceptance       = clamp01(acceptance);
        confrontation    = clamp01(confrontation);
        disengagement    = clamp01(disengagement);
        suppression      = clamp01(suppression);

        ctx.output("planfulTendency", planful);
        ctx.output("reinterpretationTendency", reinterpretation);
        ctx.output("avoidanceTendency", avoidance);
        ctx.output("supportSeekingTendency", supportSeeking);
        ctx.output("acceptanceTendency", acceptance);
        ctx.output("confrontationTendency", confrontation);
        ctx.output("disengagementTendency", disengagement);
        ctx.output("suppressionTendency", suppression);
        ctx.stageEnd();

        return new CopingDefaults(planful, reinterpretation, avoidance, supportSeeking, acceptance, confrontation, disengagement, suppression);
    }


    static RecurringThoughtConfig deriveRecurringThoughtConfig(List<PersonalityFacet> facets, DispositionAxes axes) {
        return deriveRecurringThoughtConfig(facets, axes, Ctx.NOOP);
    }

    static RecurringThoughtConfig deriveRecurringThoughtConfig(List<PersonalityFacet> facets, DispositionAxes axes, Ctx ctx) {
        axes = canon(axes);
        if (facets == null || facets.isEmpty()) {return null;}
        ctx.stageStart("deriveRecurringThoughtConfig");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveRecurringThoughtConfig.fixationThreshold.emotionalLability): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRecurringThoughtConfig.obsessionThreshold.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRecurringThoughtConfig.ruminationThreshold.isolationComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRecurringThoughtConfig.recurrenceWindow.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRecurringThoughtConfig.symptomWeights.arousalTrajectory.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRecurringThoughtConfig.symptomWeights.valence.emotionalLability): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveRecurringThoughtConfig.symptomWeights.attentionalCapture.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml

        var defaults = RecurringThoughtConfig.defaults();

        double anxiousness       = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
        double emotionalLability = facetScore(facets, PersonalityFacet.EMOTIONAL_LABILITY, 0.5);
        double withdrawal        = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
        double impulsivity       = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
        double riskTaking        = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
        double suspiciousness    = facetScore(facets, PersonalityFacet.SUSPICIOUSNESS, 0.5);
        double intimacyAvoidance = facetScore(facets, PersonalityFacet.INTIMACY_AVOIDANCE, 0.5);

        double ruleFollowingNumeric = axes != null
                                      ? RULE_FOLLOWING_NUMERIC.getOrDefault(lower(axes.ruleFollowing()), 0.5) : 0.5;

        // Eysenck (1967): neuroticism amplifies negative affect sensitivity
        double fixation0 = defaults.fixationThreshold();
        ctx.base("fixationThreshold", fixation0);
        double fixation = fixation0
                          - (anxiousness - 0.5) * 0.2
                          - (emotionalLability - 0.5) * 0.1;
        // PROVENANCE(deriveRecurringThoughtConfig.fixationThreshold.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.ANXIOUSNESS, anxiousness, "fixationThreshold", fixation0, fixation);

        // Roberts et al. (2014): self-regulation buffers against loss of control
        double conscientiousness = (ruleFollowingNumeric + 1.0 - impulsivity) / 2.0;
        double obsession0        = defaults.obsessionThreshold();
        ctx.base("obsessionThreshold", obsession0);
        double obsession = obsession0 + (conscientiousness - 0.5) * 0.15;
        ctx.mod(PersonalityFacet.IMPULSIVITY, impulsivity, "obsessionThreshold", obsession0, obsession);

        // Nolen-Hoeksema (1991): social isolation amplifies circular thinking
        double isolation   = (withdrawal + intimacyAvoidance) / 2.0;
        double rumination0 = defaults.ruminationThreshold();
        ctx.base("ruminationThreshold", rumination0);
        double rumination = rumination0 - (isolation - 0.5) * 0.15;
        ctx.mod(PersonalityFacet.WITHDRAWAL, withdrawal, "ruminationThreshold", rumination0, rumination);

        // Depressivity — Nolen-Hoeksema 1991: depressive rumination
        double depressivity = facetScore(facets, PersonalityFacet.DEPRESSIVITY, 0.5);
        double rum0 = rumination;
        rumination -= (depressivity - 0.5) * 0.1;
        // PROVENANCE(deriveRecurringThoughtConfig.ruminationThreshold.depressivity): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DEPRESSIVITY, depressivity, "ruminationThreshold", rum0, rumination);
        // Perseveration — Davis & Nolen-Hoeksema 2000 (WCST perseverative errors)
        double perseveration = facetScore(facets, PersonalityFacet.PERSEVERATION, 0.5);
        double fix1 = fixation;
        fixation -= (perseveration - 0.5) * 0.15;
        // PROVENANCE(deriveRecurringThoughtConfig.fixationThreshold.perseveration): published finding — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.PERSEVERATION, perseveration, "fixationThreshold", fix1, fixation);
        // Rigid Perfectionism — Xie 2019 meta (k=12 not checked, rumination)
        double rigidPerf = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
        fix1 = fixation;
        fixation -= (rigidPerf - 0.5) * 0.1;
        // PROVENANCE(deriveRecurringThoughtConfig.fixationThreshold.rigidPerfectionism): published finding — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rigidPerf, "fixationThreshold", fix1, fixation);
        // Separation Insecurity — design choice: attachment anxiety taken to lower the fixation threshold.
        double sepInsec = facetScore(facets, PersonalityFacet.SEPARATION_INSECURITY, 0.5);
        fix1 = fixation;
        fixation -= (sepInsec - 0.5) * 0.1;
        // PROVENANCE(deriveRecurringThoughtConfig.fixationThreshold.separationInsecurity): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.SEPARATION_INSECURITY, sepInsec, "fixationThreshold", fix1, fixation);

        // DeYoung (2015): open individuals shift attention more fluidly
        double openness       = (1.0 - withdrawal + 1.0 - suspiciousness + riskTaking) / 3.0;
        int    recurrenceDays = (int) Math.round(7.0 + (openness - 0.5) * 4.0);

        Map<String, Double> weights = new HashMap<>();
        if (anxiousness > 0.6) {
            weights.put("arousalTrajectory", 1.0 + (anxiousness - 0.5));
            weights.put("valence", 1.0 + (emotionalLability - 0.5));
        }
        if (conscientiousness > 0.6) {
            weights.put("attentionalCapture", 1.0 - (conscientiousness - 0.5) * 0.5);
        }

        fixation   = Math.max(0.1, fixation);
        obsession  = Math.max(fixation + 0.1, obsession);
        rumination = Math.max(obsession + 0.05, rumination);

        ctx.output("fixationThreshold", fixation);
        ctx.output("obsessionThreshold", obsession);
        ctx.output("ruminationThreshold", rumination);
        ctx.output("recurrenceDays", recurrenceDays);
        ctx.stageEnd();

        return new RecurringThoughtConfig(
                weights,
                fixation,
                obsession,
                rumination,
                java.time.Duration.ofDays(Math.max(3, recurrenceDays)),
                3);
    }


    static double derivePersonalityDominance(FormationPadSummary summary) {
        if (summary == null || summary.memoryCount() == 0 || summary.totalPositivePleasure() == 0.0) {
            return 0.5;
        }
        double ratio = summary.dominanceWeightedReward() / summary.totalPositivePleasure();
        return Math.clamp((ratio + 1.0) / 2.0, 0.0, 1.0);
    }

    static ExpressionStyleDefaults deriveExpressionStyles(List<PersonalityFacet> facets) {
        return deriveExpressionStyles(facets, Ctx.NOOP);
    }

    /**
     * Derives how the agent shows each character drive: one phrase per drive category, picked from combinations of
     * high and low facet scores.
     *
     * <p><b>Provenance:</b> unsourced — every rule in this stage; each carries its own PROVENANCE comment. The sources
     * the rules' comments cited before the removal are confirmed as bibliographic records only
     * (docs/research/2026-12-12-citation-audit-2.md, section 3); none of the claims made for them here was compared
     * with a text, so each is quoted as it stood, with that status. The cases per drive and their wording are this
     * code's own. Not yet searched with a browser (2026-12-13).
     *
     * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). Removed on
     * 2026-12-12 (B7) because the per-drive expression map had no reader, restored on 2026-12-13.
     */
    static ExpressionStyleDefaults deriveExpressionStyles(List<PersonalityFacet> facets, Ctx ctx) {
        if (facets == null || facets.isEmpty()) {return null;}
        ctx.stageStart("deriveExpressionStyles");

        double grandiosity      = facetScore(facets, PersonalityFacet.GRANDIOSITY, 0.5);
        double callousness      = facetScore(facets, PersonalityFacet.CALLOUSNESS, 0.5);
        double manipulativeness = facetScore(facets, PersonalityFacet.MANIPULATIVENESS, 0.5);
        double suspiciousness   = facetScore(facets, PersonalityFacet.SUSPICIOUSNESS, 0.5);
        double hostility        = facetScore(facets, PersonalityFacet.HOSTILITY, 0.5);
        double riskTaking       = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);

        ctx.base(PersonalityFacet.GRANDIOSITY, grandiosity);
        ctx.base(PersonalityFacet.CALLOUSNESS, callousness);
        ctx.base(PersonalityFacet.MANIPULATIVENESS, manipulativeness);
        ctx.base(PersonalityFacet.SUSPICIOUSNESS, suspiciousness);
        ctx.base(PersonalityFacet.HOSTILITY, hostility);
        ctx.base(PersonalityFacet.RISK_TAKING, riskTaking);

        var styles = new HashMap<String, String>();
        // Thresholds are symmetric about the 0.5 midpoint: high = score >= 0.7, low = score <= 0.3
        // (PersonalityFacet.isHigh/isLow); anything in between takes the "else" (moderate) branch.
        // Keys are character-drive categories (triumph, gloating, scheming, ...), not CAPS output categories.

        // PROVENANCE(deriveExpressionStyles.triumph.grandiosity+callousness): unsourced — how triumph is shown: high
        //   Grandiosity with high Callousness theatrical, with low Callousness expansive; low Grandiosity quiet.
        //   Cited before the removal: McAdams (2001), "Level 2 characteristic adaptations: same trait produces
        //   different behavioral signatures depending on co-occurring traits" — bibliographic record only (RGP 5(2)),
        //   claim not checked against the text (citation audit 2, section 3). Not yet searched with a browser
        //   (2026-12-13).
        if (isHigh(facets, PersonalityFacet.GRANDIOSITY) && isHigh(facets, PersonalityFacet.CALLOUSNESS)) {
            styles.put("triumph", "public, theatrical, needs audience to witness");
        } else if (isHigh(facets, PersonalityFacet.GRANDIOSITY) && isLow(facets, PersonalityFacet.CALLOUSNESS)) {
            styles.put("triumph", "expansive, generous, wants to share the glory");
        } else if (isLow(facets, PersonalityFacet.GRANDIOSITY)) {
            styles.put("triumph", "private, quiet satisfaction, deflects credit");
        } else {
            styles.put("triumph", "measured acknowledgment, neither deflecting nor amplifying");
        }

        // PROVENANCE(deriveExpressionStyles.gloating.grandiosity+callousness+manipulativeness): unsourced — how
        //   gloating is shown: all three high savouring; high Callousness without high Grandiosity cold; low
        //   Callousness suppressed.
        //   Cited before the removal: Paulhus & Williams (2002), "Dark Triad: convergence of narcissism, psychopathy,
        //   Machiavellianism predicts schadenfreude and dominance displays" — bibliographic record only (JRP 36(6)),
        //   claim not checked against the text (citation audit 2, section 3). Not yet searched with a browser
        //   (2026-12-13).
        if (isHigh(facets, PersonalityFacet.GRANDIOSITY) && isHigh(facets, PersonalityFacet.CALLOUSNESS)
            && isHigh(facets, PersonalityFacet.MANIPULATIVENESS)) {
            styles.put("gloating", "savoring, deliberate, wants the other to know");
        } else if (isHigh(facets, PersonalityFacet.CALLOUSNESS) && !isHigh(facets, PersonalityFacet.GRANDIOSITY)) {
            styles.put("gloating", "cold satisfaction, indifferent rather than triumphant");
        } else if (isLow(facets, PersonalityFacet.CALLOUSNESS)) {
            styles.put("gloating", "uncomfortable with others' misfortune, suppresses it");
        } else {
            styles.put("gloating", "notices but does not dwell, moves on quickly");
        }

        // PROVENANCE(deriveExpressionStyles.scheming.manipulativeness+suspiciousness): unsourced — how scheming is
        //   shown: high Manipulativeness with high Suspiciousness elaborate, with low Suspiciousness opportunistic;
        //   low Manipulativeness transparent.
        //   Cited before the removal: Mischel & Shoda (1995), "CAPS: if-then profiles predict situation-specific
        //   strategy selection" — the record is confirmed (Psych. Rev. 102(2), 246–268) and the 2026-11-29 audit has
        //   CAPS "supported as a model"; that the model gives this mapping was not checked. Not yet searched with a
        //   browser (2026-12-13).
        if (isHigh(facets, PersonalityFacet.MANIPULATIVENESS) && isHigh(facets, PersonalityFacet.SUSPICIOUSNESS)) {
            styles.put("scheming", "elaborate, multi-step, assumes others are doing the same");
        } else if (isHigh(facets, PersonalityFacet.MANIPULATIVENESS) && isLow(facets, PersonalityFacet.SUSPICIOUSNESS)) {
            styles.put("scheming", "opportunistic, charm-based, reads openings not threats");
        } else if (isLow(facets, PersonalityFacet.MANIPULATIVENESS)) {
            styles.put("scheming", "transparent, prefers direct negotiation");
        } else {
            styles.put("scheming", "pragmatic, considers angles but prefers straightforward approaches");
        }

        // PROVENANCE(deriveExpressionStyles.proving-worth.grandiosity+hostility): unsourced — how proving one's worth
        //   is shown: high Grandiosity with high Hostility combative, with low Hostility demonstrative; low
        //   Grandiosity quiet competence.
        //   Cited before the removal: Krueger et al. (2012), "AMPD: Grandiosity facet reflects both compensatory and
        //   genuine self-enhancement depending on co-occurring Negative Affectivity" — bibliographic record only
        //   (Psychol. Med. 42(9), 1879–1890, online 2011), claim not checked against the text (citation audit 2,
        //   section 3). Not yet searched with a browser (2026-12-13).
        if (isHigh(facets, PersonalityFacet.GRANDIOSITY) && isHigh(facets, PersonalityFacet.HOSTILITY)) {
            styles.put("proving-worth", "combative, proving through dominance and comparison");
        } else if (isHigh(facets, PersonalityFacet.GRANDIOSITY) && isLow(facets, PersonalityFacet.HOSTILITY)) {
            styles.put("proving-worth", "demonstrative, seeking admiration through competence display");
        } else if (isLow(facets, PersonalityFacet.GRANDIOSITY)) {
            styles.put("proving-worth", "quiet competence, lets work speak, uncomfortable with praise");
        } else {
            styles.put("proving-worth", "balanced, acknowledges contributions without seeking spotlight");
        }

        // PROVENANCE(deriveExpressionStyles.gallantry.callousness+suspiciousness): unsourced — how gallantry is shown:
        //   low Callousness with low Suspiciousness genuine, with high Suspiciousness cautious; high Callousness
        //   instrumental.
        //   Cited before the removal: Costa & McCrae (1992), "FFM: high Agreeableness (low AMPD Antagonism) predicts
        //   prosocial helping motivated by empathic concern vs. reciprocity expectations" — bibliographic record only
        //   (OpenAlex book record "Revised NEO Personality Inventory (NEO PI-R) and NEO Five-Factor Inventory
        //   (NEO-FFI)", 1992), claim not checked against the text (citation audit 2, sections 3 and 9). Not yet
        //   searched with a browser (2026-12-13).
        if (isLow(facets, PersonalityFacet.CALLOUSNESS) && isLow(facets, PersonalityFacet.SUSPICIOUSNESS)) {
            styles.put("gallantry", "genuine, protective, feels others' vulnerability");
        } else if (isLow(facets, PersonalityFacet.CALLOUSNESS) && isHigh(facets, PersonalityFacet.SUSPICIOUSNESS)) {
            styles.put("gallantry", "cautious protectiveness, helps but watches for betrayal");
        } else if (isHigh(facets, PersonalityFacet.CALLOUSNESS)) {
            styles.put("gallantry", "instrumental, helps when it serves a purpose");
        } else {
            styles.put("gallantry", "willing to help when asked, neither driven nor reluctant");
        }

        // PROVENANCE(deriveExpressionStyles.distrust.suspiciousness+hostility): unsourced — how distrust is shown: high
        //   Suspiciousness with high Hostility aggressive vigilance, with low Hostility watchful withdrawal; low
        //   Suspiciousness trusting.
        //   Cited before the removal: Krueger et al. (2012), "Suspiciousness loads on both Detachment and
        //   Psychoticism, co-occurring Hostility shifts from avoidant vigilance to aggressive preemption" —
        //   bibliographic record only (Psychol. Med. 42(9), 1879–1890, online 2011), claim not checked against the
        //   text (citation audit 2, section 3). Not yet searched with a browser (2026-12-13).
        if (isHigh(facets, PersonalityFacet.SUSPICIOUSNESS) && isHigh(facets, PersonalityFacet.HOSTILITY)) {
            styles.put("distrust", "aggressive vigilance, reads threats into neutral behavior");
        } else if (isHigh(facets, PersonalityFacet.SUSPICIOUSNESS) && isLow(facets, PersonalityFacet.HOSTILITY)) {
            styles.put("distrust", "watchful withdrawal, avoids rather than confronts");
        } else if (isLow(facets, PersonalityFacet.SUSPICIOUSNESS)) {
            styles.put("distrust", "trusts by default, slow to suspect");
        } else {
            styles.put("distrust", "measured caution, verifies then trusts");
        }

        // PROVENANCE(deriveExpressionStyles.territorial.hostility+riskTaking): unsourced — how territory is defended:
        //   high Hostility with high Risk Taking pre-emptive, with low Risk Taking reactive; low Hostility shares
        //   space.
        //   Cited before the removal: Patrick et al. (2009), "Triarchic: boldness + meanness interaction determines
        //   whether resource defense is proactive or reactive" — bibliographic record only (Patrick, Fowles &
        //   Krueger 2009, Dev. Psychopathol. 21(3)), claim not checked against the text (citation audit 2,
        //   section 3). Not yet searched with a browser (2026-12-13).
        if (isHigh(facets, PersonalityFacet.HOSTILITY) && isHigh(facets, PersonalityFacet.RISK_TAKING)) {
            styles.put("territorial", "aggressive, preemptive, expands boundaries");
        } else if (isHigh(facets, PersonalityFacet.HOSTILITY) && isLow(facets, PersonalityFacet.RISK_TAKING)) {
            styles.put("territorial", "defensive, reactive, guards existing ground");
        } else if (isLow(facets, PersonalityFacet.HOSTILITY)) {
            styles.put("territorial", "shares space easily, low boundary sensitivity");
        } else {
            styles.put("territorial", "maintains clear boundaries without rigidity");
        }

        ctx.output("stylesResolved", styles.size());
        ctx.stageEnd();

        return styles.isEmpty() ? null : new ExpressionStyleDefaults(styles);
    }


    private static final Map<String, Double> RULE_FOLLOWING_NUMERIC = Map.of(
            "strict", 0.8, "principled", 0.5, "flexible", 0.2
    );

    /**
     * Derives personality-modulated search budget from PID-5 facets and
     * disposition axes. Directions follow the cited findings; every number is a design choice.
     * <p>
     * Breadth ← connectiveBias + Risk Taking (DeYoung 2015; the Big Five and divergent thinking meta-analysis of
     * Grajzel, Acar &amp; Singer 2023 concerns the Big Five, so using it for Risk Taking is a design choice; its
     * pooled correlation was not checked).
     * Laterality ← low Withdrawal + low Intimacy Avoidance + low Suspiciousness (DeYoung 2015).
     * Depth ← ruleFollowing + low Impulsivity (Krueger et al. 2012 PID-5 dimensional alignment).
     * Convergence ← ruleFollowing modulated by Anxiousness + Emotional Lability (ruminators perseverate more:
     * Davis &amp; Nolen-Hoeksema 2000; the mapping and every number are design choices).
     */
    static SearchBudgetConfig deriveSearchBudgetDefaults(
            List<PersonalityFacet> facets, DispositionAxes axes, double connectiveBias) {
        return deriveSearchBudgetDefaults(facets, axes, connectiveBias, Ctx.NOOP);
    }

    static SearchBudgetConfig deriveSearchBudgetDefaults(
            List<PersonalityFacet> facets, DispositionAxes axes, double connectiveBias, Ctx ctx) {
        axes = canon(axes);
        if (facets == null || facets.isEmpty()) {return null;}
        ctx.stageStart("deriveSearchBudgetDefaults");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveSearchBudgetDefaults.breadthSteepness.connectiveBias): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.breadthMidpoint.connectiveBias): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityMidpoint.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.depthMidpoint.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceMidpoint.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.pathologicalThreshold.emotionalLability): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.extremePeak.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.extremePeak.emotionalLability): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.depthPeak.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.convergencePeak.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.breadthPeak.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityPeak.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.amplificationThreshold.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.depthDecay.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceDecay.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.depthDecay.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceDecay.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.breadthDecay.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityDecay.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityDecay.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.depthAmplification.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.depthAmplification.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.breadthAmplification.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityAmplification.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceAmplification.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceAmplification.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.fatigueDepth.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.fatigueBreadth.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.fatigueLat.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.fatigueLat.impulsivity): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.fatigueConv.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveSearchBudgetDefaults.fatigueConv.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml

        var defaults = SearchBudgetConfig.defaults();

        double riskTaking        = facetScore(facets, PersonalityFacet.RISK_TAKING, 0.5);
        double impulsivity       = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
        double withdrawal        = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
        double intimacyAvoidance = facetScore(facets, PersonalityFacet.INTIMACY_AVOIDANCE, 0.5);
        double suspiciousness    = facetScore(facets, PersonalityFacet.SUSPICIOUSNESS, 0.5);
        double anxiousness       = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);
        double emotionalLability = facetScore(facets, PersonalityFacet.EMOTIONAL_LABILITY, 0.5);

        double ruleFollowingNumeric = axes != null
                                      ? RULE_FOLLOWING_NUMERIC.getOrDefault(lower(axes.ruleFollowing()), 0.5) : 0.5;

        double breadthSteepness0 = defaults.breadthSteepness();
        ctx.base("breadthSteepness", breadthSteepness0);
        double breadthSteepness = breadthSteepness0 + (connectiveBias - 0.5) * 4.0 + (riskTaking - 0.5) * 2.0;
        // PROVENANCE(deriveSearchBudgetDefaults.breadthSteepness.riskTaking): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.RISK_TAKING, riskTaking, "breadthSteepness", breadthSteepness0, breadthSteepness);

        double breadthMidpoint0 = defaults.breadthMidpoint();
        double breadthMidpoint  = breadthMidpoint0 - (connectiveBias - 0.5) * 0.2;

        double openness            = (1.0 - withdrawal + 1.0 - intimacyAvoidance + 1.0 - suspiciousness) / 3.0;
        double lateralityMidpoint0 = defaults.lateralityMidpoint();
        ctx.base("lateralityMidpoint", lateralityMidpoint0);
        double lateralityMidpoint = lateralityMidpoint0 - (openness - 0.5) * 0.3;
        ctx.mod(PersonalityFacet.WITHDRAWAL, withdrawal, "lateralityMidpoint", lateralityMidpoint0, lateralityMidpoint);

        double conscientiousness = (ruleFollowingNumeric + 1.0 - impulsivity) / 2.0;
        double depthMidpoint0    = defaults.depthMidpoint();
        ctx.base("depthMidpoint", depthMidpoint0);
        double depthMidpoint = depthMidpoint0 - (conscientiousness - 0.5) * 0.3;
        ctx.mod(PersonalityFacet.IMPULSIVITY, impulsivity, "depthMidpoint", depthMidpoint0, depthMidpoint);

        double convergenceMidpoint0 = defaults.convergenceMidpoint();
        double convergenceMidpoint  = convergenceMidpoint0 - (conscientiousness - 0.5) * 0.2;

        double pathologicalThreshold0 = defaults.pathologicalThreshold();
        ctx.base("pathologicalThreshold", pathologicalThreshold0);
        double pathologicalThreshold = pathologicalThreshold0
                                       - (anxiousness - 0.5) * 0.6
                                       - (emotionalLability - 0.5) * 0.4;
        pathologicalThreshold = Math.max(0.5, pathologicalThreshold);
        // PROVENANCE(deriveSearchBudgetDefaults.pathologicalThreshold.anxiousness): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.ANXIOUSNESS, anxiousness, "pathologicalThreshold", pathologicalThreshold0, pathologicalThreshold);

        // Each parameter is logistic in intensity, so a LOWER midpoint means MORE of that parameter.
        // "Reduces X" below is therefore midpoint +=, and "increases X" is midpoint -=.
        // Anhedonia — reduced effort for reward in conditions with amotivation (Pillny et al. 2026 meta-analysis; g = -0.28
        // is its figure for major depression). Applying it to Anhedonia, and the size, are design choices.
        double anhedonia = facetScore(facets, PersonalityFacet.ANHEDONIA, 0.5);
        double dm0 = depthMidpoint; depthMidpoint += (anhedonia - 0.5) * 0.15;
        // PROVENANCE(deriveSearchBudgetDefaults.depthMidpoint.anhedonia): published finding — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.ANHEDONIA, anhedonia, "depthMidpoint", dm0, depthMidpoint);
        // Perseveration — Chamberlain 2006: set-shifting failure
        double perseveration = facetScore(facets, PersonalityFacet.PERSEVERATION, 0.5);
        double lm0 = lateralityMidpoint; lateralityMidpoint += (perseveration - 0.5) * 0.15;
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityMidpoint.perseveration): contested — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.PERSEVERATION, perseveration, "lateralityMidpoint", lm0, lateralityMidpoint);
        double cm0 = convergenceMidpoint; convergenceMidpoint -= (perseveration - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceMidpoint.perseveration): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.PERSEVERATION, perseveration, "convergenceMidpoint", cm0, convergenceMidpoint);
        // Rigid Perfectionism — design choice: perfectionism taken to lower cognitive flexibility.
        double rigidPerf = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
        cm0 = convergenceMidpoint; convergenceMidpoint -= (rigidPerf - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.convergenceMidpoint.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rigidPerf, "convergenceMidpoint", cm0, convergenceMidpoint);
        lm0 = lateralityMidpoint; lateralityMidpoint += (rigidPerf - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityMidpoint.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rigidPerf, "lateralityMidpoint", lm0, lateralityMidpoint);
        // Distractibility — Esterman 2014: sustained attention fluctuations
        double distractibility = facetScore(facets, PersonalityFacet.DISTRACTIBILITY, 0.5);
        dm0 = depthMidpoint; depthMidpoint += (distractibility - 0.5) * 0.15;
        // PROVENANCE(deriveSearchBudgetDefaults.depthMidpoint.distractibility): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DISTRACTIBILITY, distractibility, "depthMidpoint", dm0, depthMidpoint);
        double bs0 = breadthSteepness; breadthSteepness += (distractibility - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.breadthSteepness.distractibility): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DISTRACTIBILITY, distractibility, "breadthSteepness", bs0, breadthSteepness);
        // Eccentricity — Carson 2003 (latent inhibition); Wang 2018 (overinclusion)
        double eccentricity = facetScore(facets, PersonalityFacet.ECCENTRICITY, 0.5);
        lm0 = lateralityMidpoint; lateralityMidpoint -= (eccentricity - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityMidpoint.eccentricity): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.ECCENTRICITY, eccentricity, "lateralityMidpoint", lm0, lateralityMidpoint);
        bs0 = breadthSteepness; breadthSteepness += (eccentricity - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.breadthSteepness.eccentricity): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.ECCENTRICITY, eccentricity, "breadthSteepness", bs0, breadthSteepness);
        // Deceitfulness — Bereczkei 2014/2017 (Machiavellian cognitive flexibility)
        double deceitfulness = facetScore(facets, PersonalityFacet.DECEITFULNESS, 0.5);
        lm0 = lateralityMidpoint; lateralityMidpoint -= (deceitfulness - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.lateralityMidpoint.deceitfulness): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DECEITFULNESS, deceitfulness, "lateralityMidpoint", lm0, lateralityMidpoint);
        dm0 = depthMidpoint; depthMidpoint -= (deceitfulness - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.depthMidpoint.deceitfulness): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DECEITFULNESS, deceitfulness, "depthMidpoint", dm0, depthMidpoint);
        // Cognitive Perceptual Dysregulation — Guralnik 2000 (DPD attention deficits)
        double cogDys = facetScore(facets, PersonalityFacet.COGNITIVE_PERCEPTUAL_DYSREGULATION, 0.5);
        dm0 = depthMidpoint; depthMidpoint += (cogDys - 0.5) * 0.1;
        // PROVENANCE(deriveSearchBudgetDefaults.depthMidpoint.cognitivePerceptualDysregulation): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.COGNITIVE_PERCEPTUAL_DYSREGULATION, cogDys, "depthMidpoint", dm0, depthMidpoint);

        var channelModulation = deriveChannelModulationDefaults(facets, axes);

        double extremePeak = 0.85 - (anxiousness - 0.5) * 0.3 - (emotionalLability - 0.5) * 0.2;
        extremePeak = Math.max(0.5, Math.min(0.95, extremePeak));

        double depthPeak       = clampPeak(extremePeak - 0.05 + conscientiousness * 0.1);
        double breadthPeak     = clampPeak(extremePeak + openness * 0.05);
        double lateralityPeak  = clampPeak(extremePeak - 0.1 + openness * 0.08);
        double convergencePeak = clampPeak(extremePeak + conscientiousness * 0.08);

        double depthDecay               = Math.max(0, (anxiousness - 0.3) * 2.0 - conscientiousness * 1.5);
        double breadthDecay             = 1.0 + (1.0 - openness) * 2.0;
        double lateralityDecay          = 1.5 + (1.0 - openness) * 1.5 + impulsivity * 1.0;
        double convergenceDecay         = Math.max(0, anxiousness * 1.5 - conscientiousness * 1.0);
        double depthAmplification       = conscientiousness * 1.0 - anxiousness * 0.5;
        double breadthAmplification     = -(1.0 - openness) * 1.5;
        double lateralityAmplification  = -(1.0 - openness) * 1.2;
        double convergenceAmplification = -(anxiousness * 2.0 - conscientiousness * 0.8);
        double amplificationThreshold   = clampPeak(extremePeak - conscientiousness * 0.1);
        var extremeInteraction = new ExtremeInteractionConfig(depthDecay, breadthDecay,
                                                              lateralityDecay, convergenceDecay, depthAmplification, breadthAmplification,
                                                              lateralityAmplification, convergenceAmplification,
                                                              depthPeak, breadthPeak, lateralityPeak, convergencePeak,
                                                              amplificationThreshold);

        double fatigueDepth   = Math.min(0.0, -0.08 * (1.0 - conscientiousness));
        double fatigueBreadth = -(0.15 + (1.0 - openness) * 0.15);
        double fatigueLat     = -(0.1 + (1.0 - openness) * 0.1) + impulsivity * 0.15;
        double fatigueConv    = conscientiousness * 0.2 - anxiousness * 0.15;
        var    fatigueEffects = new SearchFatigueEffects(fatigueDepth, fatigueBreadth, fatigueLat, fatigueConv);

        ctx.output("breadthSteepness", Math.max(1.0, breadthSteepness));
        ctx.output("breadthMidpoint", clamp01(breadthMidpoint));
        ctx.output("lateralityMidpoint", clamp01(lateralityMidpoint));
        ctx.output("depthMidpoint", clamp01(depthMidpoint));
        ctx.output("convergenceMidpoint", clamp01(convergenceMidpoint));
        ctx.output("pathologicalThreshold", pathologicalThreshold);
        ctx.output("extremePeak", extremePeak);
        ctx.stageEnd();

        return new SearchBudgetConfig(
                Math.max(1.0, breadthSteepness),
                clamp01(breadthMidpoint),
                defaults.lateralitySteepness(),
                clamp01(lateralityMidpoint),
                defaults.lateralityThreatFloor(),
                defaults.depthSteepness(),
                clamp01(depthMidpoint),
                defaults.convergenceSteepness(),
                clamp01(convergenceMidpoint),
                pathologicalThreshold,
                channelModulation,
                extremePeak,
                extremeInteraction,
                fatigueEffects);
    }


    static CognitiveResourcePoolConfig derivePoolConfig(List<PersonalityFacet> facets, DispositionAxes axes) {
        return derivePoolConfig(facets, axes, Ctx.NOOP);
    }

    static CognitiveResourcePoolConfig derivePoolConfig(List<PersonalityFacet> facets, DispositionAxes axes, Ctx ctx) {
        axes = canon(axes);
        if (facets == null || facets.isEmpty()) {return null;}
        ctx.stageStart("derivePoolConfig");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(derivePoolConfig.maxEffort.conscientiousnessComposite): published finding — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(derivePoolConfig.recoveryRate.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        double impulsivity = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
        double ruleFollowingNumeric = axes != null
                                      ? RULE_FOLLOWING_NUMERIC.getOrDefault(lower(axes.ruleFollowing()), 0.5) : 0.5;
        double conscientiousness = (ruleFollowingNumeric + 1.0 - impulsivity) / 2.0;
        ctx.base("conscientiousness", conscientiousness);
        int    maxEffort    = (int) (6 + conscientiousness * 8);
        double recoveryRate = 0.3 + conscientiousness * 0.4;
        // The journal entry is Impulsivity's own effect: the value with Impulsivity at its midpoint, then with it.
        int maxEffortAtMidpoint = (int) (6 + (ruleFollowingNumeric + 1.0 - 0.5) / 2.0 * 8);
        ctx.mod(PersonalityFacet.IMPULSIVITY, impulsivity, "maxEffort", maxEffortAtMidpoint, maxEffort);
        // Anhedonia — aberrant effort-based reward dynamics (Wen et al. 2024, Cerebral Cortex, nonclinical sample)
        double an = facetScore(facets, PersonalityFacet.ANHEDONIA, 0.5);
        double me0 = maxEffort; maxEffort -= (int) Math.round((an - 0.5) * 3.0);
        // PROVENANCE(derivePoolConfig.maxEffort.anhedonia): published finding — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.ANHEDONIA, an, "maxEffort", me0, maxEffort);
        // Depressivity — less effort for reward in major depression (Pillny et al. 2026 meta-analysis, g = -0.28); size is a design choice
        double dp = facetScore(facets, PersonalityFacet.DEPRESSIVITY, 0.5);
        me0 = maxEffort; maxEffort -= (int) Math.round((dp - 0.5) * 2.0);
        // PROVENANCE(derivePoolConfig.maxEffort.depressivity): published finding — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DEPRESSIVITY, dp, "maxEffort", me0, maxEffort);
        // Rigid Perfectionism — Philp 2012: overcommitment mediation
        double rp = facetScore(facets, PersonalityFacet.RIGID_PERFECTIONISM, 0.5);
        me0 = maxEffort; maxEffort += (int) Math.round((rp - 0.5) * 3.0);
        // PROVENANCE(derivePoolConfig.maxEffort.rigidPerfectionism): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.RIGID_PERFECTIONISM, rp, "maxEffort", me0, maxEffort);
        // Distractibility — Esterman & Rothlein 2019
        double dt = facetScore(facets, PersonalityFacet.DISTRACTIBILITY, 0.5);
        me0 = maxEffort; maxEffort -= (int) Math.round((dt - 0.5) * 2.0);
        // PROVENANCE(derivePoolConfig.maxEffort.distractibility): unsourced — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.DISTRACTIBILITY, dt, "maxEffort", me0, maxEffort);
        // Irresponsibility — Crede 2017 meta (N=66,807)
        double ir = facetScore(facets, PersonalityFacet.IRRESPONSIBILITY, 0.5);
        me0 = maxEffort; maxEffort -= (int) Math.round((ir - 0.5) * 3.0);
        // PROVENANCE(derivePoolConfig.maxEffort.irresponsibility): published finding — register entry in docs/research/provenance-register.yaml
        ctx.mod(PersonalityFacet.IRRESPONSIBILITY, ir, "maxEffort", me0, maxEffort);
        maxEffort = Math.max(3, maxEffort);
        ctx.output("maxEffort", maxEffort);
        ctx.output("recoveryRate", recoveryRate);
        ctx.stageEnd();
        return new CognitiveResourcePoolConfig(maxEffort, recoveryRate);
    }


    // Design choice (no source): facet composites standing in for openness/conscientiousness shift the curiosity
    // channel modulation. Additive form, not the multiplier form; reported for the owner.
    private static ChannelModulationConfig deriveChannelModulationDefaults(
            List<PersonalityFacet> facets, DispositionAxes axes) {
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveChannelModulationDefaults.specificDepthBoost.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.specificBreadthPenalty.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.highComprehensionConvergenceBoost.conscientiousnessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.diversiveBreadthBoost.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.diversiveLateralityBoost.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.diversiveConvergencePenalty.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.lowComprehensionLateralityBoost.opennessComposite): unsourced — register entry in docs/research/provenance-register.yaml
        // PROVENANCE(deriveChannelModulationDefaults.deprivationConvergenceBoost.anxiousness): contested — register entry in docs/research/provenance-register.yaml
        axes = canon(axes);
        double withdrawal = facetScore(facets, PersonalityFacet.WITHDRAWAL, 0.5);
        double intimacyAvoidance = facetScore(facets, PersonalityFacet.INTIMACY_AVOIDANCE, 0.5);
        double suspiciousness = facetScore(facets, PersonalityFacet.SUSPICIOUSNESS, 0.5);
        double impulsivity = facetScore(facets, PersonalityFacet.IMPULSIVITY, 0.5);
        double anxiousness = facetScore(facets, PersonalityFacet.ANXIOUSNESS, 0.5);

        double ruleFollowingNumeric = axes != null
                ? RULE_FOLLOWING_NUMERIC.getOrDefault(lower(axes.ruleFollowing()), 0.5) : 0.5;

        double openness = (1.0 - withdrawal + 1.0 - intimacyAvoidance + 1.0 - suspiciousness) / 3.0;
        double conscientiousness = (ruleFollowingNumeric + 1.0 - impulsivity) / 2.0;

        var d = ChannelModulationConfig.defaults();
        return new ChannelModulationConfig(
                d.specificDepthBoost() + (conscientiousness - 0.5) * 0.08,
                d.specificBreadthPenalty() + (conscientiousness - 0.5) * 0.06,
                d.diversiveBreadthBoost() + (openness - 0.5) * 0.10,
                d.diversiveLateralityBoost() + (openness - 0.5) * 0.08,
                d.diversiveConvergencePenalty() + (openness - 0.5) * 0.06,
                d.deprivationConvergenceBoost() + (anxiousness - 0.5) * 0.08,
                d.lowComprehensionLateralityBoost() + (openness - 0.5) * 0.08,
                d.highComprehensionConvergenceBoost() + (conscientiousness - 0.5) * 0.08);
    }

    static double deriveBeliefResistanceFactor(List<PersonalityFacet> facets) {
        return deriveBeliefResistanceFactor(facets, Ctx.NOOP);
    }

    static double deriveBeliefResistanceFactor(List<PersonalityFacet> facets, Ctx ctx) {
        ctx.stageStart("deriveBeliefResistanceFactor");
        // Terms of this stage that are not on one line of their own below (axis maps, composites, function tables):
        // PROVENANCE(deriveBeliefResistanceFactor.beliefResistanceFactor.base): engineering choice — register entry in docs/research/provenance-register.yaml
        // Rigid Perfectionism — published finding (direction only) for lower cognitive flexibility (Akkuş Çutuk 2020,
        //   abstract); mapping that to belief resistance is a design choice.
        // Perseveration — design choice.
        // Suspiciousness — published finding (direction only): impaired belief revision goes with persecutory ideation
        //   (Bronstein et al. 2019, abstract). Magnitudes are design choices. The clamp [0.1, 0.6] is not the multiplier
        //   form (0.3 × [0.5, 1.5] = [0.15, 0.45]); reported for the owner, not changed.
        double value = 0.3;
        // PROVENANCE(deriveBeliefResistanceFactor.beliefResistanceFactor.rigidPerfectionism): published finding — register entry in docs/research/provenance-register.yaml
        value = term(ctx, facets, PersonalityFacet.RIGID_PERFECTIONISM, +0.4, "beliefResistanceFactor", value);
        // PROVENANCE(deriveBeliefResistanceFactor.beliefResistanceFactor.perseveration): unsourced — register entry in docs/research/provenance-register.yaml
        value = term(ctx, facets, PersonalityFacet.PERSEVERATION,       +0.3, "beliefResistanceFactor", value);
        // PROVENANCE(deriveBeliefResistanceFactor.beliefResistanceFactor.suspiciousness): contested — register entry in docs/research/provenance-register.yaml
        value = term(ctx, facets, PersonalityFacet.SUSPICIOUSNESS,      +0.2, "beliefResistanceFactor", value);
        return Math.max(0.1, Math.min(0.6, value));
    }

    private static double facetScore(List<PersonalityFacet> facets, String name, double defaultValue) {
        return facets.stream().filter(f -> name.equals(f.facet())).findFirst()
                .map(PersonalityFacet::score).orElse(defaultValue);
    }

    /** The plain mean of those named facets the character states; one that is not stated has no say in it. */
    private static double meanOfStated(List<PersonalityFacet> facets, double whenNone, String... names) {
        return Arrays.stream(names)
                .flatMap(name -> facets.stream().filter(f -> name.equals(f.facet())).limit(1))
                .mapToDouble(PersonalityFacet::score).average().orElse(whenNone);
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static double clampPeak(double value) {
        return Math.max(0.5, Math.min(0.95, value));
    }


    private static boolean isHigh(List<PersonalityFacet> facets, String name) {
        return facets.stream().filter(f -> name.equals(f.facet())).findFirst()
                .map(PersonalityFacet::isHigh).orElse(false);
    }

    private static boolean isLow(List<PersonalityFacet> facets, String name) {
        return facets.stream().filter(f -> name.equals(f.facet())).findFirst()
                .map(PersonalityFacet::isLow).orElse(false);
    }


    private static String lower(String s) {
        return s != null ? s.toLowerCase() : "";
    }
}
