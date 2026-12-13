package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.core.DefaultCognitiveResourcePool;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodTestClocks;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.usermodel.UserModelOrchestrator;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.cognitive.index.PersonalityProfile;
import io.casehub.platform.agent.session.SessionPipeline;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A core with a scripted appraisal strategy, a fake clock and the interaction dynamics wired.
 * No model is called anywhere.
 */
final class InteractionHarness {

    static final String TENANT = "t";
    static final String DEMAND = "Send me the quarterly report now.";
    static final String BACKGROUND = "The fridge hums in the corner.";
    static final String SMALL_TALK = "The weather is mild today.";
    static final String APOLOGY = "Sorry, I was wrong to keep pushing you.";
    static final String NEUTRAL_REMARK = "A neutral remark about the canteen menu.";
    /** A strong provocation: an intense, deliberate attack (anger 0.8, fully other-caused). */
    static final String THREAT = "I will ruin you, you worthless fool.";

    final MutableClock clock = new MutableClock(Instant.parse("2026-11-28T10:00:00Z"));
    final MoodOrchestrator mood = MoodTestClocks.create(MoodConfig.defaults(), clock);
    final DefaultCognitiveResourcePool pool;
    final InteractionDynamics dynamics;
    final CognitionCore core;
    final EffectiveCognitiveDefaults defaults;

    static PersonalityProfile profile(double hostility, double lability) {
        return new PersonalityProfile(null, null, null, null, List.of(
                new PersonalityFacet(PersonalityFacet.HOSTILITY, hostility, "test"),
                new PersonalityFacet(PersonalityFacet.EMOTIONAL_LABILITY, lability, "test")));
    }

    static CognitiveDefaults hostile(String agent) {return CognitiveDefaults.empty(agent).withPersonalityProfile(profile(0.9, 0.9));}

    static CognitiveDefaults calm(String agent) {return CognitiveDefaults.empty(agent).withPersonalityProfile(profile(0.1, 0.1));}

    static final class Options {
        CognitionConfig config = CognitionConfig.none().with("appraisal", true).with("mood", true)
                                                .with("interactionDynamics", true);
        List<CognitiveDefaults> profiles = new ArrayList<>();
        @Nullable SessionPipeline sessionPipeline;
        @Nullable UserModelOrchestrator userModel;
        io.casehub.neocortex.caps.@Nullable CapsEngine capsEngine;
        io.casehub.neocortex.cognition.journal.@Nullable CognitiveJournal journal;
        boolean wireDynamics = true;

        Options config(CognitionConfig c) {config = c; return this;}

        Options with(String flag, boolean on) {config = config.with(flag, on); return this;}

        Options profile(CognitiveDefaults d) {profiles.add(d); return this;}
    }

    InteractionHarness() {this(new Options());}

    InteractionHarness(Options o) {
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(anyString(), anyString())).thenAnswer(inv -> Optional.of(
                new DriveProfile(inv.getArgument(0), inv.getArgument(1), Map.of(), 0.0, DriveAxis.CURIOSITY, Instant.now())));
        defaults = EffectiveCognitiveDefaults.forTesting(o.profiles.toArray(new CognitiveDefaults[0]));
        pool = new DefaultCognitiveResourcePool(defaults, clock);
        dynamics = new InteractionDynamics(InteractionDynamicsConfig.defaults(), clock);
        var b = CognitivePipelineBuilder.create(mood, drives)
                .config(o.config)
                .effectiveDefaults(defaults)
                .appraisal(scripted(), new NoOpSalienceStrategy())
                .cognitiveResourcePool(pool)
                .sessionPipeline(o.sessionPipeline)
                .userModel(o.userModel)
                .capsEngine(o.capsEngine)
                .cognitiveJournal(o.journal);
        if (o.wireDynamics) {b.interactionDynamics(dynamics);}
        core = b.build();
        // Habituation recovery on the same clock whether or not the dynamics are wired.
        core.appraisalParticipant().setClock(clock);
    }

    /** Scripted appraisal: a fixed result per kind of observation. */
    static AppraisalStrategy scripted() {
        return ctx -> {
            String text = ctx.situation().narrative();
            if (text == null) {return AppraisalResult.empty();}
            if (text.contains("report")) {
                return new AppraisalResult(List.of(emotion(EmotionType.ANGER, 0.3)), List.of(), null, null,
                        Map.of(SecDimensions.RELEVANCE, 0.6, SecDimensions.CONDUCIVENESS, -0.3,
                               SecDimensions.CONTROLLABILITY, 0.6, SecDimensions.OTHER_AGENCY, 0.8,
                               SecDimensions.URGENCY, 0.4, SecDimensions.NOVELTY, 0.2));
            }
            if (text.contains("fridge")) {
                return new AppraisalResult(List.of(emotion(EmotionType.DISTRESS, 0.3)), List.of(), null);
            }
            if (text.contains("remark")) {
                // A neutral remark that carries its check vector, so impatience can reshape it.
                return new AppraisalResult(List.of(), List.of(), null, null,
                        Map.of(SecDimensions.RELEVANCE, 0.3, SecDimensions.CONDUCIVENESS, 0.0,
                               SecDimensions.CONTROLLABILITY, 0.6, SecDimensions.OTHER_AGENCY, 0.5,
                               SecDimensions.URGENCY, 0.0, SecDimensions.NOVELTY, 0.2));
            }
            if (text.contains("weather")) {
                return new AppraisalResult(List.of(emotion(EmotionType.INTEREST, 0.3)), List.of(), null);
            }
            if (text.toLowerCase().contains("sorry")) {
                return new AppraisalResult(List.of(emotion(EmotionType.JOY, 0.3)), List.of(), null);
            }
            if (text.contains("ruin you")) {
                return new AppraisalResult(List.of(emotion(EmotionType.ANGER, 0.8)), List.of(), null, null,
                        Map.of(SecDimensions.RELEVANCE, 0.9, SecDimensions.CONDUCIVENESS, -0.8,
                               SecDimensions.CONTROLLABILITY, 0.6, SecDimensions.OTHER_AGENCY, 1.0,
                               SecDimensions.URGENCY, 0.7, SecDimensions.NOVELTY, 0.4));
            }
            if (text.contains("insult")) {
                return new AppraisalResult(List.of(emotion(EmotionType.ANGER, 0.5)), List.of(), null);
            }
            return new AppraisalResult(List.of(emotion(EmotionType.INTEREST, 0.2)), List.of(), null);
        };
    }

    static CognitiveEmotion emotion(EmotionType type, double intensity) {
        return new CognitiveEmotion(type, intensity, "s", Instant.EPOCH, EmotionSource.INTRINSIC,
                                    AlmaPadTable.project(type, intensity));
    }

    /** One turn from {@code partner} (null for a background stimulus), then {@code gap} passes. */
    AppraisalResult turn(String agent, @Nullable String partner, String text, Duration gap) {
        core.tick(agent, TENANT, null, (a, t) -> Set.of(), text, partner, null);
        var result = core.appraisalParticipant().freshResult(agent, TENANT).orElse(AppraisalResult.empty());
        clock.advance(gap);
        return result;
    }

    AppraisalResult turn(String agent, @Nullable String partner, String text) {
        return turn(agent, partner, text, Duration.ofSeconds(30));
    }

    /** A tick with nothing observed. */
    void idle(String agent) {
        core.tick(agent, TENANT, null, (a, t) -> Set.of(), null, null, null);
    }

    InteractionPattern pattern(String agent, String partner) {
        return dynamics.pattern(agent, TENANT, partner).orElseThrow();
    }

    static double intensity(AppraisalResult r, EmotionType type) {
        return r.emotions().stream().filter(e -> e.type() == type).mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    static double angerFamily(AppraisalResult r) {
        return r.emotions().stream().filter(e -> InteractionDynamics.ANGER_FAMILY.contains(e.type()))
                .mapToDouble(CognitiveEmotion::intensity).max().orElse(0.0);
    }

    @Nullable String section(String agent) {
        return core.promptSections(agent, TENANT).stream()
                   .filter(s -> s instanceof InteractionDynamicsPromptSection)
                   .map(s -> s.render(new CognitionRenderContext(agent, TENANT, null)))
                   .filter(java.util.Objects::nonNull)
                   .findFirst().orElse(null);
    }

    static SessionPipeline regulationPipeline(String json) {
        var session = mock(io.casehub.platform.agent.session.ManagedSession.class);
        when(session.query(any())).thenReturn(io.smallrye.mutiny.Multi.createFrom()
                                                   .item(new io.casehub.platform.agent.AgentEvent.TextDelta(json)));
        var pipeline = mock(SessionPipeline.class);
        when(pipeline.openSession(any(), any(io.casehub.platform.agent.AgentSessionInit.class))).thenReturn(session);
        return pipeline;
    }
}
