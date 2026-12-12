package io.casehub.neocortex.caps.llm.boot;

import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.caps.SituationClassifier;
import io.quarkus.arc.profile.IfBuildProfile;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A host's own {@link SituationClassifier} wins over the LLM default (the project rule: host beans win). */
@QuarkusTest
@TestProfile(ClassifierBootHostWinsTest.HostClassifier.class)
class ClassifierBootHostWinsTest {

    public static class HostClassifier implements QuarkusTestProfile {
        @Override public String getConfigProfile() {return "host-classifier";}
    }

    /** The host's classifier, present only under the profile above. */
    @ApplicationScoped
    @IfBuildProfile("host-classifier")
    public static class HostClassifierBean {
        @Produces
        @ApplicationScoped
        SituationClassifier hostClassifier() {
            return new SituationClassifier() {
                @Override
                public ClassificationResult classify(String description, java.util.Map<String, String> metadata,
                                                     io.casehub.neocortex.caps.ClassificationContext context) {
                    return new ClassificationResult(List.of());
                }

                @Override public String toString() {return "host";}
            };
        }
    }

    @Inject Instance<SituationClassifier> classifier;

    @Test
    void theHostClassifierDisplacesTheDefault() {
        assertThat(classifier.isResolvable()).isTrue();
        assertThat(classifier.get().toString()).isEqualTo("host");
    }
}
