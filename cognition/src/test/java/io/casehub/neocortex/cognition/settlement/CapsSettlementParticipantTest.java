package io.casehub.neocortex.cognition.settlement;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.ConvergenceType;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveJournal;
import io.casehub.neocortex.cognition.journal.EventRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class CapsSettlementParticipantTest {

    private AppraisalTickParticipant appraisalParticipant;
    private CapsEngine capsEngine;
    private CognitiveJournal journal;
    private CapsSettlementParticipant participant;

    @BeforeEach
    void setUp() {
        appraisalParticipant = mock(AppraisalTickParticipant.class);
        capsEngine = mock(CapsEngine.class);
        journal = mock(CognitiveJournal.class);
        participant = new CapsSettlementParticipant(appraisalParticipant, capsEngine, journal);
    }

    @Test
    void settlesOnFreshAppraisal() {
        var appraisal = new AppraisalResult(List.of(), List.of(), null);
        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.of(appraisal));
        when(appraisalParticipant.currentInputActivations("a1", "t1"))
                .thenReturn(Map.of("threat", 0.8));

        var state = mock(AgentCapsState.class);
        when(capsEngine.loadState("t1", "a1")).thenReturn(state);
        when(capsEngine.settle(eq(state), argThat(m -> !m.isEmpty())))
                .thenReturn(new SettlingResult(Map.of("fight", 0.6), 10,
                        ConvergenceType.CONVERGED, 0.9, List.of()));
        when(capsEngine.settle(state, Map.of()))
                .thenReturn(new SettlingResult(Map.of("fight", 0.1), 5,
                        ConvergenceType.CONVERGED, 0.5, List.of()));

        var context = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
        participant.tick(context);

        var settlement = participant.currentSettlement("a1", "t1");
        assertThat(settlement).isPresent();
        assertThat(settlement.get().activations()).containsEntry("fight", 0.6);
        assertThat(settlement.get().rest()).containsEntry("fight", 0.1);
        assertThat(settlement.get().inputs()).containsEntry("threat", 0.8);
        assertThat(settlement.get().convergenceType()).isEqualTo("CONVERGED");
    }

    @Test
    void skipsWithoutFreshAppraisal() {
        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.empty());

        var context = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
        participant.tick(context);

        assertThat(participant.currentSettlement("a1", "t1")).isEmpty();
        verify(capsEngine, never()).loadState(any(), any());
    }

    @Test
    void clearsCacheAtTickStart() {
        var appraisal = new AppraisalResult(List.of(), List.of(), null);
        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.of(appraisal));
        when(appraisalParticipant.currentInputActivations("a1", "t1"))
                .thenReturn(Map.of("threat", 0.5));
        var state = mock(AgentCapsState.class);
        when(capsEngine.loadState("t1", "a1")).thenReturn(state);
        when(capsEngine.settle(eq(state), any()))
                .thenReturn(new SettlingResult(Map.of(), 5, ConvergenceType.CONVERGED, 0.5, List.of()));

        var ctx1 = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
        participant.tick(ctx1);
        assertThat(participant.currentSettlement("a1", "t1")).isPresent();

        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.empty());
        var ctx2 = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
        participant.tick(ctx2);
        assertThat(participant.currentSettlement("a1", "t1")).isEmpty();
    }

    @Test
    void gracefulDegradationWhenNoAgentState() {
        var appraisal = new AppraisalResult(List.of(), List.of(), null);
        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.of(appraisal));
        when(appraisalParticipant.currentInputActivations("a1", "t1"))
                .thenReturn(Map.of("threat", 0.8));
        when(capsEngine.loadState("t1", "a1")).thenReturn(null);

        var context = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of());
        participant.tick(context);

        assertThat(participant.currentSettlement("a1", "t1")).isEmpty();
    }

    @Test
    void journalsCapsSettled() {
        var appraisal = new AppraisalResult(List.of(), List.of(), null);
        when(appraisalParticipant.freshResult("a1", "t1")).thenReturn(Optional.of(appraisal));
        when(appraisalParticipant.currentInputActivations("a1", "t1"))
                .thenReturn(Map.of("threat", 0.8));
        var state = mock(AgentCapsState.class);
        when(capsEngine.loadState("t1", "a1")).thenReturn(state);
        when(capsEngine.settle(eq(state), any()))
                .thenReturn(new SettlingResult(Map.of(), 10, ConvergenceType.CONVERGED, 0.9, List.of()));

        var eventRef = EventRef.tick(5);
        var context = new CognitionTickContext("a1", "t1", null, (a, t) -> Set.of(),
                null, null, null, null, eventRef);
        participant.tick(context);

        verify(journal).record(argThat(entry -> {
            if (!(entry instanceof CognitiveEntry.CapsSettled cs)) return false;
            return "t1".equals(cs.tenantId()) && "a1".equals(cs.agentId())
                    && eventRef.equals(cs.eventRef());
        }));
    }
}
