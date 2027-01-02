package io.casehub.neocortex.generation.bioml;

import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BiomlCompilerMemoryExtractionTest {

    private static final String TENANT = "test-tenant";
    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "test"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    private InMemoryMindMapStore mindMap;
    private InMemoryMemoryStore memory;

    @BeforeEach
    void setUp() {
        mindMap = new InMemoryMindMapStore();
        memory = new InMemoryMemoryStore(PRINCIPAL);
    }

    private BiomlCompiler.CompileResult compile(String bioml) {
        var doc = BiomlParser.parse(bioml);
        return BiomlCompiler.compile(doc, mindMap, memory, TENANT);
    }

    private List<Memory> memoriesInDomain(String domain) {
        return memory.scan(new MemoryScanRequest(TENANT, domain, null, null, 1000, null));
    }

    // ===========================
    // Period descriptions
    // ===========================

    @Nested
    class PeriodDescriptions {

        private static final String BIOML_WITH_PERIOD_DESCRIPTION = """
                @bioml
                  version: 1
                  subject: darwin
                  subject-name: "Charles Darwin"
                  sources: autobiography

                @period beagle-voyage (1831-1836)
                  description: Five years aboard HMS Beagle transformed Darwin
                    from a Cambridge graduate into a field naturalist whose
                    observations would reshape biology.

                  @event first-landfall
                    when: 1832-02
                    confidence: stated
                    description: First tropical landfall at Salvador, Bahia.
                """;

        @Test
        void periodDescriptionBecomesExperienceMemory() {
            compile(BIOML_WITH_PERIOD_DESCRIPTION);
            var experiences = memoriesInDomain("experience");
            assertThat(experiences).anySatisfy(m ->
                    assertThat(m.text()).contains("Five years aboard HMS Beagle"));
        }

        @Test
        void periodMemoryIncludesDateRange() {
            compile(BIOML_WITH_PERIOD_DESCRIPTION);
            var experiences = memoriesInDomain("experience");
            var periodMemory = experiences.stream()
                    .filter(m -> m.text().contains("Five years"))
                    .findFirst().orElseThrow();
            assertThat(periodMemory.attributes()).containsKey("date-range");
        }
    }

    // ===========================
    // Entity period psych blocks
    // ===========================

    @Nested
    class EntityPeriodPsych {

        private static final String BIOML_WITH_ENTITY_PSYCH = """
                @bioml
                  version: 1
                  subject: darwin
                  subject-name: "Charles Darwin"
                  sources: autobiography

                @entity sulivan
                  type: person
                  canonical: "Bartholomew Sulivan"
                  confidence: stated

                  @period beagle-voyage (1831-1836)
                    role: second lieutenant

                    psych
                      felt: respected, relaxed, safe
                      pattern: secure-attachment, low-threat-bond
                      mechanism: practical-competence leads to mutual-respect
                      behavioral: candid, unguarded in conversation
                      trigger: shared physical work on deck
                """;

        @Test
        void feltBecomesMoodMemory() {
            compile(BIOML_WITH_ENTITY_PSYCH);
            var moods = memoriesInDomain("mood");
            assertThat(moods).anySatisfy(m ->
                    assertThat(m.text()).contains("respected"));
        }

        @Test
        void patternBecomesReflectionMemory() {
            compile(BIOML_WITH_ENTITY_PSYCH);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("secure-attachment"));
        }

        @Test
        void mechanismBecomesReflectionMemory() {
            compile(BIOML_WITH_ENTITY_PSYCH);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("practical-competence"));
        }

        @Test
        void behavioralBecomesExperienceMemory() {
            compile(BIOML_WITH_ENTITY_PSYCH);
            var experiences = memoriesInDomain("experience");
            assertThat(experiences).anySatisfy(m ->
                    assertThat(m.text()).contains("candid"));
        }

        @Test
        void triggerBecomesReflectionMemory() {
            compile(BIOML_WITH_ENTITY_PSYCH);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("shared physical work"));
        }
    }

    // ===========================
    // Event participant psych
    // ===========================

    @Nested
    class EventParticipantPsych {

        private static final String BIOML_WITH_PARTICIPANT_PSYCH = """
                @bioml
                  version: 1
                  subject: darwin
                  subject-name: "Charles Darwin"
                  sources: autobiography

                @entity darwin
                  type: person
                  canonical: "Charles Darwin"
                  confidence: stated

                @period beagle (1831-1836)

                  @event slavery-argument
                    when: 1833
                    confidence: stated
                    description: Darwin challenged FitzRoy over slavery.

                    @participant darwin
                      role: challenger
                      psych
                        felt: outraged, morally certain
                        mechanism: moral conviction overrides conflict avoidance
                        pattern: rare confrontation under moral pressure
                        trigger: witnessing human cruelty
                """;

        @Test
        void participantEventBecomesExperienceMemory() {
            compile(BIOML_WITH_PARTICIPANT_PSYCH);
            var experiences = memoriesInDomain("experience");
            assertThat(experiences).anySatisfy(m ->
                    assertThat(m.text()).contains("Darwin challenged FitzRoy"));
        }

        @Test
        void participantFeltBecomesMoodMemory() {
            compile(BIOML_WITH_PARTICIPANT_PSYCH);
            var moods = memoriesInDomain("mood");
            assertThat(moods).anySatisfy(m ->
                    assertThat(m.text()).contains("outraged"));
        }

        @Test
        void participantMechanismBecomesReflectionMemory() {
            compile(BIOML_WITH_PARTICIPANT_PSYCH);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("moral conviction"));
        }
    }

    // ===========================
    // Cognitive entries
    // ===========================

    @Nested
    class CognitiveEntries {

        @Test
        void beliefBecomesReflectionMemory() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @entity darwin
                      type: person
                      canonical: "Charles Darwin"
                      confidence: stated

                    @belief natural-selection
                      content: "Species evolve through natural selection"
                      holder: darwin
                      confidence: stated
                    """);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("natural selection"));
        }

        @Test
        void goalBecomesReflectionMemory() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @goal publish-theory
                      content: "Accumulate overwhelming evidence before publication"
                      holder: darwin
                      confidence: stated
                    """);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("overwhelming evidence"));
        }

        @Test
        void relationshipBecomesRelationshipMemory() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @relationship darwin-hooker
                      content: "Deep intellectual partnership built on mutual trust"
                      holder: darwin
                      confidence: stated
                    """);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                    assertThat(m.text()).contains("intellectual partnership"));
        }

        @Test
        void cognitiveMemoryIncludesKindAttribute() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @belief gradual-change
                      content: "Change happens gradually"
                      holder: darwin
                      confidence: stated
                    """);
            var reflections = memoriesInDomain("reflection");
            var belief = reflections.stream()
                    .filter(m -> m.text().contains("gradually"))
                    .findFirst().orElseThrow();
            assertThat(belief.attributes()).containsEntry("kind", "belief");
        }

        @Test
        void cognitiveWithSubPeriodsCompilesEventMemories() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography
                    
                    @entity darwin
                      type: person
                      canonical: "Charles Darwin"
                      born: 1809
                      confidence: stated
                    
                    @goal geological-reputation
                      content: "Establish myself as a serious geologist"
                      holder: darwin
                      confidence: stated
                    
                      @period beagle-fieldwork (1832-1835)
                        description: Years of intensive geological fieldwork.
                    
                        @event punta-alta-discovery
                          when: 1832-09
                          confidence: stated
                          description: Excavated giant mammalian fossils at Punta Alta.
                    
                          @participant darwin
                            role: discoverer
                            psych
                              felt: thrilled disbelief, ambition crystallising
                    """);

            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).as("cognitive memory stays dateless reflection")
                                   .anySatisfy(m -> assertThat(m.text()).contains("serious geologist"));

            var experiences = memoriesInDomain("experience");
            assertThat(experiences).as("event within cognitive period compiles")
                                   .anySatisfy(m -> {
                                       assertThat(m.text()).contains("Excavated giant mammalian fossils");
                                       assertThat(m.attributes()).containsEntry("when", "1832-09");
                                   });

            assertThat(experiences).as("period description within cognitive compiles")
                                   .anySatisfy(m ->
                                                       assertThat(m.text()).contains("intensive geological fieldwork"));

            var moods = memoriesInDomain("mood");
            assertThat(moods).as("participant psych within cognitive period compiles")
                             .anySatisfy(m -> assertThat(m.text()).contains("thrilled disbelief"));
        }

        @Test
        void cognitiveMemoryItselfHasNoPeriodAttribute() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography
                    
                    @entity darwin
                      type: person
                      canonical: "Charles Darwin"
                      confidence: stated
                    
                    @belief gradual-change
                      content: "Change happens gradually over vast time"
                      holder: darwin
                      confidence: stated
                    
                      @period pre-beagle (1828-1831)
                        description: Early geological training at Edinburgh and Cambridge.
                    """);

            var reflections = memoriesInDomain("reflection");
            var beliefMemory = reflections.stream()
                                          .filter(m -> m.text().contains("gradually"))
                                          .findFirst().orElseThrow();
            assertThat(beliefMemory.attributes()).doesNotContainKey("period");
            assertThat(beliefMemory.attributes()).doesNotContainKey("date-range");
        }

        @Test
        void goalBlockCompilesIntoGoalSubgraph() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @entity darwin
                      type: person
                      canonical: "Charles Darwin"
                      confidence: stated

                    @goal geological-reputation
                      content: "Establish myself as a serious geologist"
                      holder: darwin
                      confidence: stated
                    """);

            var goalNodes = mindMap.search(
                    io.casehub.neocortex.mindmap.MindMapQuery.of("test-tenant", 100)
                            .withType(io.casehub.neocortex.mindmap.SubgraphTypes.GOAL));
            assertThat(goalNodes).as("goal should be in GOAL subgraph")
                    .anySatisfy(n -> {
                        assertThat(n.property("description")).hasValueSatisfying(v -> assertThat(v).contains("serious geologist"));
                        assertThat(n.property("status")).hasValue("active");
                        assertThat(n.property("recognitionSource")).hasValue("authored");
                    });
        }
    }

    // ===========================
    // Themes
    // ===========================

    @Nested
    class Themes {

        @Test
        void woundBecomesReflectionMemory() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @wound paternal-disapproval
                      description: Father predicted Darwin would disgrace the family.
                        This created a lifelong need for external validation through
                        scientific achievement.
                    """);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                    assertThat(m.text()).contains("disgrace the family"));
        }

        @Test
        void themeWithPsychProducesMoodMemory() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @tension faith-vs-evidence
                      description: Religious belief increasingly incompatible with observations.
                      psych
                        felt: anguished, torn, intellectually honest
                    """);
            var moods = memoriesInDomain("mood");
            assertThat(moods).anySatisfy(m ->
                    assertThat(m.text()).contains("anguished"));
        }

        @Test
        void themeMemoryIncludesKindAttribute() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography

                    @drive curiosity
                      description: Insatiable need to understand natural patterns.
                    """);
            var reflections = memoriesInDomain("reflection");
            var drive = reflections.stream()
                    .filter(m -> m.text().contains("natural patterns"))
                    .findFirst().orElseThrow();
            assertThat(drive.attributes()).containsEntry("kind", "drive");
        }
    }

    // ===========================
    // Memory count regression
    // ===========================


    @Nested
    class InlineRelationships {

        private static final String BIOML_WITH_INLINE_RELATIONSHIP = """
                                                                     @bioml
                                                                       version: 1
                                                                       subject: darwin
                                                                       subject-name: "Charles Darwin"
                                                                       sources: autobiography
                                                                     
                                                                     @entity darwin
                                                                       type: person
                                                                       canonical: "Charles Darwin"
                                                                       confidence: stated
                                                                     
                                                                     @entity sulivan
                                                                       type: person
                                                                       canonical: "Bartholomew Sulivan"
                                                                       confidence: stated
                                                                     
                                                                       @period beagle-voyage (1831-1836)
                                                                         > friend-of darwin
                                                                     """;

        @Test
        void inlineRelationshipCreatesRelationshipMemory() {
            compile(BIOML_WITH_INLINE_RELATIONSHIP);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).as("inline relationship should create relationship memory")
                                     .anySatisfy(m -> {
                                         assertThat(m.text()).contains("Bartholomew Sulivan");
                                         assertThat(m.text()).contains("Charles Darwin");
                                         assertThat(m.text()).contains("friend-of");
                                     });
        }

        @Test
        void inlineRelationshipMemoryHasAttributes() {
            compile(BIOML_WITH_INLINE_RELATIONSHIP);
            var relationships = memoriesInDomain("relationship");
            var rel = relationships.stream()
                                   .filter(m -> m.text().contains("friend-of"))
                                   .findFirst().orElseThrow();
            assertThat(rel.attributes()).containsEntry("kind", "relationship-edge");
        }
    }


    @Nested
    class RelationalPsych {

        private static final String BIOML_WITH_RELATIONAL_PSYCH = """
                                                                  @bioml
                                                                    version: 1
                                                                    subject: darwin
                                                                    subject-name: "Charles Darwin"
                                                                    sources: autobiography
                                                                  
                                                                  @entity darwin
                                                                    type: person
                                                                    canonical: "Charles Darwin"
                                                                    confidence: stated
                                                                  
                                                                  @entity sulivan
                                                                    type: person
                                                                    canonical: "Bartholomew Sulivan"
                                                                    confidence: stated
                                                                  
                                                                    @period beagle-voyage (1831-1836)
                                                                      > friend-of darwin
                                                                  
                                                                      psych
                                                                        felt: respected, relaxed
                                                                        pattern: secure-attachment, low-threat-bond
                                                                        mechanism: practical-competence leads to mutual-respect
                                                                        trigger: shared physical work
                                                                  """;

        @Test
        void relationalPatternBecomesRelationshipMemory() {
            compile(BIOML_WITH_RELATIONAL_PSYCH);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                                                         assertThat(m.text()).contains("secure-attachment"));
        }

        @Test
        void relationalMechanismBecomesRelationshipMemory() {
            compile(BIOML_WITH_RELATIONAL_PSYCH);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                                                         assertThat(m.text()).contains("practical-competence"));
        }

        @Test
        void relationalTriggerBecomesRelationshipMemory() {
            compile(BIOML_WITH_RELATIONAL_PSYCH);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                                                         assertThat(m.text()).contains("shared physical work"));
        }

        @Test
        void relationalFeltStaysMoodMemory() {
            compile(BIOML_WITH_RELATIONAL_PSYCH);
            var moods = memoriesInDomain("mood");
            assertThat(moods).anySatisfy(m ->
                                                 assertThat(m.text()).contains("respected"));
        }
    }


    @Nested
    class MultiParticipantEvents {

        private static final String BIOML_WITH_MULTI_PARTICIPANT_EVENT = """
                                                                         @bioml
                                                                           version: 1
                                                                           subject: darwin
                                                                           subject-name: "Charles Darwin"
                                                                           sources: autobiography
                                                                         
                                                                         @entity darwin
                                                                           type: person
                                                                           canonical: "Charles Darwin"
                                                                           confidence: stated
                                                                         
                                                                         @entity fitzroy
                                                                           type: person
                                                                           canonical: "Robert FitzRoy"
                                                                           confidence: stated
                                                                         
                                                                         @period beagle (1831-1836)
                                                                         
                                                                           @event slavery-argument
                                                                             when: 1833
                                                                             confidence: stated
                                                                             description: Darwin challenged FitzRoy over slavery.
                                                                         
                                                                             @participant darwin
                                                                               role: challenger
                                                                               psych
                                                                                 felt: outraged
                                                                                 mechanism: moral conviction overrides conflict avoidance
                                                                                 pattern: rare confrontation under moral pressure
                                                                         
                                                                             @participant fitzroy
                                                                               role: defender
                                                                               psych
                                                                                 felt: challenged, explosive
                                                                                 mechanism: authority questioned triggers anger
                                                                         """;

        @Test
        void multiParticipantEventCreatesRelationshipMemory() {
            compile(BIOML_WITH_MULTI_PARTICIPANT_EVENT);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                                                         assertThat(m.text()).contains("Darwin challenged FitzRoy"));
        }

        @Test
        void multiParticipantPsychPatternBecomesRelationshipMemory() {
            compile(BIOML_WITH_MULTI_PARTICIPANT_EVENT);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                                                         assertThat(m.text()).contains("rare confrontation"));
        }

        @Test
        void multiParticipantPsychMechanismBecomesRelationshipMemory() {
            compile(BIOML_WITH_MULTI_PARTICIPANT_EVENT);
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships).anySatisfy(m ->
                                                         assertThat(m.text()).contains("moral conviction"));
        }

        @Test
        void singleParticipantPsychStaysReflection() {
            compile("""
                    @bioml
                      version: 1
                      subject: darwin
                      subject-name: "Charles Darwin"
                      sources: autobiography
                    
                    @entity darwin
                      type: person
                      canonical: "Charles Darwin"
                      confidence: stated
                    
                    @period beagle (1831-1836)
                    
                      @event solo-observation
                        when: 1832
                        confidence: stated
                        description: Darwin observed geological formations.
                    
                        @participant darwin
                          role: observer
                          psych
                            pattern: systematic data collection approach
                    """);
            var reflections = memoriesInDomain("reflection");
            assertThat(reflections).anySatisfy(m ->
                                                       assertThat(m.text()).contains("systematic data collection"));
            var relationships = memoriesInDomain("relationship");
            assertThat(relationships.stream()
                                    .filter(m -> m.text().contains("systematic data collection"))
                                    .toList()).isEmpty();
        }
    }

    @Nested
    class MemoryCountRegression {

        @Test
        void sulivanFixtureProducesMemoriesAcrossDomains() {
            var doc = BiomlParser.parse(loadFixture("sulivan-minimal.bioml"));
            BiomlCompiler.compile(doc, mindMap, memory, TENANT);

            assertThat(memoriesInDomain("experience")).as("experience memories").isNotEmpty();
            assertThat(memoriesInDomain("mood")).as("mood memories from psych felt").isNotEmpty();
            assertThat(memoriesInDomain("relationship")).as("relationship memories from relational psych").isNotEmpty();
        }

        @Test
        void sulivanFixtureMemoryCountIncludesPsych() {
            var doc = BiomlParser.parse(loadFixture("sulivan-minimal.bioml"));
            var result = BiomlCompiler.compile(doc, mindMap, memory, TENANT);

            assertThat(result.memories())
                    .as("total memories including psych extraction")
                    .isGreaterThan(5);
        }

        private String loadFixture(String name) {
            try {
                return java.nio.file.Files.readString(
                        java.nio.file.Path.of("src/test/resources/bioml/" + name));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }
}
