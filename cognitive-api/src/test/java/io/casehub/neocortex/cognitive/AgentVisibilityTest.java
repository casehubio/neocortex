package io.casehub.neocortex.cognitive;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AgentVisibilityTest {

    @Test
    void unownedNode_isVisibleToNobody() {
        assertThat(AgentVisibility.nodeVisibleTo("ava", Map.of(), null, Set.of())).isFalse();
    }

    @Test
    void publicMarkedNode_isVisibleToEveryAgent() {
        var props = Map.of(AgentVisibility.PROPERTY, AgentVisibility.PUBLIC);
        assertThat(AgentVisibility.nodeVisibleTo("ava", props, null, Set.of())).isTrue();
        assertThat(AgentVisibility.nodeVisibleTo("ben", props, "agent:ava", Set.of())).isTrue();
    }

    @Test
    void ownedNode_isVisibleToItsOwnerOnly_byPropertyOrPrincipal() {
        assertThat(AgentVisibility.nodeVisibleTo("ava", Map.of("agent-id", "ava"), null, Set.of())).isTrue();
        assertThat(AgentVisibility.nodeVisibleTo("ben", Map.of("agent-id", "ava"), null, Set.of())).isFalse();
        assertThat(AgentVisibility.nodeVisibleTo("ava", Map.of(), "agent:ava", Set.of())).isTrue();
        assertThat(AgentVisibility.nodeVisibleTo("ben", Map.of(), "agent:ava", Set.of())).isFalse();
        assertThat(AgentVisibility.nodeVisibleTo("ava", Map.of(), "system:_system", Set.of())).isFalse();
    }

    @Test
    void sharedNode_isVisibleToTheAgentItIsSharedWith() {
        assertThat(AgentVisibility.nodeVisibleTo("ben", Map.of("agent-id", "ava"), null, Set.of("agent:ben"))).isTrue();
        assertThat(AgentVisibility.nodeVisibleTo("cat", Map.of("agent-id", "ava"), null, Set.of("agent:ben"))).isFalse();
    }

    @Test
    void memory_unownedIsHidden_ownedIsOwners_publicIsEveryones() {
        assertThat(AgentVisibility.memoryVisibleTo("ava", null, Set.of(), Map.of())).isFalse();
        assertThat(AgentVisibility.memoryVisibleTo("ava", "agent:ava", Set.of(), Map.of())).isTrue();
        assertThat(AgentVisibility.memoryVisibleTo("ben", "agent:ava", Set.of(), Map.of())).isFalse();
        assertThat(AgentVisibility.memoryVisibleTo("ben", "agent:ava", Set.of("agent:ben"), Map.of())).isTrue();
        assertThat(AgentVisibility.memoryVisibleTo("ben", null, Set.of(),
                Map.of(AgentVisibility.PROPERTY, AgentVisibility.PUBLIC))).isTrue();
    }
}
