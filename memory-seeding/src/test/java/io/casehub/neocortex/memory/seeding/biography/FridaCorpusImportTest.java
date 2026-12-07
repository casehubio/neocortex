package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.experience.SubThoughtAttributeKeys;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full corpus import of the post-AAJ Frida Kahlo biography.
 * Verifies that convert_corpus.py output loads and imports cleanly
 * through all biography handlers.
 *
 * Runs only when the converted directory exists (skipped in CI
 * where biographies/ is not checked out).
 */
@EnabledIf("convertedDirExists")
class FridaCorpusImportTest {

    private static final Path CONVERTED_DIR =
            Path.of("../biographies/frida-kahlo/converted");

    private static final String AGENT = "frida-agent";
    private static final String TENANT = "frida-tenant";

    private InMemoryMindMapStore mindMapStore;
    private InMemoryMemoryStore memoryStore;
    private InMemoryCapsEngine capsEngine;
    private BiographyProfile profile;

    static boolean convertedDirExists() {
        return Files.isDirectory(CONVERTED_DIR);
    }

    @BeforeEach
    void setUp() {
        CurrentPrincipal principal = new CurrentPrincipal() {
            @Override public String actorId() { return AGENT; }
            @Override public Set<String> groups() { return Set.of(); }
            @Override public String tenancyId() { return TENANT; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        };

        mindMapStore = new InMemoryMindMapStore();
        memoryStore = new InMemoryMemoryStore(principal);
        capsEngine = new InMemoryCapsEngine();

        var loader = new BiographyLoader();
        profile = loader.loadAll(CONVERTED_DIR, AGENT, TENANT);
    }

    private void runImport() {
        var handlers = List.<BiographyHandler>of(
                new PlaceHandler(mindMapStore),
                new OrganisationHandler(mindMapStore, true),
                new RelationshipHandler(mindMapStore, memoryStore),
                new GoalHandler(mindMapStore),
                new ActivityHandler(mindMapStore),
                new ProjectHandler(mindMapStore),
                new BeliefHandler(mindMapStore),
                new LifeEventHandler(memoryStore),
                new CurrentStateHandler(memoryStore, mindMapStore),
                new EntityEnrichmentHandler(mindMapStore, memoryStore, capsEngine, true),
                new PersonalityProfileHandler(mindMapStore, true),
                new DispositionProfileHandler(mindMapStore, true)
        );
        var runner = new BiographyImportRunner(handlers);
        runner.run(profile, AGENT, TENANT);
    }

    @Test
    void loaderParsesAllYaml() {
        assertThat(profile.places()).isNotEmpty();
        assertThat(profile.relationships()).isNotEmpty();
        assertThat(profile.goals()).isNotEmpty();
        assertThat(profile.lifeEvents()).isNotEmpty();
        assertThat(profile.organisations()).isNotEmpty();
        assertThat(profile.activities()).isNotEmpty();
        assertThat(profile.projects()).isNotEmpty();
        assertThat(profile.beliefs()).isNotEmpty();
        assertThat(profile.entityEnrichments()).isNotEmpty();
        assertThat(profile.personalityProfiles()).isNotEmpty();
        assertThat(profile.currentStates()).isNotEmpty();
    }

    @Test
    void importCreatesExpectedNodeCounts() {
        runImport();

        var placeNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 100).withType(SubgraphTypes.PLACE));
        assertThat(placeNodes).hasSizeGreaterThanOrEqualTo(10);

        var personNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 200).withType(SubgraphTypes.PERSON));
        assertThat(personNodes).hasSizeGreaterThanOrEqualTo(20);

        var goalNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 200).withType(SubgraphTypes.GOAL));
        assertThat(goalNodes).hasSizeGreaterThanOrEqualTo(30);

        var orgNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 50).withType(SubgraphTypes.ORGANISATION));
        assertThat(orgNodes).isNotEmpty();
    }

    @Test
    void importCreatesExperienceMemories() {
        runImport();

        var memories = memoryStore.query(
                MemoryQuery.forSubject(Subject.of("agent", AGENT),
                        ExperienceEvents.DOMAIN, TENANT).withLimit(1000));
        assertThat(memories).hasSizeGreaterThanOrEqualTo(100);
    }

    @Test
    void fridaNodeHasPersonableTrait() {
        runImport();

        var personNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 200).withType(SubgraphTypes.PERSON));
        var frida = personNodes.stream()
                .filter(n -> n.name().equals("Frida Kahlo")).findFirst();
        assertThat(frida).isPresent();
        assertThat(frida.get().traits()).contains("Personable");
    }

    @Test
    void entityEnrichmentsApplied() {
        runImport();

        var personNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 200).withType(SubgraphTypes.PERSON));
        var frida = personNodes.stream()
                .filter(n -> n.name().equals("Frida Kahlo")).findFirst();
        assertThat(frida).isPresent();
        assertThat(frida.get().properties()).containsKey("drive-baseline-curiosity");
        assertThat(frida.get().properties()).containsKey("drive-baseline-competence");
    }

    @Test
    void lifeEventsHaveEnrichments() {
        runImport();

        var memories = memoryStore.query(
                MemoryQuery.forSubject(Subject.of("agent", AGENT),
                        ExperienceEvents.DOMAIN, TENANT).withLimit(1000));

        var enrichedCount = memories.stream()
                .filter(m -> m.attributes().containsKey(EnrichmentAttributeKeys.OCC_EMOTION_COUNT))
                .count();
        assertThat(enrichedCount).isGreaterThan(50);
    }

    @Test
    void capsWeightsSeeded() {
        runImport();

        var capsState = capsEngine.loadState(TENANT, AGENT);
        assertThat(capsState).isNotNull();
        assertThat(capsState.weights()).isNotEmpty();
    }

    @Test
    void personalityProfileStored() {
        runImport();

        var personNodes = mindMapStore.search(
                MindMapQuery.of(TENANT, 200).withType(SubgraphTypes.PERSON));
        var frida = personNodes.stream()
                .filter(n -> n.name().equals("Frida Kahlo")).findFirst();
        assertThat(frida).isPresent();

        var props = frida.get().properties();
        var hasPersonalityData = props.keySet().stream()
                .anyMatch(k -> k.startsWith("personality-") || k.startsWith("disposition-"));
        assertThat(hasPersonalityData)
                .as("Frida node should have personality or disposition properties")
                .isTrue();
    }
}
