package io.casehub.neocortex.cognition.search;

import io.casehub.neocortex.cognition.appraisal.ActionReadiness;
import io.casehub.neocortex.cognition.appraisal.ActionTendency;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.appraisal.HabituationState;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.drive.CuriosityChannel;
import io.casehub.neocortex.cognition.drive.CuriosityDrive;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.gut.GutFeelingParticipant;
import io.casehub.neocortex.cognition.gut.GutValence;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.HabituationConfig;
import io.casehub.neocortex.cognitive.SearchBudgetConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DERIVED-phase tick participant computing a 4-dimensional search budget
 * from personality baseline + transient cognitive state.
 * <p>
 * Reads already-composed outputs from DriveOrchestrator, AppraisalTickParticipant,
 * GutFeelingParticipant, and MoodOrchestrator. Does not compose motivations itself
 * (Mischel & Shoda, 1995 constraint satisfaction; Frijda, 1986 control precedence).
 * <p>
 * Per-parameter logistic activation extending CapsSettler's bare logistic with
 * tunable steepness k and midpoint x0. Laterality has a threat-collapse floor
 * (Frijda, 1986 approach/avoidance). Convergence has a pathological floor
 * (Davis & Nolen-Hoeksema, 1998 perseveration).
 */
public class SearchBudgetTickParticipant implements CognitionTickParticipant {

    private final DriveOrchestrator driveOrchestrator;
    private final @Nullable AppraisalTickParticipant appraisalParticipant;
    private final @Nullable GutFeelingParticipant gutFeelingParticipant;
    private final @Nullable MoodOrchestrator moodOrchestrator;
    private final CognitiveDefaultsRegistry defaultsRegistry;
    private final @Nullable CognitionConfig cognitionConfig;
    private final @Nullable CuriosityDrive curiosityDrive;

    private final ConcurrentHashMap<String, SearchBudget> results = new ConcurrentHashMap<>();

    public SearchBudgetTickParticipant(
            DriveOrchestrator driveOrchestrator,
            @Nullable AppraisalTickParticipant appraisalParticipant,
            @Nullable GutFeelingParticipant gutFeelingParticipant,
            @Nullable MoodOrchestrator moodOrchestrator,
            CognitiveDefaultsRegistry defaultsRegistry,
            @Nullable CognitionConfig cognitionConfig,
            @Nullable CuriosityDrive curiosityDrive) {
        this.driveOrchestrator = driveOrchestrator;
        this.appraisalParticipant = appraisalParticipant;
        this.gutFeelingParticipant = gutFeelingParticipant;
        this.moodOrchestrator = moodOrchestrator;
        this.defaultsRegistry = defaultsRegistry;
        this.cognitionConfig = cognitionConfig;
        this.curiosityDrive = curiosityDrive;
    }

    @Override
    public void tick(CognitionTickContext context) {
        String agentId  = context.agentId();
        String tenantId = context.tenantId();
        String key      = agentId + ":" + tenantId;
        results.remove(key);

        var driveOpt = driveOrchestrator.currentDrives(agentId, tenantId);
        if (driveOpt.isEmpty()) {return;}
        DriveProfile profile = driveOpt.get();

        var defaults = defaultsRegistry.forAgentOrDefaults(agentId);
        SearchBudgetConfig config = defaults.searchBudgetConfig() != null
                                    ? defaults.searchBudgetConfig() : SearchBudgetConfig.defaults();

        double    compositeIntensity = profile.compositeMotivation();
        DriveAxis dominant           = profile.dominantDrive();

        double threatIntensity = threatIntensity(agentId, tenantId);
        double moodPleasure    = moodPleasure(agentId, tenantId);
        var    gutValence      = gutValence(agentId, tenantId);

        HabituationState habituation =
                appraisalParticipant != null ? appraisalParticipant.currentHabituation(agentId, tenantId) : null;
        HabituationConfig habConfig =
                defaults.habituationConfig() != null ? defaults.habituationConfig() : null;
        double arousal = arousalScore(agentId, tenantId);

        double breadth    = computeBreadth(compositeIntensity, dominant, config, moodPleasure, gutValence);
        double laterality = computeLaterality(compositeIntensity, dominant, config, threatIntensity);
        double depth      = computeDepth(compositeIntensity, dominant, config);
        double convergence = computeConvergence(compositeIntensity, dominant, config, gutValence,
                                                habituation, habConfig, arousal);

        // Channel modulation — additive, after base computation
        if (curiosityDrive != null && config.channelModulation() != null) {
            var channel = curiosityDrive.lastChannel();
            if (channel != null) {
                var mod = config.channelModulation();
                if (channel.focus() == CuriosityChannel.FocusType.SPECIFIC) {
                    depth += channel.gapProximity() * mod.specificDepthBoost();
                    breadth -= channel.gapProximity() * mod.specificBreadthPenalty();
                } else {
                    breadth += mod.diversiveBreadthBoost();
                    laterality += mod.diversiveLateralityBoost();
                    convergence -= mod.diversiveConvergencePenalty();
                }
                if (channel.hedonic() == CuriosityChannel.HedonicType.D_TYPE) {
                    convergence += mod.deprivationConvergenceBoost();
                } else if (channel.hedonic() == CuriosityChannel.HedonicType.BLENDED) {
                    convergence += mod.deprivationConvergenceBoost() * 0.5;
                }
                laterality += (1.0 - channel.comprehension()) * mod.lowComprehensionLateralityBoost();
                convergence += channel.comprehension() * mod.highComprehensionConvergenceBoost();
            }
        }

        SearchMotivation source = determineSource(profile, threatIntensity);

        results.put(key, new SearchBudget(
                clamp01(breadth), clamp01(laterality), clamp01(depth), clamp01(convergence),
                source, false, Instant.now()));
    }

    public Optional<SearchBudget> currentBudget(String agentId, String tenantId) {
        return Optional.ofNullable(results.get(agentId + ":" + tenantId));
    }

    // --- per-parameter computation ---

    private double computeBreadth(double intensity, DriveAxis dominant,
                                  SearchBudgetConfig config, double moodPleasure,
                                  @Nullable GutValence gut) {
        double base = logistic(intensity, config.breadthSteepness(), config.breadthMidpoint());
        if (dominant == DriveAxis.CURIOSITY) base += 0.15;
        if (dominant == DriveAxis.AFFILIATION) base += 0.08;
        if (moodPleasure > 0.1) base += moodPleasure * 0.1;
        if (gut == GutValence.APPROACH) base += 0.05;
        return base;
    }

    private double computeLaterality(double intensity, DriveAxis dominant,
                                     SearchBudgetConfig config, double threatIntensity) {
        if (threatIntensity > config.lateralityThreatFloor()) return 0.0;
        double base = logistic(intensity, config.lateralitySteepness(), config.lateralityMidpoint());
        if (dominant == DriveAxis.CURIOSITY) base += 0.1;
        if (dominant == DriveAxis.AUTONOMY) base += 0.08;
        return base;
    }

    private double computeDepth(double intensity, DriveAxis dominant, SearchBudgetConfig config) {
        double base = logistic(intensity, config.depthSteepness(), config.depthMidpoint());
        if (dominant == DriveAxis.COMPETENCE) base += 0.15;
        if (dominant == DriveAxis.AUTONOMY) base += 0.1;
        if (dominant == DriveAxis.AFFILIATION) base -= 0.1;
        return base;
    }

    private double computeConvergence(double intensity, DriveAxis dominant,
                                      SearchBudgetConfig config, @Nullable GutValence gut,
                                      @Nullable HabituationState habituation,
                                      @Nullable HabituationConfig habConfig,
                                      double arousalScore) {
        double base = logistic(intensity, config.convergenceSteepness(), config.convergenceMidpoint());
        if (dominant == DriveAxis.CURIOSITY) {base -= 0.1;}
        if (dominant == DriveAxis.COMPETENCE) {base += 0.1;}
        if (dominant == DriveAxis.AFFILIATION) {base += 0.1;}
        if (dominant == DriveAxis.AUTONOMY) {base -= 0.08;}
        if (gut == GutValence.AVOID) {base += 0.1;}

        if (habituation != null && habConfig != null) {
            boolean anyFailure = habituation.observationCounts().entrySet().stream()
                                            .anyMatch(e -> e.getValue() > habConfig.repetitionTolerance()
                                                           && habituation.noveltyScores().getOrDefault(e.getKey(), 1.0)
                                                              > habConfig.noveltyThreshold());
            if (arousalScore + (anyFailure ? 1.0 : 0.0) > config.pathologicalThreshold()) {
                base = 0.0;
            }
        }
        return base;
    }

    // --- source selection (Frijda control precedence) ---

    private SearchMotivation determineSource(DriveProfile profile, double threatIntensity) {
        double maxDriveIntensity = profile.drives().values().stream()
                .mapToDouble(d -> d.intensity()).max().orElse(0.0);

        if (threatIntensity > maxDriveIntensity) return SearchMotivation.THREAT;
        return SearchMotivation.fromDriveAxis(profile.dominantDrive());
    }

    // --- input accessors ---

    private double threatIntensity(String agentId, String tenantId) {
        if (appraisalParticipant == null) return 0.0;
        return appraisalParticipant.currentResult(agentId, tenantId)
                .map(r -> r.actionTendencies().stream()
                        .filter(t -> t.readiness() == ActionReadiness.AVOIDANCE)
                        .mapToDouble(ActionTendency::intensity)
                        .max().orElse(0.0))
                .orElse(0.0);
    }

    private double moodPleasure(String agentId, String tenantId) {
        if (moodOrchestrator == null) return 0.0;
        return moodOrchestrator.currentMood(agentId, tenantId)
                .map(m -> m.pleasure())
                .orElse(0.0);
    }

    private @Nullable GutValence gutValence(String agentId, String tenantId) {
        if (gutFeelingParticipant == null) return null;
        return gutFeelingParticipant.currentResult(agentId, tenantId)
                .map(g -> g.valence())
                .orElse(null);
    }

    private double arousalScore(String agentId, String tenantId) {
        if (appraisalParticipant == null) {return 0.0;}
        return appraisalParticipant.currentResult(agentId, tenantId)
                                   .map(r -> {
                                       if (r.emotions().isEmpty()) {return 0.0;}
                                       double totalIntensity = r.emotions().stream()
                                                                .mapToDouble(e -> e.intensity()).sum();
                                       if (totalIntensity <= 0) {return 0.0;}
                                       return r.emotions().stream()
                                               .mapToDouble(e -> e.intensity() * e.pad().arousal())
                                               .sum() / totalIntensity;
                                   })
                                   .orElse(0.0);
    }


    // --- activation functions ---

    static double logistic(double x, double k, double midpoint) {
        return 1.0 / (1.0 + Math.exp(-k * (x - midpoint)));
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
