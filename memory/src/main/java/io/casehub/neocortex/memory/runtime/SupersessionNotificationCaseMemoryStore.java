package io.casehub.neocortex.memory.runtime;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.DelegatingCaseMemoryStore;
import io.casehub.neocortex.memory.MemoryReinstated;
import io.casehub.neocortex.memory.MemorySuperseded;
import jakarta.annotation.Priority;
import jakarta.decorator.Decorator;
import jakarta.decorator.Delegate;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Any;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;

/**
 * Fires {@link MemorySuperseded} / {@link MemoryReinstated} after a memory store superseded or
 * reinstated a memory, as {@code SupersessionNotificationCbrRecordStore} does for CBR records. Events
 * carry the time of this clock (the injected {@link Clock} bean when there is one); the store's own
 * {@code supersededAt} comes from the store.
 */
@Decorator
@Priority(44)
public class SupersessionNotificationCaseMemoryStore extends DelegatingCaseMemoryStore {
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(SupersessionNotificationCaseMemoryStore.class.getName());

    private final Event<MemorySuperseded> supersededEvent;
    private final Event<MemoryReinstated> reinstatedEvent;
    private final Clock clock;

    @Inject
    public SupersessionNotificationCaseMemoryStore(@Delegate @Any CaseMemoryStore delegate,
                                                   Event<MemorySuperseded> supersededEvent,
                                                   Event<MemoryReinstated> reinstatedEvent,
                                                   jakarta.enterprise.inject.Instance<Clock> clocks) {
        this(delegate, supersededEvent, reinstatedEvent,
             clocks != null && clocks.isResolvable() ? clocks.get() : Clock.systemUTC());
    }

    SupersessionNotificationCaseMemoryStore(CaseMemoryStore delegate,
                                            Event<MemorySuperseded> supersededEvent,
                                            Event<MemoryReinstated> reinstatedEvent,
                                            Clock clock) {
        super(delegate);
        this.supersededEvent = supersededEvent;
        this.reinstatedEvent = reinstatedEvent;
        this.clock = clock;
    }

    @Override
    public boolean supersede(String memoryId, String supersedingMemoryId, String reason, String tenantId) {
        boolean result = delegate.supersede(memoryId, supersedingMemoryId, reason, tenantId);
        if (result) {
            safeFire(supersededEvent, new MemorySuperseded(tenantId, memoryId, supersedingMemoryId, reason,
                                                           Instant.now(clock)));
        }
        return result;
    }

    @Override
    public boolean reinstate(String memoryId, String tenantId) {
        boolean result = delegate.reinstate(memoryId, tenantId);
        if (result) {
            safeFire(reinstatedEvent, new MemoryReinstated(tenantId, memoryId, Instant.now(clock)));
        }
        return result;
    }

    private static <T> void safeFire(Event<T> event, T payload) {
        try {
            event.fire(payload);
        } catch (Exception e) {
            LOG.log(java.util.logging.Level.WARNING, "CDI event notification failed", e);
        }
    }
}
