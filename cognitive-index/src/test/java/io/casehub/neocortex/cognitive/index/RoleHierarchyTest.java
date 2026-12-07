package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class RoleHierarchyTest {

    private static RoleHierarchy hierarchy;

    @BeforeAll
    static void loadHierarchy() {
        hierarchy = RoleHierarchy.instance();
    }

    @Test
    void resolvesKnownRole() {
        var def = hierarchy.resolve("ally");
        assertThat(def).isNotNull();
        assertThat(def.name()).isEqualTo("ally");
        assertThat(def.parent()).isEqualTo("affiliate");
        assertThat(def.tags()).contains("in-group");
    }

    @Test
    void unknownRoleReturnsNull() {
        assertThat(hierarchy.resolve("nonexistent")).isNull();
    }

    @Test
    void isAWalksTree() {
        assertThat(hierarchy.isA("mentor", "authority-figure")).isTrue();
        assertThat(hierarchy.isA("mentor", "person")).isTrue();
        assertThat(hierarchy.isA("mentor", "affiliate")).isFalse();
        assertThat(hierarchy.isA("person", "person")).isTrue();
    }

    @Test
    void hasTagChecksTagMembership() {
        assertThat(hierarchy.hasTag("ally", "in-group")).isTrue();
        assertThat(hierarchy.hasTag("ally", "adversarial")).isFalse();
        assertThat(hierarchy.hasTag("unknown-role", "in-group")).isFalse();
    }

    @Test
    void withTagReturnsAllRolesCarryingTag() {
        var protectable = hierarchy.withTag("protectable");
        assertThat(protectable).contains("family", "beloved", "ward", "protectee", "dependent");
        assertThat(protectable).doesNotContain("guardian", "ally", "stranger");
    }

    @Test
    void tagOverlapJaccardSimilarity() {
        double belovedFamily = hierarchy.tagOverlap("beloved", "family");
        assertThat(belovedFamily).isGreaterThan(0.5);

        double belovedThreat = hierarchy.tagOverlap("beloved", "threat");
        assertThat(belovedThreat).isEqualTo(0.0);

        double selfOverlap = hierarchy.tagOverlap("ally", "ally");
        assertThat(selfOverlap).isEqualTo(1.0);
    }

    @Test
    void tagOverlapWithNoTagsReturnsZero() {
        double strangerAlly = hierarchy.tagOverlap("stranger", "ally");
        assertThat(strangerAlly).isEqualTo(0.0);
    }

    @Test
    void tagOverlapBothEmptyReturnsZero() {
        double strangerStranger = hierarchy.tagOverlap("stranger", "stranger");
        assertThat(strangerStranger).isEqualTo(0.0);
    }

    @Test
    void parentReturnsImmediateParent() {
        assertThat(hierarchy.parent("ally")).isEqualTo("affiliate");
        assertThat(hierarchy.parent("affiliate")).isEqualTo("person");
        assertThat(hierarchy.parent("person")).isNull();
    }

    @Test
    void childrenReturnsDirectChildren() {
        var children = hierarchy.children("adversary");
        assertThat(children).contains("threat", "obstacle", "rival", "suspected-rival");
        assertThat(children).doesNotContain("adversary", "person", "ally");
    }

    @Test
    void allExistingRolesPresent() {
        for (var role : List.of(
                "stranger", "ally", "mentor", "tool", "prey",
                "obstacle", "threat", "protectee",
                "rival", "beloved", "romantic-interest", "ward",
                "family", "guardian", "suspected-rival")) {
            assertThat(hierarchy.resolve(role))
                .as("role '%s' should be in hierarchy", role)
                .isNotNull();
        }
    }

    @Test
    void customHierarchyFromInputStream() {
        String yaml = """
            roles:
              child:
                parent: root
                tags: [test-tag]
                conditions:
                  trust: { min: 0.5 }
              root:
                parent: person
            """;
        var custom = new RoleHierarchy(
            new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)));
        assertThat(custom.resolve("child")).isNotNull();
        assertThat(custom.hasTag("child", "test-tag")).isTrue();
    }

    @Test
    void intermediatesAreValidRoles() {
        for (var intermediate : List.of(
                "affiliate", "authority-figure", "dependent",
                "adversary", "instrument")) {
            assertThat(hierarchy.resolve(intermediate))
                .as("intermediate '%s' should be in hierarchy", intermediate)
                .isNotNull();
        }
    }

    @Test
    void conditionsLoadedFromYaml() {
        var beloved = hierarchy.resolve("beloved");
        assertThat(beloved).isNotNull();
        assertThat(beloved.conditions()).containsKey("trust");
        assertThat(beloved.conditions()).containsKey("intimacy");
        assertThat(beloved.conditions().get("trust").min()).isEqualTo(0.5);
        assertThat(beloved.conditions().get("intimacy").min()).isEqualTo(0.7);
    }

    @Test
    void hysteresisLoadedFromYaml() {
        var tool = hierarchy.resolve("tool");
        assertThat(tool).isNotNull();
        assertThat(tool.hysteresis()).isEqualTo(0.15);

        var ally = hierarchy.resolve("ally");
        assertThat(ally).isNotNull();
        assertThat(ally.hysteresis()).isEqualTo(0.1);
    }

    @Test
    void depthCalculation() {
        assertThat(hierarchy.depth("person")).isEqualTo(0);
        assertThat(hierarchy.depth("affiliate")).isEqualTo(1);
        assertThat(hierarchy.depth("ally")).isEqualTo(2);
        assertThat(hierarchy.depth("beloved")).isEqualTo(2);
        assertThat(hierarchy.depth("mentor")).isEqualTo(2);
    }

    @Test
    void signalConditionSatisfaction() {
        var cond = new SignalCondition(0.3, 0.8);
        assertThat(cond.isSatisfied(0.5)).isTrue();
        assertThat(cond.isSatisfied(0.3)).isTrue();
        assertThat(cond.isSatisfied(0.8)).isTrue();
        assertThat(cond.isSatisfied(0.2)).isFalse();
        assertThat(cond.isSatisfied(0.9)).isFalse();
    }

    @Test
    void signalConditionMinOnly() {
        var cond = new SignalCondition(0.5, null);
        assertThat(cond.isSatisfied(0.6)).isTrue();
        assertThat(cond.isSatisfied(0.4)).isFalse();
    }

    @Test
    void signalConditionMaxOnly() {
        var cond = new SignalCondition(null, -0.3);
        assertThat(cond.isSatisfied(-0.5)).isTrue();
        assertThat(cond.isSatisfied(0.0)).isFalse();
    }
}
