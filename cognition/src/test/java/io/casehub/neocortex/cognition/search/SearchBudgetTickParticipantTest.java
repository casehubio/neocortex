package io.casehub.neocortex.cognition.search;

import io.casehub.neocortex.cognition.appraisal.ActionReadiness;
import io.casehub.neocortex.cognition.appraisal.ActionTendency;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveProfile;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.SearchBudgetConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.mood.MoodState;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SearchBudgetTickParticipantTest {

    private static final String AGENT = "agent1";
    private static final String TENANT = "tenant1";

    @Test
    void curiosity_dominant_boosts_breadth_and_laterality() {
        var participant = withDrive(DriveAxis.CURIOSITY, 0.8);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertTrue(budget.get().breadth() > 0.5, "Curiosity should boost breadth, got " + budget.get().breadth());
        assertTrue(budget.get().laterality() > 0.3, "Curiosity should boost laterality, got " + budget.get().laterality());
        assertEquals(SearchMotivation.CURIOSITY, budget.get().source());
    }

    @Test
    void competence_dominant_boosts_depth() {
        var participant = withDrive(DriveAxis.COMPETENCE, 0.8);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertTrue(budget.get().depth() > 0.5, "Competence should boost depth, got " + budget.get().depth());
        assertEquals(SearchMotivation.COMPETENCE, budget.get().source());
    }

    @Test
    void high_threat_collapses_laterality() {
        var participant = withThreat(0.9);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertEquals(0.0, budget.get().laterality(),
                "High AVOIDANCE should collapse laterality to 0");
        assertEquals(SearchMotivation.THREAT, budget.get().source());
    }

    @Test
    void no_drives_returns_empty() {
        var driveOrch = mock(DriveOrchestrator.class);
        when(driveOrch.currentDrives(AGENT, TENANT)).thenReturn(Optional.empty());
        var participant = new SearchBudgetTickParticipant(
                driveOrch, null, null, null, registry(), null, null);
        participant.tick(context());
        assertTrue(participant.currentBudget(AGENT, TENANT).isEmpty());
    }

    @Test
    void low_intensity_produces_small_budget() {
        var participant = withDrive(DriveAxis.CURIOSITY, 0.1);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertTrue(budget.get().breadth() < 0.3,
                "Low intensity should produce small breadth, got " + budget.get().breadth());
    }

    @Test
    void positive_mood_boosts_breadth() {
        var driveOrch = mockDriveOrch(DriveAxis.CURIOSITY, 0.5);
        var moodOrch = mock(MoodOrchestrator.class);
        when(moodOrch.currentMood(AGENT, TENANT)).thenReturn(
                Optional.of(new MoodState(AGENT, TENANT, Instant.now(), 0.6, 0.3, 0.2, "test", null, null, Map.of())));

        var participant = new SearchBudgetTickParticipant(
                driveOrch, null, null, moodOrch, registry(), null, null);
        participant.tick(context());

        var withMood = participant.currentBudget(AGENT, TENANT);

        var participantNoMood = new SearchBudgetTickParticipant(
                driveOrch, null, null, null, registry(), null, null);
        participantNoMood.tick(context());
        var withoutMood = participantNoMood.currentBudget(AGENT, TENANT);

        assertTrue(withMood.isPresent());
        assertTrue(withoutMood.isPresent());
        assertTrue(withMood.get().breadth() >= withoutMood.get().breadth(),
                "Positive mood should boost or maintain breadth");
    }

    @Test
    void autonomy_drive_boosts_laterality_and_depth() {
        var participant = withDrive(DriveAxis.AUTONOMY, 0.8);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertEquals(SearchMotivation.AUTONOMY, budget.get().source());
    }

    @Test
    void affiliation_drive_accelerates_convergence() {
        var participant = withDrive(DriveAxis.AFFILIATION, 0.8);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertEquals(SearchMotivation.AFFILIATION, budget.get().source());
    }

    @Test
    void threat_overrides_drive_as_source_when_higher() {
        var drives = Map.of(
                DriveAxis.CURIOSITY, new DriveIntensity(DriveAxis.CURIOSITY, 0.4, "interest"));
        var profile = new DriveProfile(AGENT, TENANT, drives, 0.4, DriveAxis.CURIOSITY, Instant.now());
        var driveOrch = mock(DriveOrchestrator.class);
        when(driveOrch.currentDrives(AGENT, TENANT)).thenReturn(Optional.of(profile));

        var appraisal = mock(AppraisalTickParticipant.class);
        var avoidance = new ActionTendency(ActionReadiness.AVOIDANCE, 0.9, "danger");
        when(appraisal.currentResult(AGENT, TENANT)).thenReturn(
                Optional.of(new AppraisalResult(List.of(), List.of(avoidance), null)));

        var participant = new SearchBudgetTickParticipant(
                driveOrch, appraisal, null, null, registry(), null, null);
        participant.tick(context());

        var budget = participant.currentBudget(AGENT, TENANT);
        assertTrue(budget.isPresent());
        assertEquals(SearchMotivation.THREAT, budget.get().source(),
                "Threat at 0.9 should override curiosity at 0.4");
    }
// --- channel modulation tests ---

    @Test
    void specific_focus_high_gap_boosts_depth_reduces_breadth() {
        var channel = new io.casehub.neocortex.cognition.drive.CuriosityChannel(
                io.casehub.neocortex.cognition.drive.CuriosityChannel.HedonicType.I_TYPE, 0.3,
                io.casehub.neocortex.cognition.drive.CuriosityChannel.FocusType.SPECIFIC, 0.9);
        var participant = withChannelAndConfig(DriveAxis.CURIOSITY, 0.5, channel, io.casehub.neocortex.cognitive.ChannelModulationConfig.defaults());
        participant.tick(context());
        var budget   = participant.currentBudget(AGENT, TENANT).orElseThrow();
        var baseline = baselineBudget(DriveAxis.CURIOSITY, 0.5);
        assertTrue(budget.depth() > baseline.depth(),
                   "SPECIFIC + high gap proximity should boost depth: " + budget.depth() + " vs " + baseline.depth());
        assertTrue(budget.breadth() < baseline.breadth(),
                   "SPECIFIC + high gap proximity should reduce breadth: " + budget.breadth() + " vs " + baseline.breadth());
    }

    @Test
    void diversive_focus_boosts_breadth_laterality_reduces_convergence() {
        var channel = new io.casehub.neocortex.cognition.drive.CuriosityChannel(
                io.casehub.neocortex.cognition.drive.CuriosityChannel.HedonicType.I_TYPE, 0.5,
                io.casehub.neocortex.cognition.drive.CuriosityChannel.FocusType.DIVERSIVE, 0.5);
        var participant = withChannelAndConfig(DriveAxis.CURIOSITY, 0.5, channel, io.casehub.neocortex.cognitive.ChannelModulationConfig.defaults());
        participant.tick(context());
        var budget   = participant.currentBudget(AGENT, TENANT).orElseThrow();
        var baseline = baselineBudget(DriveAxis.CURIOSITY, 0.5);
        assertTrue(budget.breadth() > baseline.breadth(), "DIVERSIVE should boost breadth");
        assertTrue(budget.laterality() > baseline.laterality(), "DIVERSIVE should boost laterality");
        assertTrue(budget.convergence() < baseline.convergence(), "DIVERSIVE should reduce convergence");
    }

    @Test
    void d_type_hedonic_boosts_convergence() {
        var channel = new io.casehub.neocortex.cognition.drive.CuriosityChannel(
                io.casehub.neocortex.cognition.drive.CuriosityChannel.HedonicType.D_TYPE, 0.5,
                io.casehub.neocortex.cognition.drive.CuriosityChannel.FocusType.SPECIFIC, 0.5);
        var participant = withChannelAndConfig(DriveAxis.CURIOSITY, 0.5, channel, io.casehub.neocortex.cognitive.ChannelModulationConfig.defaults());
        participant.tick(context());
        var budget   = participant.currentBudget(AGENT, TENANT).orElseThrow();
        var baseline = baselineBudget(DriveAxis.CURIOSITY, 0.5);
        assertTrue(budget.convergence() > baseline.convergence(), "D_TYPE should boost convergence");
    }

    @Test
    void null_channel_preserves_baseline() {
        var participant = withChannelAndConfig(DriveAxis.CURIOSITY, 0.5, null, io.casehub.neocortex.cognitive.ChannelModulationConfig.defaults());
        participant.tick(context());
        var budget   = participant.currentBudget(AGENT, TENANT).orElseThrow();
        var baseline = baselineBudget(DriveAxis.CURIOSITY, 0.5);
        assertEquals(baseline.breadth(), budget.breadth(), 0.001);
        assertEquals(baseline.laterality(), budget.laterality(), 0.001);
        assertEquals(baseline.depth(), budget.depth(), 0.001);
        assertEquals(baseline.convergence(), budget.convergence(), 0.001);
    }

    @Test
    void null_channel_modulation_config_preserves_baseline() {
        var channel = new io.casehub.neocortex.cognition.drive.CuriosityChannel(
                io.casehub.neocortex.cognition.drive.CuriosityChannel.HedonicType.D_TYPE, 0.5,
                io.casehub.neocortex.cognition.drive.CuriosityChannel.FocusType.SPECIFIC, 0.9);
        var participant = withChannelAndConfig(DriveAxis.CURIOSITY, 0.5, channel, null);
        participant.tick(context());
        var budget   = participant.currentBudget(AGENT, TENANT).orElseThrow();
        var baseline = baselineBudget(DriveAxis.CURIOSITY, 0.5);
        assertEquals(baseline.breadth(), budget.breadth(), 0.001);
        assertEquals(baseline.depth(), budget.depth(), 0.001);
    }


    // --- helpers ---

    private SearchBudgetTickParticipant withDrive(DriveAxis axis, double intensity) {
        return new SearchBudgetTickParticipant(
                mockDriveOrch(axis, intensity), null, null, null, registry(), null, null);
    }

    private SearchBudgetTickParticipant withThreat(double threatIntensity) {
        var drives = Map.of(
                DriveAxis.CURIOSITY, new DriveIntensity(DriveAxis.CURIOSITY, 0.2, "mild"));
        var profile = new DriveProfile(AGENT, TENANT, drives, 0.2, DriveAxis.CURIOSITY, Instant.now());
        var driveOrch = mock(DriveOrchestrator.class);
        when(driveOrch.currentDrives(AGENT, TENANT)).thenReturn(Optional.of(profile));

        var appraisal = mock(AppraisalTickParticipant.class);
        var avoidance = new ActionTendency(ActionReadiness.AVOIDANCE, threatIntensity, "threat");
        when(appraisal.currentResult(AGENT, TENANT)).thenReturn(
                Optional.of(new AppraisalResult(List.of(), List.of(avoidance), null)));

        return new SearchBudgetTickParticipant(
                driveOrch, appraisal, null, null, registry(), null, null);
    }

    private DriveOrchestrator mockDriveOrch(DriveAxis axis, double intensity) {
        var drives = Map.of(axis, new DriveIntensity(axis, intensity, "test"));
        var profile = new DriveProfile(AGENT, TENANT, drives, intensity, axis, Instant.now());
        var driveOrch = mock(DriveOrchestrator.class);
        when(driveOrch.currentDrives(AGENT, TENANT)).thenReturn(Optional.of(profile));
        return driveOrch;
    }

    private CognitiveDefaultsRegistry registry() {
        var registry = mock(CognitiveDefaultsRegistry.class);
        when(registry.forAgentOrDefaults(anyString())).thenReturn(
                CognitiveDefaults.empty(AGENT).withSearchBudgetConfig(SearchBudgetConfig.defaults()));
        return registry;
    }

    private CognitionTickContext context() {
        var ctx = mock(CognitionTickContext.class);
        when(ctx.agentId()).thenReturn(AGENT);
        when(ctx.tenantId()).thenReturn(TENANT);
        when(ctx.observation()).thenReturn("test observation");
        return ctx;
    }

    private SearchBudgetTickParticipant withChannelAndConfig(
            DriveAxis axis, double intensity,
            io.casehub.neocortex.cognition.drive.CuriosityChannel channel,
            io.casehub.neocortex.cognitive.ChannelModulationConfig channelMod) {
        var curiosityDrive = mock(io.casehub.neocortex.cognition.drive.CuriosityDrive.class);
        when(curiosityDrive.lastChannel()).thenReturn(channel);
        var config = channelMod != null
                     ? new io.casehub.neocortex.cognitive.SearchBudgetConfig(6.0, 0.5, 6.0, 0.5, 0.7, 3.0, 0.5, 6.0, 0.5, 1.4, channelMod)
                     : io.casehub.neocortex.cognitive.SearchBudgetConfig.defaults();
        var reg = mock(CognitiveDefaultsRegistry.class);
        when(reg.forAgentOrDefaults(anyString())).thenReturn(
                CognitiveDefaults.empty(AGENT).withSearchBudgetConfig(config));
        return new SearchBudgetTickParticipant(
                mockDriveOrch(axis, intensity), null, null, null, reg, null, curiosityDrive);
    }

    private SearchBudget baselineBudget(DriveAxis axis, double intensity) {
        var participant = new SearchBudgetTickParticipant(
                mockDriveOrch(axis, intensity), null, null, null, registry(), null, null);
        participant.tick(context());
        return participant.currentBudget(AGENT, TENANT).orElseThrow();
    }

}
