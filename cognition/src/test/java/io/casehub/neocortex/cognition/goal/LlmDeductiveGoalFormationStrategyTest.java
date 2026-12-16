package io.casehub.neocortex.cognition.goal;

import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.smallrye.mutiny.Multi;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import io.smallrye.mutiny.Uni;
import java.time.Duration;

class LlmDeductiveGoalFormationStrategyTest {

    @Test
    void parsesMultiGoalJsonResponse() {
        var json = """
                [
                  {
                    "goalName": "seize-inheritance",
                    "description": "Eliminate benefactor to inherit wealth",
                    "reasoning": "Greed personality + belief about will + financial desperation",
                    "driveContributions": { "AUTONOMY": 0.9, "COMPETENCE": 0.4 }
                  },
                  {
                    "goalName": "cover-tracks",
                    "description": "Ensure no evidence links back",
                    "reasoning": "Self-preservation drive + past success covering up",
                    "driveContributions": { "AUTONOMY": 0.7 }
                  }
                ]""";
        var strategy = stubStrategy(json);
        var ctx = contextWithDrives();

        var proposals = strategy.propose(ctx);

        assertThat(proposals).hasSize(2);
        assertThat(proposals.get(0).goalName()).isEqualTo("seize-inheritance");
        assertThat(proposals.get(0).driveContributions()).containsEntry(DriveAxis.AUTONOMY, 0.9);
        assertThat(proposals.get(1).goalName()).isEqualTo("cover-tracks");
    }

    @Test
    void includesDispositionInPrompt() {
        var capturedPrompt = new String[1];
        var strategy = new LlmDeductiveGoalFormationStrategy(StubPipelines.create(init -> new AgentSession() {
            @Override public Multi<AgentEvent> query(String prompt) {
                capturedPrompt[0] = prompt;
                return Multi.createFrom().item(new AgentEvent.TextDelta("[]"));
            }
            @Override public Uni<Void> interrupt() { return Uni.createFrom().voidItem(); }
            @Override public void close(Duration timeout) {}
        }));
        var disposition = new DispositionAxes("collaborative", "flexible", "bold", "autonomous", "competing");
        var profile = new DriveProfile("a1", "t1",
                Map.of(DriveAxis.AUTONOMY, new DriveIntensity(DriveAxis.AUTONOMY, 0.9, "scheming")),
                0.9, DriveAxis.AUTONOMY, Instant.now());
        var ctx = new DeductiveFormationContext(
                "a1", "t1", profile, disposition,
                List.of("The will leaves everything to me"),
                List.of("I killed my partner and got away with it"),
                null, List.of(), 3);

        strategy.propose(ctx);

        assertThat(capturedPrompt[0]).contains("competing");
        assertThat(capturedPrompt[0]).contains("bold");
        assertThat(capturedPrompt[0]).contains("will leaves everything");
        assertThat(capturedPrompt[0]).contains("killed my partner");
        assertThat(capturedPrompt[0]).contains("AUTONOMY");
    }

    @Test
    void includesMoodInPrompt() {
        var capturedPrompt = new String[1];
        var strategy = new LlmDeductiveGoalFormationStrategy(StubPipelines.create(init -> new AgentSession() {
            @Override public Multi<AgentEvent> query(String prompt) {
                capturedPrompt[0] = prompt;
                return Multi.createFrom().item(new AgentEvent.TextDelta("[]"));
            }
            @Override public Uni<Void> interrupt() { return Uni.createFrom().voidItem(); }
            @Override public void close(Duration timeout) {}
        }));
        var mood = new MoodState("a1", "t1", Instant.now(), -0.5, 0.8, 0.3,
                "anxious", null, null, Map.of());
        var profile = new DriveProfile("a1", "t1", Map.of(), 0.0, DriveAxis.CURIOSITY, Instant.now());
        var ctx = new DeductiveFormationContext(
                "a1", "t1", profile, null, List.of(), List.of(), mood, List.of(), 3);

        strategy.propose(ctx);

        assertThat(capturedPrompt[0]).contains("pleasure=");
        assertThat(capturedPrompt[0]).contains("arousal=");
    }

    @Test
    void returnsEmptyOnLlmFailure() {
        var strategy = errorStrategy();
        assertThat(strategy.propose(contextWithDrives())).isEmpty();
    }

    @Test
    void returnsEmptyOnMalformedJson() {
        var strategy = stubStrategy("not json");
        assertThat(strategy.propose(contextWithDrives())).isEmpty();
    }

    /** Seen with a real model on 2026-12-16 (protocol section 34.3): 19 of 40 replies came inside a code fence. */
    @Test
    void readsAReplyWrappedInACodeFence() {
        var strategy = stubStrategy("```json\n[{\"goalName\":\"reconnect-with-mara\",\"description\":\"d\",\"reasoning\":\"r\","
                                    + "\"driveContributions\":{\"AFFILIATION\":0.9}}]\n```");
        var proposals = strategy.propose(contextWithDrives());
        assertThat(proposals).hasSize(1);
        assertThat(proposals.get(0).goalName()).isEqualTo("reconnect-with-mara");
        assertThat(proposals.get(0).driveContributions()).containsEntry(DriveAxis.AFFILIATION, 0.9);
    }

    @Test
    void readsAReplyWithWordsAroundTheList() {
        var strategy = stubStrategy("Here are the goals:\n[{\"goalName\":\"g\",\"description\":\"d\",\"reasoning\":\"r\"}]\nThat is all.");
        assertThat(strategy.propose(contextWithDrives())).extracting(DeductiveGoalProposal::goalName).containsExactly("g");
    }

    /** Also seen on 2026-12-16: a contribution given as null. It is left out; the goal is kept. */
    @Test
    void aNullContributionIsLeftOutAndTheGoalKept() {
        var strategy = stubStrategy("[{\"goalName\":\"g\",\"description\":\"d\",\"reasoning\":\"r\","
                                    + "\"driveContributions\":{\"AFFILIATION\":null,\"CURIOSITY\":0.4}}]");
        var proposals = strategy.propose(contextWithDrives());
        assertThat(proposals).hasSize(1);
        assertThat(proposals.get(0).driveContributions()).containsOnlyKeys(DriveAxis.CURIOSITY);
    }

    @Test
    void noOpReturnsEmpty() {
        var strategy = new NoOpDeductiveGoalFormationStrategy();
        assertThat(strategy.propose(contextWithDrives())).isEmpty();
    }

    @Test
    void handlesEmptyArrayResponse() {
        var strategy = stubStrategy("[]");
        assertThat(strategy.propose(contextWithDrives())).isEmpty();
    }

    @Test
    void skipsEntriesWithMissingGoalName() {
        var json = """
                [
                  { "description": "no name", "reasoning": "r", "driveContributions": {} },
                  { "goalName": "valid", "description": "d", "reasoning": "r", "driveContributions": { "CURIOSITY": 0.5 } }
                ]""";
        var strategy = stubStrategy(json);
        var proposals = strategy.propose(contextWithDrives());
        assertThat(proposals).hasSize(1);
        assertThat(proposals.get(0).goalName()).isEqualTo("valid");
    }

    private static DeductiveFormationContext contextWithDrives() {
        var profile = new DriveProfile("a1", "t1",
                Map.of(DriveAxis.AUTONOMY, new DriveIntensity(DriveAxis.AUTONOMY, 0.9, "scheming")),
                0.9, DriveAxis.AUTONOMY, Instant.now());
        return new DeductiveFormationContext(
                "a1", "t1", profile, null, List.of(), List.of(), null, List.of(), 3);
    }

    private static LlmDeductiveGoalFormationStrategy stubStrategy(String response) {
        var s = new LlmDeductiveGoalFormationStrategy(StubPipelines.create(init -> new AgentSession() {
            @Override public Multi<AgentEvent> query(String prompt) {
                return Multi.createFrom().item(new AgentEvent.TextDelta(response));
            }
            @Override public Uni<Void> interrupt() { return Uni.createFrom().voidItem(); }
            @Override public void close(Duration timeout) {}
        }));
        return s;
    }

    private static LlmDeductiveGoalFormationStrategy errorStrategy() {
        var s = new LlmDeductiveGoalFormationStrategy(StubPipelines.create(init -> new AgentSession() {
            @Override public Multi<AgentEvent> query(String prompt) {
                return Multi.createFrom().failure(new RuntimeException("LLM unavailable"));
            }
            @Override public Uni<Void> interrupt() { return Uni.createFrom().voidItem(); }
            @Override public void close(Duration timeout) {}
        }));
        return s;
    }
}
