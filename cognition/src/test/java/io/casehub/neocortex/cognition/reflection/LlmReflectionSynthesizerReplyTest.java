package io.casehub.neocortex.cognition.reflection;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The synthesiser reads a model's reply whether or not it is wrapped in a code fence or in words. */
class LlmReflectionSynthesizerReplyTest {

    static final String BODY = "{\"heuristics\":[{\"condition\":\"when the room goes quiet\",\"action\":\"wait before speaking\","
                               + "\"source_turns\":[\"t1\"]}]}";

    static int events(String reply) {
        return new LlmReflectionSynthesizer(null, null).parseResponse(reply, "a", "t", 1, Map.of("t1", Set.of("m1")), Map.of()).size();
    }

    @Test
    void readsABareReply() {
        assertThat(events(BODY)).isEqualTo(1);
    }

    @Test
    void readsAReplyWrappedInACodeFence() {
        assertThat(events("```json\n" + BODY + "\n```")).isEqualTo(1);
    }

    @Test
    void readsAReplyWithWordsAroundIt() {
        assertThat(events("Here is what I found.\n" + BODY + "\nEnd.")).isEqualTo(1);
    }

    @Test
    void aReplyThatIsNotJsonGivesNothing() {
        assertThat(events("nothing to report")).isZero();
    }
}
