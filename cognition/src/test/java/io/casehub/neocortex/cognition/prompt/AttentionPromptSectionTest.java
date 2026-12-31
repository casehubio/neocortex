package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.mindmap.AttentionBriefing;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.SignalCategory;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AttentionPromptSectionTest {

    @Test
    void whatIsTurnedAwayFromHasNotCaughtTheAttention() {
        assertThat(render(signal(SignalCategory.COPING_SUPPRESS, "the guards", "I would rather not know")))
                .isEqualTo("What you have turned your attention away from:\n- the guards: I would rather not know");
    }

    @Test
    void anotherReportOfTheSameThingIsNotListedAsCaughtEither() {
        assertThat(render(signal(SignalCategory.URGENCY_SPIKE, "The Guards", "they are close"),
                          signal(SignalCategory.COPING_SUPPRESS, "the guards", "I would rather not know"),
                          signal(SignalCategory.COPING_FOCUS, "the door", "it may hold")))
                .isEqualTo("""
                        What has caught your attention:
                        - [COPING_FOCUS] the door (0.80): it may hold

                        What you have turned your attention away from:
                        - the guards: I would rather not know""");
    }

    private static AttentionSignal signal(SignalCategory category, String name, String reason) {
        return new AttentionSignal("eve", "t", category, name, name, 0.8, reason);
    }

    private static String render(AttentionSignal... signals) {
        return new AttentionPromptSection(new AttentionBriefing("eve", "t", List.of(signals), 0.0, Instant.EPOCH)).render(null);
    }
}
