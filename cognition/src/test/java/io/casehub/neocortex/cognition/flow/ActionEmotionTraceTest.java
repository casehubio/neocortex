package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.core.ActionEmotionMoodBridge;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveEntry.SignalHop;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognition.mood.EmotionCentre;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodSignal;
import io.casehub.neocortex.cognition.world.CognitiveWorld;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionSource;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceRecorded;
import io.casehub.neocortex.memory.experience.Outcome;
import io.casehub.neocortex.mindmap.ActionAppraisal;
import io.casehub.neocortex.mindmap.ActionEmotionSink;
import io.casehub.neocortex.mindmap.intelligence.ActionAppraisalObserver;
import io.casehub.neocortex.mindmap.intelligence.NoOpActionAppraisal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The emotions a host's {@code ActionAppraisal} returns for a recorded outcome reach the mood of the agent
 * who appraised, once, by the mapping the appraisal of an observed event uses, and nowhere else. Checked on
 * both assembly paths: on the factory path the sink is the default bean ({@code CognitionOrchestratorDefaults});
 * on the builder path the host constructs it over the mood orchestrator it gave the builder. On both the host
 * constructs the observer and hands it the outcome it recorded (a container delivers {@code ExperienceRecorded}
 * to the observer bean instead).
 */
class ActionEmotionTraceTest {

    static final Duration STEP = Duration.ofMinutes(20);
    static final EventRef ACTION = EventRef.event("action:turn-1");
    /** What the stub appraisal returns: one emotion the scripted appraisal of this arc never produces. */
    static final CognitiveEmotion PRIDE = new CognitiveEmotion(EmotionType.PRIDE, 0.6, AVA, FlowHost.START,
            EmotionSource.INTRINSIC, AlmaPadTable.project(EmotionType.PRIDE, 0.6));
    static final CognitiveEmotion ADMIRATION = new CognitiveEmotion(EmotionType.ADMIRATION, 0.4, BEN, FlowHost.START,
            EmotionSource.ATTRIBUTED, AlmaPadTable.project(EmotionType.ADMIRATION, 0.4));

    /** One run of the arc: the host, what its journal recorded, and ava's mood at the end. */
    record Arc(FlowHost host, SignalTraceTest.Run run, double[] avaMood, double[] benMood) {

        List<SignalHop> actionPushes() {return run.hops(ActionEmotionMoodBridge.HOP);}

        List<SignalHop> actionSignals() {
            return run.hops("mood.signal").stream()
                      .filter(s -> ActionEmotionMoodBridge.SOURCE.equals(s.notes().get("cause"))).toList();
        }
    }

    /** The sink as each path supplies it. */
    static ActionEmotionSink sink(FlowHost h) {
        return h.path == FlowHost.Path.FACTORY
               ? h.beans.get(ActionEmotionSink.class)
               : new ActionEmotionMoodBridge(h.beans.get(MoodOrchestrator.class), h.journal, h.clock);
    }

    /** The host records ava's outcome and hands it to the observer, as a container would deliver the event. */
    static Consumer<FlowHost> outcome(ActionAppraisal appraisal, Map<String, String> metadata) {
        return h -> {
            var observer = new ActionAppraisalObserver(h.mindMap, appraisal,
                    h.beans.get(EffectiveCognitiveDefaults.class), sink(h));
            observer.onExperienceRecorded(new ExperienceRecorded(
                    new Outcome(AVA, TENANT, "case-1", "turn-1", h.clock.instant(), "finished the report", 0.9,
                            metadata, "success", "report"), "mem-outcome"));
        };
    }

    /**
     * Two observed steps each for ava and ben, then {@code betweenSteps} (the outcome, or what a control does
     * in its place), then a quiet step each (one mood tick, which applies what is waiting) and an observed one.
     */
    static Arc arc(FlowHost.Path path, Consumer<FlowHost> betweenSteps) {
        var h = new FlowHost(path, CognitionConfig.all());
        h.step(AVA, STEP, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        h.step(BEN, STEP, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        h.step(AVA, STEP, "aversive", "Mara mocked you in front of everyone", "mara");
        h.step(BEN, STEP, "cold", "Sam ignored your greeting", "sam");
        betweenSteps.accept(h);
        h.step(AVA, STEP, null, null, null);
        h.step(BEN, STEP, null, null, null);
        h.step(AVA, STEP, "friendly", "Sam asked how your work was going", "sam");
        return new Arc(h, new SignalTraceTest.Run(h, List.copyOf(h.journal.entries()), Map.of()),
                       mood(h, AVA), mood(h, BEN));
    }

    static double[] mood(FlowHost h, String agent) {
        var m = h.core.mood().currentMood(agent, TENANT).orElseThrow();
        return new double[]{m.pleasure(), m.arousal(), m.dominance()};
    }

    /** What the appraisal-to-mood bridge records for {@code emotions}: their centre, each axis held in [-2, 2]. */
    static double[] bridgePush(List<CognitiveEmotion> emotions) {
        var centre = EmotionCentre.signal(emotions);
        return new double[]{Math.max(-2, Math.min(2, centre[0])), Math.max(-2, Math.min(2, centre[1])),
                            Math.max(-2, Math.min(2, centre[2]))};
    }

    // ------------------------------------------------------------------ the emotion reaches mood, once

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void oneReturnedEmotionPushesTheAppraisingAgentsMoodOnceByTheBridgesMapping(FlowHost.Path path) {
        var arc = arc(path, outcome(ctx -> List.of(PRIDE), Map.of()));
        double[] want = bridgePush(List.of(PRIDE));

        // One push, for ava, at the outcome, carrying the emotion and the bridge's value for it.
        assertThat(arc.actionPushes()).as("pushes of action emotions in the whole run").hasSize(1);
        var push = arc.actionPushes().get(0);
        assertThat(push.agentId()).isEqualTo(AVA);
        assertThat(push.eventRef()).isEqualTo(ACTION);
        assertThat(push.values()).containsEntry("emotion.PRIDE", 0.6)
                                 .containsEntry("push.p", want[0]).containsEntry("push.a", want[1]).containsEntry("push.d", want[2]);

        // One mood signal under the distinct cause, equal to the push.
        assertThat(arc.actionSignals()).as("mood signals with cause " + ActionEmotionMoodBridge.SOURCE).hasSize(1);
        var signal = arc.actionSignals().get(0);
        assertThat(signal.agentId()).isEqualTo(AVA);
        assertThat(signal.eventRef()).isEqualTo(ACTION);
        assertThat(signal.notes()).containsEntry("kind", "DirectShift");
        assertThat(signal.values()).containsEntry("p", want[0]).containsEntry("a", want[1]).containsEntry("d", want[2]);

        // The mood tick that follows applies that one signal and nothing else.
        var entries = arc.run().entries();
        var tick = entries.subList(entries.indexOf(signal), entries.size()).stream()
                          .filter(e -> e instanceof SignalHop h && h.agentId().equals(AVA) && h.hop().equals("mood.tick"))
                          .map(SignalHop.class::cast).findFirst().orElseThrow();
        assertThat(tick.values()).containsEntry("signals", 1.0)
                                 .containsEntry("delta.p", want[0]).containsEntry("delta.a", want[1]).containsEntry("delta.d", want[2]);

        // The trace's own conservation check holds with the new signal in it.
        var conservation = SignalTraceTest.cases().stream()
                .filter(c -> c.name().equals("emotion->mood x conservation: the mood tick applies the sum of the signals since the last tick"))
                .findFirst().orElseThrow();
        assertThat(conservation.check().apply(arc.run())).as(conservation.name()).isNull();
    }

    /**
     * Mood ends where it ends when the host records, in place of the outcome, the signal the appraisal bridge
     * records for the same emotion (its centre as a {@code DirectShift}): the action path adds nothing of its own.
     */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void moodMovesByExactlyWhatTheAppraisalBridgeGivesForThatEmotion(FlowHost.Path path) {
        var withOutcome = arc(path, outcome(ctx -> List.of(PRIDE), Map.of()));
        double[] want = bridgePush(List.of(PRIDE));
        var control = arc(path, h -> h.core.mood().record(
                new MoodSignal.DirectShift(want[0], want[1], want[2], "appraisal-emotions"), AVA, TENANT));
        var without = arc(path, h -> {});

        assertThat(withOutcome.avaMood()).as("ava's mood, outcome against the bridge's signal recorded directly")
                .containsExactly(control.avaMood());
        assertThat(withOutcome.avaMood()).as("the emotion moved mood at all").isNotEqualTo(without.avaMood());
    }

    // ------------------------------------------------------------------ and is added nowhere else

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void theEmotionIsNotInTheFeltEmotionsAndIsNotRegulated(FlowHost.Path path) {
        var withOutcome = arc(path, outcome(ctx -> List.of(PRIDE), Map.of()));
        var without = arc(path, h -> {});

        // Premise: this arc's own appraisals never produce the stub's emotion type.
        assertThat(without.run().allHops()).noneMatch(h -> h.values().containsKey("emotion.PRIDE"));
        // The only hop that carries it is the push.
        assertThat(withOutcome.run().allHops().stream().filter(h -> h.values().containsKey("emotion.PRIDE")).map(SignalHop::hop))
                .containsExactly(ActionEmotionMoodBridge.HOP);
        // The outcome adds exactly the push and its mood signal to the trace: no appraisal, regulation,
        // coping or drive entry more than the run without it has.
        assertThat(kinds(withOutcome)).as("journal entries by kind").isEqualTo(kindsPlus(without,
                "hop:" + ActionEmotionMoodBridge.HOP, "hop:mood.signal"));
        // The felt emotions and the regulation of every step are the same with and without the outcome up to
        // the quiet step (after it mood differs, and mood is in the appraisal's context).
        assertThat(feltAndRegulated(withOutcome, 2)).isEqualTo(feltAndRegulated(without, 2));
        assertThat(withOutcome.run().of(CognitiveEntry.AppraisalRecorded.class))
                .filteredOn(a -> a.result() != null)
                .allSatisfy(a -> assertThat(a.result().emotions()).noneMatch(e -> e.type() == EmotionType.PRIDE));
        // And another agent in the tenant is untouched.
        assertThat(SignalTraceTest.agentHops(withOutcome.run(), BEN)).isEqualTo(SignalTraceTest.agentHops(without.run(), BEN));
        assertThat(withOutcome.benMood()).containsExactly(without.benMood());
    }

    /**
     * The second context is ava's appraisal of ben's action: its emotions are ava's too. Ben, the target,
     * receives nothing.
     */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void theAppraisalOfAnotherAgentsActionPushesTheAppraisersMoodNotTheTargets(FlowHost.Path path) {
        var arc = arc(path, outcome(ctx -> List.of(ctx.isSelfAction() ? PRIDE : ADMIRATION),
                                    Map.of(ExperienceAttributeKeys.TARGET_AGENT, BEN)));
        var without = arc(path, h -> {});

        assertThat(arc.actionPushes()).as("one push for each appraisal that returned an emotion").hasSize(2);
        assertThat(arc.actionPushes()).allSatisfy(p -> assertThat(p.agentId()).isEqualTo(AVA));
        assertThat(arc.actionPushes().get(0).values()).containsKey("emotion.PRIDE");
        assertThat(arc.actionPushes().get(1).values()).containsKey("emotion.ADMIRATION");
        assertThat(arc.actionPushes().get(1).notes()).containsEntry("acting", BEN);
        assertThat(SignalTraceTest.agentHops(arc.run(), BEN)).isEqualTo(SignalTraceTest.agentHops(without.run(), BEN));
        assertThat(arc.benMood()).containsExactly(without.benMood());
    }

    // ------------------------------------------------------------------ the default changes nothing

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void withTheDefaultNoOpAppraisalNothingChanges(FlowHost.Path path) {
        var noOp = arc(path, outcome(new NoOpActionAppraisal(), Map.of(ExperienceAttributeKeys.TARGET_AGENT, BEN)));
        var without = arc(path, h -> {});

        assertThat(noOp.actionPushes()).isEmpty();
        assertThat(SignalTraceTest.canonical(noOp.run().entries())).as("the whole journal")
                .isEqualTo(SignalTraceTest.canonical(without.run().entries()));
        assertThat(noOp.avaMood()).containsExactly(without.avaMood());
        assertThat(noOp.benMood()).containsExactly(without.benMood());
    }

    // ------------------------------------------------------------------ the save point

    /** A push that waits for the next mood tick is in the save point (the mood orchestrator's pending signals). */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void aPushWaitingForTheNextTickRoundTripsThroughTheSavePoint(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all());
        h.step(AVA, STEP, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        outcome(ctx -> List.of(PRIDE), Map.of()).accept(h);
        var world = CognitiveWorld.of(h.core, TENANT).with("cbr", h.cbr).agents(AVA).clock(h.clock);
        var saved = world.capture();
        double[] want = bridgePush(List.of(PRIDE));
        assertThat(h.core.snapshot(AVA, TENANT).mood().pendingSignals()).as("pending mood signals in the save point")
                .anySatisfy(s -> {
                    assertThat(s.cause()).isEqualTo(ActionEmotionMoodBridge.SOURCE);
                    assertThat(new double[]{s.pleasureDelta(), s.arousalDelta(), s.dominanceDelta()}).containsExactly(want);
                });

        h.step(AVA, STEP, null, null, null);
        double[] first = mood(h, AVA);
        world.restore(saved);
        h.step(AVA, STEP, null, null, null);
        assertThat(mood(h, AVA)).as("mood after the quiet step, restored run against the first").containsExactly(first);

        // And the push was in it: a restore of a save point taken before the outcome ends elsewhere.
        var h2 = new FlowHost(path, CognitionConfig.all());
        h2.step(AVA, STEP, "friendly", "Sam welcomed you warmly and helped with your work", "sam");
        h2.step(AVA, STEP, null, null, null);
        assertThat(first).as("mood with the push against mood without it").isNotEqualTo(mood(h2, AVA));
    }

    // ------------------------------------------------------------------ helpers

    /** How many journal entries of each kind the run recorded (hops by hop name, the rest by entry type). */
    static Map<String, Long> kinds(Arc arc) {
        var out = new java.util.TreeMap<String, Long>();
        for (var e : arc.run().entries()) {
            out.merge(e instanceof SignalHop h ? "hop:" + h.hop() : e.getClass().getSimpleName(), 1L, Long::sum);
        }
        return out;
    }

    static Map<String, Long> kindsPlus(Arc arc, String... extra) {
        var out = new java.util.TreeMap<>(kinds(arc));
        for (var k : extra) {out.merge(k, 1L, Long::sum);}
        return out;
    }

    /** The first {@code n} appraisal and regulation entries of ava, as text. */
    static List<String> feltAndRegulated(Arc arc, int n) {
        var appraisals = arc.run().of(CognitiveEntry.AppraisalRecorded.class).stream()
                            .filter(a -> a.agentId().equals(AVA)).limit(n).map(a -> String.valueOf(a.result()));
        var regulations = arc.run().of(CognitiveEntry.RegulationDecided.class).stream()
                             .filter(r -> r.agentId().equals(AVA)).limit(n).map(r -> String.valueOf(r.result()));
        return java.util.stream.Stream.concat(appraisals, regulations).toList();
    }
}
