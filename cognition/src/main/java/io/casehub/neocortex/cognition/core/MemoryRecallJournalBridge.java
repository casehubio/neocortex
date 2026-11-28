package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveJournal;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognitive.observability.MemoryRecallObserver;

import java.time.Instant;

public class MemoryRecallJournalBridge implements MemoryRecallObserver {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private final CognitiveJournal journal;

    public MemoryRecallJournalBridge(CognitiveJournal journal) {
        this.journal = journal;
    }

    @Override
    public void onRecall(String agentId, String tenantId, int resultCount) {
        journal.record(new CognitiveEntry.MemoryRecalled(
                tenantId, agentId, EventRef.event("recall"), clock.instant(),
                "memory", resultCount));
    }
}
