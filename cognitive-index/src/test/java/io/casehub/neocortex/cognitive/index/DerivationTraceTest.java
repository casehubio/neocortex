package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.observability.DerivationTrace;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DerivationTraceTest {

    private static final DispositionAxes DEFAULT_AXES =
            new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising");

    private static final List<WeightedTerm> BALANCED_PROFILE = List.of(
            new WeightedTerm("ni", 0.3), new WeightedTerm("te", 0.25),
            new WeightedTerm("fi", 0.25), new WeightedTerm("se", 0.2));

    @Test
    void journal_capturesPipelineStartAndComplete() {
        var facets = List.of(new PersonalityFacet(PersonalityFacet.RISK_TAKING, 0.8, "test"));
        var descriptor = new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                                            List.of(), null, facets);
        var trace = new DerivationTrace();
        CognitiveDerivationEngine.derive(descriptor, trace);

        assertThat(trace.entries().getFirst()).isInstanceOf(DerivationTrace.PipelineStarted.class);
        assertThat(trace.entries().getLast()).isInstanceOf(DerivationTrace.PipelineCompleted.class);
    }

    @Test
    void journal_capturesFullStageComputations() {
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.9, "test"),
                new PersonalityFacet(PersonalityFacet.CALLOUSNESS, 0.8, "test"));
        var descriptor = new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                                            List.of("investigate"), null, facets);
        var trace = new DerivationTrace();
        CognitiveDerivationEngine.derive(descriptor, trace);

        var stages = trace.stages();
        assertThat(stages).isNotEmpty();

        var capacityStage = trace.stagesFor("deriveCapacity");
        assertThat(capacityStage).hasSize(1);
        var cap = capacityStage.getFirst();
        assertThat(cap.baseValues()).containsKey("workingMemorySpan");
        assertThat(cap.finalValues()).containsKey("workingMemorySpan");
        assertThat(cap.facetEffects()).isNotEmpty();
        assertThat(cap.facetEffects().stream().anyMatch(e -> "workingMemorySpan".equals(e.field()))).isTrue();
    }

    @Test
    void journal_capturesBaseAndFinalValues() {
        var facets = List.of(new PersonalityFacet(PersonalityFacet.WITHDRAWAL, 0.9, "test"));
        var descriptor = new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                                            List.of(), null, facets);
        var trace = new DerivationTrace();
        CognitiveDerivationEngine.derive(descriptor, trace);

        var    graphStage = trace.stagesFor("deriveGraphStructure").getFirst();
        double baseCB     = graphStage.baseValues().get("connectiveBias");
        double finalCB    = graphStage.finalValues().get("connectiveBias");
        assertThat(finalCB).isLessThan(baseCB);
    }

    @Test
    void journal_capturesDataFlows() {
        var facets = List.of(new PersonalityFacet(PersonalityFacet.WITHDRAWAL, 0.5, "test"));
        var descriptor = new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                                            List.of(), null, facets);
        var trace = new DerivationTrace();
        CognitiveDerivationEngine.derive(descriptor, trace);

        var flows = trace.flows();
        assertThat(flows.stream().anyMatch(f ->
                                                   "deriveGraphStructure".equals(f.sourceMethod()) &&
                                                   "deriveSearchBudgetDefaults".equals(f.targetMethod()) &&
                                                   "connectiveBias".equals(f.sourceField()))).isTrue();
    }

    @Test
    void journal_queryByFacet() {
        var facets = List.of(
                new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.9, "test"),
                new PersonalityFacet(PersonalityFacet.CALLOUSNESS, 0.8, "test"));
        var descriptor = new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                                            List.of(), null, facets);
        var trace = new DerivationTrace();
        CognitiveDerivationEngine.derive(descriptor, trace);

        var impulsivityEffects = trace.effectsOf(PersonalityFacet.IMPULSIVITY);
        assertThat(impulsivityEffects).isNotEmpty();
        assertThat(impulsivityEffects.stream().anyMatch(e -> e.delta() != 0.0)).isTrue();
    }

    @Test
    void journal_filterByStage() {
        var facets = List.of(new PersonalityFacet(PersonalityFacet.RISK_TAKING, 0.8, "test"));
        var descriptor = new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                                            List.of(), null, facets);
        var filtered = new DerivationTrace(method -> "deriveMoodBaseline".equals(method));
        CognitiveDerivationEngine.derive(descriptor, filtered);

        assertThat(filtered.stages()).hasSize(1);
        assertThat(filtered.stages().getFirst().method()).isEqualTo("deriveMoodBaseline");
    }

    @Test
    void journal_noFacetsMeansNoEffects() {
        var descriptor = DescriptorView.of("no-facets", DEFAULT_AXES, BALANCED_PROFILE, List.of());
        var trace      = new DerivationTrace();
        CognitiveDerivationEngine.derive(descriptor, trace);

        assertThat(trace.allFacetEffects()).isEmpty();
        assertThat(trace.stages()).isNotEmpty();
    }

    /**
     * A journalled facet effect runs from the value with that facet at its midpoint to the value with it, so
     * its delta is the facet's own contribution.
     */
    @Test
    void journal_impulsivitysEffectOnMaxEffortStartsFromTheValueAtItsMidpoint() {
        var trace = new DerivationTrace();
        var impulsive = CognitiveDerivationEngine.derive(new DescriptorView("traced-agent", DEFAULT_AXES, BALANCED_PROFILE,
                List.of(), null, List.of(new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.9, "test"))), trace);
        var atMidpoint = CognitiveDerivationEngine.derive(new DescriptorView("midpoint-agent", DEFAULT_AXES, BALANCED_PROFILE,
                List.of(), null, List.of(new PersonalityFacet(PersonalityFacet.IMPULSIVITY, 0.5, "test"))));
        int with = impulsive.cognitiveResourcePoolConfig().maxEffort();
        int without = atMidpoint.cognitiveResourcePoolConfig().maxEffort();
        assertThat(with).as("high Impulsivity lowers the effort ceiling").isLessThan(without);

        var effects = trace.effectsIn("derivePoolConfig").stream()
                .filter(e -> PersonalityFacet.IMPULSIVITY.equals(e.facet()) && "maxEffort".equals(e.field())).toList();
        assertThat(effects).hasSize(1);
        assertThat(effects.getFirst().before()).as("before: the ceiling with Impulsivity at its midpoint").isEqualTo(without);
        assertThat(effects.getFirst().after()).as("after: the ceiling with it").isEqualTo(with);
    }
}
