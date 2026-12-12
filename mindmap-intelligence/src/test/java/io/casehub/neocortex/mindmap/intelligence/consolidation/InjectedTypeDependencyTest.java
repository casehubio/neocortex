package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.inference.DenseEmbedder;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A bean that is always present names its injected types in its constructor signature, so the container
 * loads those types on every host. The artifact that holds such a type must therefore reach every host:
 * a dependency marked optional is left off a consumer's runtime classpath, and the host fails to boot.
 */
class InjectedTypeDependencyTest {

    @Test
    void theEmbedderInjectedIntoAnAlwaysPresentPhaseComesFromADependencyEveryHostGets() throws Exception {
        assertThat(ExperienceConsolidationPhase.class.isAnnotationPresent(ApplicationScoped.class)).isTrue();
        assertThat(ExperienceConsolidationPhase.class.isAnnotationPresent(IfBuildProperty.class))
                .as("the phase is not behind a build switch").isFalse();
        var injected = Arrays.stream(ExperienceConsolidationPhase.class.getDeclaredConstructors())
                .filter(c -> c.isAnnotationPresent(Inject.class)).findFirst().orElseThrow();
        assertThat(Arrays.stream(injected.getGenericParameterTypes()).map(java.lang.reflect.Type::getTypeName))
                .as("the phase's injection point names the embedder type")
                .anyMatch(n -> n.contains(DenseEmbedder.class.getName()));

        var optional = new ArrayList<String>();
        var found = new ArrayList<String>();
        var pom = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(Path.of("pom.xml").toFile());
        var deps = pom.getElementsByTagName("dependency");
        for (int i = 0; i < deps.getLength(); i++) {
            var dep = (Element) deps.item(i);
            String artifact = text(dep, "artifactId");
            if (!"casehub-neocortex-inference-api".equals(artifact)) {continue;}
            found.add(artifact);
            if ("true".equals(text(dep, "optional")) || List.of("provided", "test").contains(text(dep, "scope"))) {
                optional.add(artifact);
            }
        }
        assertThat(found).as("the module declares the artifact that holds the embedder type").hasSize(1);
        assertThat(optional).as("declared so that it reaches a consumer's runtime classpath").isEmpty();
    }

    private static String text(Element parent, String tag) {
        var nodes = parent.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }
}
