package io.casehub.neocortex.caps.llm.boot;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.caps.llm.LlmSituationClassifier;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCoreFactory;
import io.casehub.neocortex.cognition.regulation.RegulationContext;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With {@code caps-llm-classifier} and a model on the classpath, the default {@link SituationClassifier} is the LLM
 * one (semantic resolution belongs to the model; there is no keyword default), the core the factory builds reports
 * behavioural synthesis and per-tick CAPS situations wired, and a tick classifies through the model (scripted here).
 * {@link ClassifierBootHostWinsTest} checks that a host's own classifier displaces it.
 */
@QuarkusTest
class ClassifierBootTest {

    @Inject CognitionCoreFactory factory;
    @Inject Instance<SituationClassifier> classifier;

    @Test
    void theLlmClassifierIsTheDefaultAndATickClassifiesThroughTheModel() {
        assertThat(classifier.isResolvable()).as("one SituationClassifier").isTrue();
        assertThat(io.quarkus.arc.ClientProxy.unwrap(classifier.get())).isInstanceOf(LlmSituationClassifier.class);

        var core = factory.create(CognitionConfig.all());
        for (var name : List.of("behavioral", "caps-situations")) {
            var c = core.capabilityManifest().stream().filter(m -> m.name().equals(name)).findFirst().orElseThrow();
            assertThat(c.wired()).as(name + " wired (" + c.note() + ")").isTrue();
        }
        int before = ClassifierBootHostBeans.CLASSIFICATIONS.get();
        var descriptor = AgentDescriptor.builder().agentId("ava").name("ava").description("boot").version("1.0")
                .slot("boot").tenancyId(ClassifierBootHostBeans.TENANT)
                .disposition(AgentDisposition.builder().socialOrient("collaborative").ruleFollowing("principled")
                                             .riskAppetite("measured").autonomy("semi-autonomous")
                                             .conflictMode("compromising").build())
                .build();
        for (int i = 0; i < 3; i++) {
            String observation = i == 1 ? "friendly: Sam welcomed you" : null;
            core.tick("ava", ClassifierBootHostBeans.TENANT, descriptor, (a, t) -> Set.of("sam"), observation, "sam",
                      new RegulationContext(null, List.of("sam"), null));
        }
        assertThat(ClassifierBootHostBeans.CLASSIFICATIONS.get()).as("classifications through the model")
                .isGreaterThan(before);
    }
}
