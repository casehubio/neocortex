package io.casehub.neocortex.cognition.boot;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitionCoreFactory;
import io.casehub.neocortex.cognition.regulation.RegulationContext;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the default cognition beans in a real CDI container (Quarkus ArC, as a host runs them), with no host beans
 * beyond {@link MinimumHostBeans}, which are therefore what a host must provide. Booting at all means every
 * injection point resolved (ArC fails the build on an unsatisfied or ambiguous one). Then a core is built through
 * {@link CognitionCoreFactory}, its capability manifest is checked, and three ticks run (no real model: the
 * scripted model of the flow harness answers). The in-scope beans a cognitive host deploys (consolidation
 * scheduler and phases, CAPS, social inference) are checked to be present.
 *
 * <p>Each {@code CognitionBootSwitched*Test} boots again with one optional property switched from its default
 * (a profile below); Quarkus restarts the application for each. {@code @ObservesAsync} delivery is not relied on: methods are called directly.
 */
@QuarkusTest
public class CognitionBootTest {

    static final String TENANT = "boot";

    /** Capabilities that may be enabled but not wired by the factory with only the minimum host beans, and why. */
    static final Map<String, String> MAY_BE_UNWIRED = Map.of(
            "journal", "per-tick cognitive journal: host-supplied (no default bean)",
            "snapshot-store", "per-tick pipeline snapshots: host-supplied (cognitive-observability)",
            "entity-knowledge", "needs a CognitiveProfile bean; no default bean (a host constructs one over its stores)",
            "perspective-comparison", "needs a CognitiveProfile bean, as entity-knowledge",
            "domain-activation", "needs a DomainActivation bean (cognitive-index); no default bean",
            // A5: the situation classifier is the LLM one in caps-llm-classifier, not a cognition dependency;
            // with no classifier on the classpath the manifest rightly reports these unwired (no keyword default).
            "behavioral", "needs a SituationClassifier bean (caps-llm-classifier on the classpath)",
            "caps-situations", "needs a SituationClassifier bean (caps-llm-classifier on the classpath)",
            "ambivalence", "needs AmbivalenceDetectionPhase and AmbivalenceDetectionConfig beans");

    record SwitchedBean(Class<?> type, String ifMissing) {}

    /** Build-time properties ({@code @IfBuildProperty}) and the bean each adds, with its value when unset. */
    static final Map<String, SwitchedBean> SWITCHED_BEANS = Map.of(
            "casehub.cognition.hygiene-adaptation.enabled",
            new SwitchedBean(io.casehub.neocortex.cognition.memory.HygieneAdaptationPhase.class, "false"),
            "casehub.mindmap.consolidation.edge-inference.enabled",
            new SwitchedBean(io.casehub.neocortex.mindmap.intelligence.consolidation.EdgeInferencePhase.class, "false"),
            "casehub.mindmap.goals.llm.enabled",
            new SwitchedBean(io.casehub.neocortex.mindmap.intelligence.goal.LlmCognitiveGoalRecognizer.class, "true"));

    /** Properties that switch off a subsystem the config enables, so the manifest rightly reports it unwired. */
    static final Map<String, String> PROPERTY_SUBSYSTEMS = Map.of(
            "casehub.cognition.dissonance.enabled", "dissonance",
            "casehub.cognition.belief-revision.enabled", "belief-revision");

    /** Run-time properties that opt in to a capability the factory otherwise leaves out, and that capability. */
    static final Map<String, String> OPT_IN_PROPERTIES = Map.of(
            "casehub.cognition.proactive-regulation.enabled", "proactive-regulation");

    @Inject CognitionCoreFactory factory;
    @Inject @Any Instance<Object> beans;

    @Test
    void theDefaultBeansResolveAndACoreBuildsAndTicks() {
        assertThat(problems()).isEmpty();
    }

    /** Every problem found, as text naming it; empty when the boot is sound. */
    List<String> problems() {
        var out = new ArrayList<String>();
        CognitionCore core;
        try {
            core = factory.create(CognitionConfig.all());
        } catch (RuntimeException e) {
            out.add("factory.create threw " + e);
            return out;
        }
        var config = org.eclipse.microprofile.config.ConfigProvider.getConfig();
        // A subsystem the config enables but its property switches off is reported unwired, as it should be.
        var switchedOff = new java.util.HashSet<String>();
        PROPERTY_SUBSYSTEMS.forEach((property, subsystem) -> {
            if (config.getOptionalValue(property, String.class).orElse("true").equals("false")) {switchedOff.add(subsystem);}
        });
        for (var c : core.capabilityManifest()) {
            if (c.enabled() && !c.wired() && !MAY_BE_UNWIRED.containsKey(c.name()) && !switchedOff.contains(c.name())) {
                out.add("enabled but unwired: " + c.name() + " (" + c.note() + ")");
            }
        }
        // An opt-in capability is live exactly when its property says so (W10: the factory reads the property).
        OPT_IN_PROPERTIES.forEach((property, capability) -> {
            boolean on = config.getOptionalValue(property, Boolean.class).orElse(false);
            boolean live = core.capabilityManifest().stream().anyMatch(c -> c.name().equals(capability) && c.live());
            if (on != live) {out.add(property + "=" + on + " but " + capability + (live ? " is live" : " is not live"));}
        });
        for (var type : List.of(io.casehub.neocortex.mindmap.intelligence.consolidation.ConsolidationScheduler.class,
                                io.casehub.neocortex.mindmap.intelligence.consolidation.ExperienceConsolidationPhase.class,
                                io.casehub.neocortex.mindmap.intelligence.consolidation.BehavioralSynthesisPhase.class,
                                io.casehub.neocortex.caps.CapsEngine.class)) {
            if (!beans.select(type).isResolvable()) {out.add("no single bean for " + type.getSimpleName());}
        }
        // The action-emotion path (manifest action-emotions): the observer bean and the default sink bean exist,
        // and the sink records into the mood orchestrator the factory's core ticks.
        if (!beans.select(io.casehub.neocortex.mindmap.intelligence.ActionAppraisalObserver.class).isResolvable()) {
            out.add("no single bean for ActionAppraisalObserver");
        }
        var actionSink = beans.select(io.casehub.neocortex.mindmap.ActionEmotionSink.class);
        if (!actionSink.isResolvable()) {
            out.add("no single bean for ActionEmotionSink");
        } else {
            var now = java.time.Instant.now();
            var pride = io.casehub.neocortex.cognitive.EmotionType.PRIDE;
            boolean before = core.mood().currentMood("action-probe", TENANT).isPresent();
            actionSink.get().onActionEmotions(
                    new io.casehub.neocortex.mindmap.ActionContext("action-probe", "action-probe", TENANT, "turn-1", "probe",
                            null, io.casehub.neocortex.mindmap.ActionOutcome.SUCCESS, 0.5,
                            io.casehub.neocortex.cognitive.PadProjection.NEUTRAL, null, now),
                    List.of(new io.casehub.neocortex.cognitive.CognitiveEmotion(pride, 0.5, "action-probe", now,
                            io.casehub.neocortex.cognitive.EmotionSource.INTRINSIC,
                            io.casehub.neocortex.cognitive.AlmaPadTable.project(pride, 0.5))));
            if (before || core.mood().currentMood("action-probe", TENANT).isEmpty()) {
                out.add("the ActionEmotionSink bean does not record into the core's mood orchestrator");
            }
        }
        // Social inference is not a bean: the factory falls back to exact in-memory inference.
        if (core.socialBeliefs() == null) {out.add("social inference not wired by the factory");}
        // A build-time switch adds or removes its bean.
        SWITCHED_BEANS.forEach((property, bean) -> {
            boolean on = config.getOptionalValue(property, String.class).orElse(bean.ifMissing()).equals("true");
            if (beans.select(bean.type()).isResolvable() != on) {
                out.add(property + "=" + on + " but bean " + bean.type().getSimpleName() + (on ? " absent" : " present"));
            }
        });
        var phases = beans.select(io.casehub.neocortex.mindmap.intelligence.consolidation.ConsolidationPhase.class);
        if (!phases.iterator().hasNext()) {out.add("no consolidation phases");}
        var descriptor = AgentDescriptor.builder().agentId("ava").name("ava").description("boot").version("1.0")
                .slot("boot").tenancyId(TENANT)
                .disposition(AgentDisposition.builder().socialOrient("collaborative").ruleFollowing("principled")
                                             .riskAppetite("measured").autonomy("semi-autonomous")
                                             .conflictMode("compromising").build())
                .build();
        try {
            for (int i = 0; i < 3; i++) {
                String observation = i == 1 ? "friendly: Sam welcomed you" : null;
                core.tick("ava", TENANT, descriptor, (a, t) -> Set.of("sam"), observation, "sam",
                          new RegulationContext(null, List.of("sam"), null));
            }
        } catch (RuntimeException e) {
            out.add("tick threw " + e);
        }
        return out;
    }

    // ------------------------------------------------------------------ one optional property at a time

    abstract static class Switched implements QuarkusTestProfile {
        abstract Map<String, String> switched();

        @Override
        public Map<String, String> getConfigOverrides() {return switched();}
    }

    public static class HygieneAdaptation extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.hygiene-adaptation.enabled", "true");}
    }

    public static class EdgeInference extends Switched {
        Map<String, String> switched() {return Map.of("casehub.mindmap.consolidation.edge-inference.enabled", "true");}
    }

    public static class CommunitySummary extends Switched {
        Map<String, String> switched() {return Map.of("casehub.mindmap.consolidation.community-summary.enabled", "true");}
    }

    public static class Habit extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.habit.enabled", "true");}
    }

    public static class ProactiveRegulation extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.proactive-regulation.enabled", "true");}
    }

    public static class DissonanceOff extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.dissonance.enabled", "false");}
    }

    public static class BeliefRevisionOff extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.belief-revision.enabled", "false");}
    }

    public static class ColdStartOff extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.cold-start.enabled", "false");}
    }

    public static class SocialRegulationOff extends Switched {
        Map<String, String> switched() {return Map.of("casehub.cognition.regulation.social.enabled", "false");}
    }

    public static class LlmGoalsOff extends Switched {
        Map<String, String> switched() {return Map.of("casehub.mindmap.goals.llm.enabled", "false");}
    }
}
