package io.casehub.neocortex.memory.inmem;

import io.casehub.neocortex.cognitive.PrincipalVisibility;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryCapability;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryPermissions;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.MemoryRetentionPolicy;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.StoreAllResult;
import io.casehub.neocortex.memory.Subject;
import io.casehub.platform.api.identity.CurrentPrincipal;
import io.micrometer.core.annotation.Timed;
import io.quarkus.arc.Arc;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Alternative
@Priority(10)
@ApplicationScoped
public class InMemoryMemoryStore implements CaseMemoryStore,
        io.casehub.neocortex.cognitive.world.Snapshottable<io.casehub.neocortex.memory.MemoryStoreSnapshot> {

    @Override
    public java.util.Set<MemoryCapability> capabilities() {
        return java.util.Set.of(
            MemoryCapability.CHRONOLOGICAL_ORDER,
            MemoryCapability.DOMAIN_SCOPED,
            MemoryCapability.CASE_SCOPED,
            MemoryCapability.SINCE_FILTER,
            MemoryCapability.BATCH_STORE,
            MemoryCapability.ERASE_BY_ID,
            MemoryCapability.ERASE_ENTITY,
            MemoryCapability.ERASE_DOMAIN_CASE,
            MemoryCapability.CROSS_TENANT_ERASE,
            MemoryCapability.SCAN,
            MemoryCapability.DISCOVER_TENANTS,
            MemoryCapability.PURGE,
            MemoryCapability.ENRICH_ATTRIBUTES,
            MemoryCapability.UPDATE_TEXT,
            MemoryCapability.SUPERSESSION
        );
    }


    // Sorted by tenant, subject and domain, so iteration over buckets is the same in every run.
    private final java.util.concurrent.ConcurrentSkipListMap<BucketKey, CopyOnWriteArrayList<Memory>> store
        = new java.util.concurrent.ConcurrentSkipListMap<>(java.util.Comparator
                .comparing(BucketKey::tenantId).thenComparing(BucketKey::subjectId)
                .thenComparing(k -> k.domain().name()));
    private volatile io.casehub.neocortex.cognitive.world.IdSource ids = io.casehub.neocortex.memory.MonotonicId::generate;
    private final CurrentPrincipal principal;
    private volatile java.time.Clock clock;

    /** Supersession state by memoryId (ids are unique across tenants); entries of erased memories are dropped. */
    private record Supersession(String tenantId, Instant supersededAt, String supersedingMemoryId,
                                String reason, Instant reinstatedAt) {
        boolean active() { return supersededAt != null; }
    }
    private final ConcurrentHashMap<String, Supersession> supersession = new ConcurrentHashMap<>();

    private boolean isSuperseded(Memory m) {
        var s = supersession.get(m.memoryId());
        return s != null && s.active();
    }

    @Inject
    public InMemoryMemoryStore(CurrentPrincipal principal) {
        this(principal, java.time.Clock.systemUTC());
    }

    /** As {@link #InMemoryMemoryStore(CurrentPrincipal)}, with {@code createdAt}, salience and purge cut-offs read from {@code clock}. */
    public InMemoryMemoryStore(CurrentPrincipal principal, java.time.Clock clock) {
        this.principal = principal;
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    /**
     * As {@link #InMemoryMemoryStore(CurrentPrincipal, java.time.Clock)}, with memory ids from {@code ids}
     * instead of {@code MonotonicId}. Ids must sort in the order they are handed out (scan order is
     * id order), as a {@link io.casehub.neocortex.cognitive.world.SequenceIdSource}'s do.
     */
    public InMemoryMemoryStore(CurrentPrincipal principal, java.time.Clock clock,
                               io.casehub.neocortex.cognitive.world.IdSource ids) {
        this(principal, clock);
        this.ids = java.util.Objects.requireNonNull(ids, "ids");
    }

    /** Replaces the source of memory ids (see the three-argument constructor). */
    public void setIdSource(io.casehub.neocortex.cognitive.world.IdSource ids) {
        this.ids = java.util.Objects.requireNonNull(ids, "ids");
    }

    /** Replaces the clock that stamps {@code createdAt} and drives salience and purge cut-offs. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    private boolean requestContextActive() {
        var c = Arc.container();
        return c == null || c.requestContext().isActive();
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "store"})
    @Override
    public String store(MemoryInput input) {
        MemoryPermissions.assertTenant(input.tenantId(), principal, requestContextActive());
        String memoryId = ids.next();
        Memory memory = new Memory(
                memoryId, input.subject(), input.domain(), input.tenantId(),
                input.caseId(), input.text(), input.attributes(), clock.instant(),
                input.confidence(), input.pleasure(), input.arousal(), input.dominance(),
                input.principalId(), input.sharedWith());

        store.computeIfAbsent(
                new BucketKey(input.tenantId(), input.subject().id(), input.domain()),
                k -> new CopyOnWriteArrayList<>()
                             ).add(memory);
        return memoryId;
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "storeAll"})
    @Override
    public StoreAllResult storeAll(List<MemoryInput> inputs) {
        if (inputs.isEmpty()) return StoreAllResult.empty();
        inputs.forEach(i -> MemoryPermissions.assertTenant(i.tenantId(), principal, requestContextActive()));
        return new StoreAllResult(List.copyOf(inputs.stream().map(this::store).toList()), List.of());
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "query"})
    @Override
    public List<Memory> query(MemoryQuery query) {
        MemoryPermissions.assertTenant(query.tenantId(), principal, requestContextActive());
        var filtered = query.subjects().stream()
                            .flatMap(subject -> store.getOrDefault(
                                             new BucketKey(query.tenantId(), subject.id(), query.domain()),
                                             new CopyOnWriteArrayList<>()
                                                                  ).stream()
                                    )
                            .filter(m -> query.includeSuperseded() || !isSuperseded(m))
                            .filter(m -> query.caseId() == null || query.caseId().equals(m.caseId()))
                            .filter(m -> query.since() == null || !m.createdAt().isBefore(query.since()))
                            .filter(m -> query.question() == null
                                         || m.text().toLowerCase().contains(query.question().toLowerCase()))
                            .filter(m -> PrincipalVisibility.isVisible(query.callerPrincipalId() != null ? query.callerPrincipalId().value() : null, m.principalId() != null ? m.principalId().value() : null, m.sharedWith()));

        if (query.order() == MemoryOrder.SALIENCE) {
            Instant now = clock.instant();
            return filtered
                           .sorted((a, b) -> Double.compare(salience(b, now), salience(a, now)))
                           .limit(query.limit())
                           .toList();
        }
        return filtered
                       .sorted(Comparator.comparing(Memory::createdAt).reversed())
                       .limit(query.limit())
                       .toList();
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "erase"})
    @Override
    public int erase(EraseRequest request) {
        MemoryPermissions.assertTenant(request.tenantId(), principal, requestContextActive());
        final var key     = new BucketKey(request.tenantId(), request.subject().id(), request.domain());
        final var removed = new AtomicInteger();
        store.computeIfPresent(key, (k, memories) -> {
            final var remaining = new CopyOnWriteArrayList<>(memories.stream()
                                                                     .filter(m -> request.caseId() != null && !request.caseId().equals(m.caseId()))
                                                                     .toList());
            removed.set(memories.size() - remaining.size());
            return remaining;
        });
        dropSupersessionOfErased();
        return removed.get();
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "eraseById"})
    @Override
    public void eraseById(String memoryId, Subject subject, String tenantId) {
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        store.entrySet().stream()
             .filter(e -> e.getKey().tenantId().equals(tenantId)
                          && e.getKey().subjectId().equals(subject.id()))
             .forEach(e -> e.getValue().removeIf(m -> m.memoryId().equals(memoryId)));
        dropSupersessionOfErased();
    }

    @Deprecated(forRemoval = true)
    @Override
    public void eraseById(String memoryId, String entityId, String tenantId) {
        eraseById(memoryId, Subject.of("unknown", entityId), tenantId);
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "eraseSubject"})
    @Override
    public int eraseSubject(Subject subject, String tenantId) {
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        final var count = new AtomicInteger();
        store.entrySet().removeIf(e -> {
            if (e.getKey().tenantId().equals(tenantId) && e.getKey().subjectId().equals(subject.id())) {
                count.addAndGet(e.getValue().size());
                return true;
            }
            return false;
        });
        dropSupersessionOfErased();
        return count.get();
    }

    @Deprecated(forRemoval = true)
    @Override
    public int eraseEntity(String entityId, String tenantId) {
        return eraseSubject(Subject.of("unknown", entityId), tenantId);
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "eraseSubjectAcrossTenants"})
    @Override
    public int eraseSubjectAcrossTenants(Subject subject, Set<String> tenantIds) {
        MemoryPermissions.assertCrossTenantAdmin(principal);
        var count = new AtomicInteger();
        store.entrySet().removeIf(e -> {
            if (tenantIds.contains(e.getKey().tenantId()) && e.getKey().subjectId().equals(subject.id())) {
                count.addAndGet(e.getValue().size());
                return true;
            }
            return false;
        });
        dropSupersessionOfErased();
        return count.get();
    }

    @Deprecated(forRemoval = true)
    @Override
    public int eraseEntityAcrossTenants(String entityId, Set<String> tenantIds) {
        return eraseSubjectAcrossTenants(Subject.of("unknown", entityId), tenantIds);
    }


    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "scan"})
    @Override
    public java.util.List<Memory> scan(MemoryScanRequest request) {
        return scan(request, null);
    }

    /** The subject restriction is applied with the other filters, before the limit. */
    @Override
    public java.util.List<Memory> scanSubject(MemoryScanRequest request, String subjectId) {
        return scan(request, java.util.Objects.requireNonNull(subjectId, "subjectId"));
    }

    private java.util.List<Memory> scan(MemoryScanRequest request, String subjectId) {
        requireCapability(MemoryCapability.SCAN);
        MemoryPermissions.assertTenant(request.tenantId(), principal, requestContextActive());
        var all = new java.util.ArrayList<Memory>();
        for (var entry : store.entrySet()) {
            if (!entry.getKey().tenantId().equals(request.tenantId())) {continue;}
            if (request.domain() != null && !entry.getKey().domain().name().equals(request.domain())) {continue;}
            for (Memory m : entry.getValue()) {
                if (!request.includeSuperseded() && isSuperseded(m)) {continue;}
                if (subjectId != null && (m.subject() == null || !subjectId.equals(m.subject().id()))) {continue;}
                if (request.attributeKey() != null
                    && !request.attributeValue().equals(m.attributes().get(request.attributeKey()))) {continue;}
                if (request.callerPrincipalId() != null
                    && !PrincipalVisibility.isVisible(request.callerPrincipalId().value(),
                                                      m.principalId() != null ? m.principalId().value() : null,
                                                      m.sharedWith())) {continue;}
                if (request.afterMemoryId() != null) {
                    int cmp = m.memoryId().compareTo(request.afterMemoryId());
                    if (request.newestFirst() ? cmp >= 0 : cmp <= 0) {continue;}
                }
                all.add(m);
            }
        }
        // Contract: keyset order over memoryId (MonotonicId = insertion order).
        Comparator<Memory> byId = Comparator.comparing(Memory::memoryId);
        all.sort(request.newestFirst() ? byId.reversed() : byId);
        if (all.size() > request.limit()) {all = new java.util.ArrayList<>(all.subList(0, request.limit()));}
        return List.copyOf(all);
    }

    @Timed(value = "casehub.memory.inmem", histogram = true, extraTags = {"operation", "discoverTenants"})
    @Override
    public Set<String> discoverTenants(String attributeKey, String attributeValue) {
        if ((attributeKey == null) != (attributeValue == null)) {
            throw new IllegalArgumentException(
                "attributeKey and attributeValue must both be null or both be non-null");
        }
        MemoryPermissions.assertCrossTenantAdmin(principal);
        return store.values().stream()
            .flatMap(List::stream)
            .filter(m -> attributeKey == null
                || attributeValue.equals(m.attributes().get(attributeKey)))
            .map(Memory::tenantId)
            .collect(Collectors.toUnmodifiableSet());
    }


    // --- supersession ---

    private java.util.Optional<Memory> find(String memoryId, String tenantId) {
        for (var entry : store.entrySet()) {
            if (!entry.getKey().tenantId().equals(tenantId)) {continue;}
            for (Memory m : entry.getValue()) {
                if (m.memoryId().equals(memoryId)) {return java.util.Optional.of(m);}
            }
        }
        return java.util.Optional.empty();
    }

    /** Supersession times are read from this store's clock. */
    @Override
    public boolean supersede(String memoryId, String supersedingMemoryId, String reason, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        if (find(memoryId, tenantId).isEmpty()) {return false;}
        var changed = new java.util.concurrent.atomic.AtomicBoolean();
        supersession.compute(memoryId, (k, old) -> {
            if (old != null && old.active()) {return old;}
            changed.set(true);
            return new Supersession(tenantId, clock.instant(), supersedingMemoryId, reason,
                                    old != null ? old.reinstatedAt() : null);
        });
        return changed.get();
    }

    @Override
    public boolean reinstate(String memoryId, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        if (find(memoryId, tenantId).isEmpty()) {return false;}
        var changed = new java.util.concurrent.atomic.AtomicBoolean();
        supersession.computeIfPresent(memoryId, (k, old) -> {
            if (!old.active() || !old.tenantId().equals(tenantId)) {return old;}
            changed.set(true);
            return new Supersession(tenantId, null, null, null, clock.instant());
        });
        return changed.get();
    }

    @Override
    public io.casehub.neocortex.memory.MemorySupersessionStatus getSupersessionStatus(String memoryId, String tenantId) {
        java.util.Objects.requireNonNull(memoryId, "memoryId required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        if (find(memoryId, tenantId).isEmpty()) {return io.casehub.neocortex.memory.MemorySupersessionStatus.NOT_SUPERSEDED;}
        var s = supersession.get(memoryId);
        if (s == null) {return new io.casehub.neocortex.memory.MemorySupersessionStatus(memoryId, false, null, null, null, null);}
        return new io.casehub.neocortex.memory.MemorySupersessionStatus(memoryId, s.active(), s.supersededAt(),
                                                                         s.supersedingMemoryId(), s.reason(), s.reinstatedAt());
    }

    @Override
    public List<io.casehub.neocortex.memory.MemorySupersessionStatus> findSupersededMemories(
            io.casehub.neocortex.memory.MemoryDomain domain, String tenantId) {
        java.util.Objects.requireNonNull(domain, "domain required");
        java.util.Objects.requireNonNull(tenantId, "tenantId required");
        MemoryPermissions.assertTenant(tenantId, principal, requestContextActive());
        var out = new java.util.ArrayList<io.casehub.neocortex.memory.MemorySupersessionStatus>();
        for (var entry : store.entrySet()) {
            if (!entry.getKey().tenantId().equals(tenantId) || !entry.getKey().domain().equals(domain)) {continue;}
            for (Memory m : entry.getValue()) {
                var s = supersession.get(m.memoryId());
                if (s != null && s.active()) {
                    out.add(new io.casehub.neocortex.memory.MemorySupersessionStatus(m.memoryId(), true, s.supersededAt(),
                                                                                      s.supersedingMemoryId(), s.reason(), s.reinstatedAt()));
                }
            }
        }
        out.sort(Comparator.comparing(io.casehub.neocortex.memory.MemorySupersessionStatus::memoryId));
        return List.copyOf(out);
    }

    /** Drops supersession entries whose memory has been erased, so erasure leaves nothing behind. */
    private void dropSupersessionOfErased() {
        if (supersession.isEmpty()) {return;}
        var live = new java.util.HashSet<String>();
        store.values().forEach(list -> list.forEach(m -> live.add(m.memoryId())));
        supersession.keySet().retainAll(live);
    }

    // --- save point ---

    @Override
    public Class<io.casehub.neocortex.memory.MemoryStoreSnapshot> snapshotType() {
        return io.casehub.neocortex.memory.MemoryStoreSnapshot.class;
    }

    /** Every memory of the tenant, superseded ones included, ordered by id. */
    @Override
    public synchronized io.casehub.neocortex.memory.MemoryStoreSnapshot snapshot(String tenantId) {
        java.util.Objects.requireNonNull(tenantId, "tenantId");
        var entries = new java.util.ArrayList<io.casehub.neocortex.memory.MemoryStoreSnapshot.Entry>();
        for (var e : store.entrySet()) {
            if (!e.getKey().tenantId().equals(tenantId)) {continue;}
            for (Memory m : e.getValue()) {
                var sup = supersession.get(m.memoryId());
                entries.add(new io.casehub.neocortex.memory.MemoryStoreSnapshot.Entry(
                        m.memoryId(), m.subject().type(), m.subject().id(), m.domain().name(), m.caseId(), m.text(),
                        m.attributes(), m.createdAt(), m.confidence(), m.pleasure(), m.arousal(), m.dominance(),
                        m.principalId() != null ? m.principalId().value() : null, List.copyOf(m.sharedWith()),
                        sup != null ? sup.supersededAt() : null, sup != null ? sup.supersedingMemoryId() : null,
                        sup != null ? sup.reason() : null, sup != null ? sup.reinstatedAt() : null));
            }
        }
        entries.sort(Comparator.comparing(io.casehub.neocortex.memory.MemoryStoreSnapshot.Entry::memoryId));
        return new io.casehub.neocortex.memory.MemoryStoreSnapshot(
                tenantId, io.casehub.neocortex.cognitive.world.IdSource.positionOf(ids), entries);
    }

    /**
     * Replaces every memory of the snapshot's tenant with the snapshot's and moves the id sequence
     * to the saved position. Other tenants are untouched.
     *
     * @throws IllegalArgumentException if a memory id in the snapshot is held by another tenant here;
     *                                  the store is then left as it was
     */
    @Override
    public synchronized void restore(io.casehub.neocortex.memory.MemoryStoreSnapshot snapshot) {
        java.util.Objects.requireNonNull(snapshot, "snapshot");
        String tenantId = snapshot.tenantId();
        var held = new java.util.ArrayList<String>();
        for (var e : store.entrySet()) {
            if (e.getKey().tenantId().equals(tenantId)) {continue;}
            e.getValue().forEach(m -> held.add(m.memoryId()));
        }
        var heldSet = new java.util.HashSet<>(held);
        var built = new java.util.ArrayList<Memory>();
        for (var en : snapshot.memories()) {
            if (heldSet.contains(en.memoryId())) {
                throw new IllegalArgumentException("memory id " + en.memoryId() + " belongs to another tenant");
            }
            built.add(new Memory(en.memoryId(), Subject.of(en.subjectType(), en.subjectId()),
                    new io.casehub.neocortex.memory.MemoryDomain(en.domain()), tenantId, en.caseId(), en.text(),
                    en.attributes(), en.createdAt(), en.confidence(), en.pleasure(), en.arousal(), en.dominance(),
                    en.principalId() != null ? io.casehub.platform.api.identity.PrincipalId.parse(en.principalId()) : null,
                    java.util.Set.copyOf(en.sharedWith())));
        }
        store.keySet().removeIf(k -> k.tenantId().equals(tenantId));
        supersession.values().removeIf(sup -> sup.tenantId().equals(tenantId));
        for (int i = 0; i < built.size(); i++) {
            Memory m = built.get(i);
            var en = snapshot.memories().get(i);
            store.computeIfAbsent(new BucketKey(tenantId, m.subject().id(), m.domain()),
                                  k -> new CopyOnWriteArrayList<>()).add(m);
            if (en.supersededAt() != null || en.reinstatedAt() != null) {
                supersession.put(m.memoryId(), new Supersession(tenantId, en.supersededAt(), en.supersedingMemoryId(),
                                                                en.supersessionReason(), en.reinstatedAt()));
            }
        }
        io.casehub.neocortex.cognitive.world.IdSource.seek(ids, snapshot.idPosition(), held);
    }

    private static double salience(Memory m, Instant now) {
        double confidenceValue = m.confidence() != null ? m.confidence().value() : 1.0;
        long   ageSeconds      = java.time.Duration.between(m.createdAt(), now).toSeconds();
        double recency    = 1.0 / (1.0 + ageSeconds / 3600.0);
        return recency * confidenceValue;
    }

    @Override
    public int purge(MemoryRetentionPolicy policy) {
        int removed = 0;
        Instant cutoff = policy.maxAgeDays() != null
                         ? clock.instant().minus(java.time.Duration.ofDays(policy.maxAgeDays())) : null;
        for (var entry : store.entrySet()) {
            BucketKey key = entry.getKey();
            if (!key.tenantId().equals(policy.tenantId())) {continue;}
            if (!key.domain().equals(policy.domain())) {continue;}
            CopyOnWriteArrayList<Memory> memories = entry.getValue();
            int                          before   = memories.size();
            memories.removeIf(m -> {
                boolean ageEligible = cutoff != null && m.createdAt().isBefore(cutoff);
                boolean confidenceEligible = policy.minConfidence() != null
                                             && m.confidence() != null
                                             && m.confidence().value() < policy.minConfidence();
                if (cutoff != null && policy.minConfidence() != null) {
                    return ageEligible && confidenceEligible;
                }
                return ageEligible || confidenceEligible;
            });
            removed += before - memories.size();
        }
        dropSupersessionOfErased();
        return removed;}

    @Override
    public void enrichAttributes(String memoryId, java.util.Map<String, String> additionalAttributes,
                                 String tenantId) {
        boolean found = false;
        for (var entry : store.entrySet()) {
            if (!entry.getKey().tenantId().equals(tenantId)) {continue;}
            var memories = entry.getValue();
            for (int i = 0; i < memories.size(); i++) {
                var m = memories.get(i);
                if (m.memoryId().equals(memoryId)) {
                    var merged = new java.util.HashMap<>(m.attributes());
                    merged.putAll(additionalAttributes);
                    memories.set(i, new Memory(m.memoryId(), m.subject(), m.domain(),
                                               m.tenantId(), m.caseId(), m.text(), merged, m.createdAt(),
                                               m.confidence(), m.pleasure(), m.arousal(), m.dominance(),
                                               m.principalId(), m.sharedWith()));
                    found = true;
                    break;
                }
            }
            if (found) {break;}
        }
        if (!found) {
            throw new IllegalArgumentException("Memory not found: " + memoryId);
        }
    }

    @Override
    public void updateText(String memoryId, String newText, String tenantId) {
        if (newText == null || newText.isBlank()) {
            throw new IllegalArgumentException("newText must not be null or blank");
        }
        boolean found = false;
        for (var entry : store.entrySet()) {
            if (!entry.getKey().tenantId().equals(tenantId)) {continue;}
            var memories = entry.getValue();
            for (int i = 0; i < memories.size(); i++) {
                var m = memories.get(i);
                if (m.memoryId().equals(memoryId)) {
                    memories.set(i, new Memory(m.memoryId(), m.subject(), m.domain(),
                                               m.tenantId(), m.caseId(), newText, m.attributes(), m.createdAt(),
                                               m.confidence(), m.pleasure(), m.arousal(), m.dominance(),
                                               m.principalId(), m.sharedWith()));
                    found = true;
                    break;
                }
            }
            if (found) {break;}
        }
        if (!found) {
            throw new IllegalArgumentException("Memory not found: " + memoryId);
        }
    }


}
