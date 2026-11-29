package io.casehub.neocortex.cognition;

import io.casehub.neocortex.cognition.appraisal.SalienceStrategy;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import io.casehub.neocortex.cognition.salience.EntityAwareSalienceStrategy;
import java.util.Set;

class CognitionDefaultBeansTest {

    @SuppressWarnings("unchecked")
    private static <T> Instance<T> resolvable() {
        Instance<T> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(true);
        when(instance.get()).thenReturn(null);
        return instance;
    }

    @SuppressWarnings("unchecked")
    private static <T> Instance<T> resolvable(T value) {
        Instance<T> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(true);
        when(instance.get()).thenReturn(value);
        return instance;
    }

    @SuppressWarnings("unchecked")
    private static <T> Instance<T> unresolvable() {
        Instance<T> instance = mock(Instance.class);
        when(instance.isResolvable()).thenReturn(false);
        return instance;
    }

    @Test
    void salienceStrategyWrapsWithEntityAwareWhenMindMapStoreAvailable() {
        var              beans    = new CognitionDefaultBeans();
        SalienceStrategy strategy = beans.salienceStrategy(resolvable());
        assertThat(strategy).isInstanceOf(EntityAwareSalienceStrategy.class);
    }

    @Test
    void salienceStrategyWrapsNoOpWhenMindMapStoreUnavailable() {
        var              beans    = new CognitionDefaultBeans();
        SalienceStrategy strategy = beans.salienceStrategy(unresolvable());
        assertThat(strategy).isInstanceOf(EntityAwareSalienceStrategy.class);
    }

    @Test
    void temporalFocusIsEmptyWithoutATemporalIndex() {
        var beans        = new CognitionDefaultBeans();
        var orchestrator = beans.temporalFocusOrchestrator(unresolvable(), unresolvable(), java.time.Clock.systemUTC());
        orchestrator.tick("agent", "tenant", Set.of());
        assertThat(orchestrator.lastFocus("agent", "tenant")).isEmpty();
    }

    @Test
    void reflectionRetrievalIsEmptyWithoutAMemoryStore() {
        var beans        = new CognitionDefaultBeans();
        var orchestrator = beans.reflectionRetrievalOrchestrator(unresolvable());
        orchestrator.tick("agent", "tenant");
        assertThat(orchestrator.lastReflections("agent", "tenant")).isEmpty();
    }

    @Test
    void reflectionRetrievalReadsTheStoreWhenOneExists() {
        var beans = new CognitionDefaultBeans();
        var store = mock(io.casehub.neocortex.memory.CaseMemoryStore.class);
        var orchestrator = beans.reflectionRetrievalOrchestrator(resolvable(store));
        assertThat(orchestrator)
                .isInstanceOf(io.casehub.neocortex.cognition.temporal.DefaultReflectionRetrievalOrchestrator.class);
    }

    /**
     * The default appraisal strategy declares that it reads the relationship, so a good exchange's trust gain is
     * not discounted by wariness a second time (rationale §10.4). Switched after the follow-up wording run: with
     * the measured wording, repair per exchange came out slower than formation and within the stated tolerance
     * of the scripted wariness path (one small model, 3 repairs × 5 runs).
     */
    @Test
    void theDefaultAppraisalStrategyIsRelationshipAware() {
        var beans = new CognitionDefaultBeans();
        beans.sessionPipelineInstance = resolvable(mock(io.casehub.platform.agent.session.SessionPipeline.class));
        var strategy = beans.appraisalStrategy(java.time.Clock.systemUTC());
        assertThat(strategy).isInstanceOf(io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy.class);
        assertThat(((io.casehub.neocortex.cognition.appraisal.LlmAppraisalStrategy) strategy).relationshipAware()).isTrue();
    }
}
