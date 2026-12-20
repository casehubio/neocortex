package io.casehub.neocortex.memory.testing;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.MemoryAttributeKeys;
import io.casehub.neocortex.memory.MemoryCapability;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.MemoryRetentionPolicy;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Adapter-agnostic contract test suite for CaseMemoryStore implementations.
 * Extend this class and implement {@link #store()} to plug in any adapter.
 * Cleanup between tests is the subclass's responsibility (@AfterEach or @TestTransaction).
 *
 * <p>The {@link #store()} method must return the same adapter instance for the entire
 * duration of each test method. Subclasses backed by a stateful in-memory adapter must
 * initialize the instance in {@code @BeforeEach} and return it from {@link #store()}.
 * CDI-injected adapters satisfy this naturally.
 */
public abstract class CaseMemoryStoreContractTest {

    protected static final String TENANT       = "tenant-1";
    protected static final String OTHER_TENANT = "tenant-2";
    protected static final MemoryDomain DOMAIN       = new MemoryDomain("d");
    protected static final MemoryDomain OTHER_DOMAIN = new MemoryDomain("other");

    protected abstract CaseMemoryStore store();

    protected MemoryInput input(String text) {
        return new MemoryInput("entity-1", DOMAIN, TENANT, null, text, Map.of(), null, null, null, null);
    }

    protected MemoryInput input(String entityId, String text) {
        return new MemoryInput(entityId, DOMAIN, TENANT, null, text, Map.of(), null, null, null, null);
    }

    protected MemoryInput inputWithCase(String text, String caseId) {
        return new MemoryInput("entity-1", DOMAIN, TENANT, caseId, text, Map.of(), null, null, null, null);
    }

    protected MemoryQuery query() {
        return MemoryQuery.forEntity("entity-1", DOMAIN, TENANT);
    }

    protected EraseRequest eraseRequest() {
        return new EraseRequest("entity-1", DOMAIN, TENANT, null);
    }

    // --- store ---

    @Test
    void store_assigns_non_empty_memory_id() {
        assertFalse(store().store(input("hello")).isEmpty());
    }

    @Test
    void store_assigns_unique_ids() {
        assertNotEquals(store().store(input("a")), store().store(input("b")));
    }

    @Test
    void store_tenant_mismatch_throws() {
        var bad = new MemoryInput("entity-1", DOMAIN, OTHER_TENANT, null, "x", Map.of(), null, null, null, null);
        assertThrows(SecurityException.class, () -> store().store(bad));
    }

    // --- query single entity ---

    @Test
    void query_empty_when_nothing_stored() {
        assertTrue(store().query(query()).isEmpty());
    }

    @Test
    void query_does_not_leak_across_tenants() {
        store().store(input("secret"));
        var crossQuery = MemoryQuery.forEntity("entity-1", DOMAIN, OTHER_TENANT);
        assertThrows(SecurityException.class, () -> store().query(crossQuery));
    }

    @Test
    void query_does_not_leak_across_domains() {
        store().store(input("finance fact"));
        assertTrue(store().query(MemoryQuery.forEntity("entity-1", OTHER_DOMAIN, TENANT)).isEmpty());
    }

    @Test
    void query_with_caseId_filters_correctly() {
        store().store(input("no case"));
        store().store(inputWithCase("case A", "case-1"));
        store().store(inputWithCase("case B", "case-2"));
        var results = store().query(query().withCaseId("case-1"));
        assertEquals(1, results.size());
        assertEquals("case A", results.get(0).text());
    }

    @Test
    void query_null_caseId_returns_all() {
        store().store(input("no case"));
        store().store(inputWithCase("with case", "case-1"));
        assertEquals(2, store().query(query()).size());
    }

    @Test
    void query_with_since_excludes_older_memories() throws InterruptedException {
        store().store(input("old"));
        Thread.sleep(5);      // ensure "old" timestamp < barrier (since uses >=)
        Instant barrier = Instant.now();
        Thread.sleep(5);
        store().store(input("new"));
        var results = store().query(query().withSince(barrier));
        assertEquals(1, results.size());
        assertEquals("new", results.get(0).text());
    }

    @Test
    void query_limit_is_honoured() {
        for (int i = 0; i < 5; i++) store().store(input("item " + i));
        assertEquals(3, store().query(query().withLimit(3)).size());
    }

    // --- MemoryOrder ---

    @Test
    void chronological_order_is_default() throws InterruptedException {
        store().store(input("first"));
        Thread.sleep(2);
        store().store(input("second"));
        var results = store().query(query().withOrder(MemoryOrder.CHRONOLOGICAL));
        assertEquals("second", results.get(0).text());
        assertEquals("first",  results.get(1).text());
    }

    @Test
    void relevance_order_without_question_falls_back_to_chronological() throws InterruptedException {
        store().store(input("first"));
        Thread.sleep(2);
        store().store(input("second"));
        var results = store().query(query().withOrder(MemoryOrder.RELEVANCE));
        assertEquals("second", results.get(0).text());
    }

    // --- multi-entity query ---

    @Test
    void multi_entity_query_returns_facts_from_all_entities() {
        store().store(input("entity-1", "fact about e1"));
        store().store(input("entity-2", "fact about e2"));
        var results = store().query(
            MemoryQuery.forEntities(List.of("entity-1", "entity-2"), DOMAIN, TENANT));
        assertEquals(2, results.size());
        assertTrue(results.stream().anyMatch(m -> "fact about e1".equals(m.text())));
        assertTrue(results.stream().anyMatch(m -> "fact about e2".equals(m.text())));
    }

    @Test
    void multi_entity_query_limit_applies_to_combined_result_set() {
        for (int i = 0; i < 5; i++) store().store(input("entity-1", "e1-" + i));
        for (int i = 0; i < 5; i++) store().store(input("entity-2", "e2-" + i));
        var results = store().query(
            MemoryQuery.forEntities(List.of("entity-1", "entity-2"), DOMAIN, TENANT)
                .withLimit(6));
        assertEquals(6, results.size());
    }

    @Test
    void multi_entity_result_carries_entityId_per_memory() {
        store().store(input("entity-1", "fact about e1"));
        store().store(input("entity-2", "fact about e2"));
        var results = store().query(
            MemoryQuery.forEntities(List.of("entity-1", "entity-2"), DOMAIN, TENANT));
        assertTrue(results.stream().anyMatch(m -> "entity-1".equals(m.entityId())));
        assertTrue(results.stream().anyMatch(m -> "entity-2".equals(m.entityId())));
    }

    // --- MemoryAttributeKeys round-trip ---

    @Test
    void attribute_keys_round_trip_correctly() {
        var attrs = Map.of(
            MemoryAttributeKeys.ACTOR_ID,   "actor-123",
            MemoryAttributeKeys.OUTCOME,    "DONE",
            MemoryAttributeKeys.CONFIDENCE, MemoryAttributeKeys.formatConfidence(0.87)
        );
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "reviewer completed task", attrs, null, null, null, null));
        var results = store().query(query());
        assertEquals(1, results.size());
        var stored = results.get(0).attributes();
        assertEquals("actor-123", stored.get(MemoryAttributeKeys.ACTOR_ID));
        assertEquals("DONE", stored.get(MemoryAttributeKeys.OUTCOME));
        assertEquals(0.87,
            MemoryAttributeKeys.parseConfidence(stored.get(MemoryAttributeKeys.CONFIDENCE)), 0.0001);
    }

    // --- erase ---

    @Test
    void erase_removes_matching_memories() {
        store().store(input("to erase"));
        store().erase(eraseRequest());
        assertTrue(store().query(query()).isEmpty());
    }

    @Test
    void erase_returns_non_negative_count() {
        store().store(input("to erase"));
        final int result = store().erase(eraseRequest()); // null caseId — domain-level
        assertTrue(result >= 0, "erase must return non-negative count");
    }

    @Test
    void erase_with_caseId_leaves_other_cases() {
        store().store(input("no case"));
        store().store(inputWithCase("case A", "case-1"));
        store().store(inputWithCase("case B", "case-2"));
        store().erase(new EraseRequest("entity-1", DOMAIN, TENANT, "case-1"));
        var remaining = store().query(query());
        assertEquals(2, remaining.size());
        assertTrue(remaining.stream().anyMatch(m -> "no case".equals(m.text())));
        assertTrue(remaining.stream().anyMatch(m -> "case B".equals(m.text())));
    }

    @Test
    void erase_null_caseId_removes_all_entries_including_case_scoped() {
        store().store(input("no case"));
        store().store(inputWithCase("case A", "case-1"));
        store().store(inputWithCase("case B", "case-2"));
        store().erase(eraseRequest()); // null caseId = erase ALL
        assertTrue(store().query(query()).isEmpty(),
            "erase with null caseId must remove all entries regardless of their caseId");
    }

    @Test
    void erase_tenant_mismatch_throws() {
        assertThrows(SecurityException.class,
            () -> store().erase(new EraseRequest("entity-1", DOMAIN, OTHER_TENANT, null)));
    }

    // --- eraseById ---

    @Test
    void eraseById_removes_specific_memory() {
        String id = store().store(input("to delete"));
        store().store(input("to keep"));
        store().eraseById(id, "entity-1", TENANT);
        var remaining = store().query(query());
        assertEquals(1, remaining.size());
        assertEquals("to keep", remaining.get(0).text());
    }

    @Test
    void eraseById_does_not_cross_tenant_boundary() {
        assertThrows(SecurityException.class, () -> store().eraseById("any-id", "entity-1", OTHER_TENANT));
    }

    @Test
    void eraseById_does_not_erase_other_entity_memory_within_same_tenant() {
        // entity-2's memory stored within the same tenant
        String e2MemId = store().store(
            new MemoryInput("entity-2", DOMAIN, TENANT, null, "other entity's data", Map.of(), null, null, null, null));
        // entity-1 caller attempts to erase entity-2's memory — silent no-op
        store().eraseById(e2MemId, "entity-1", TENANT);
        // entity-2's memory must survive
        var remaining = store().query(MemoryQuery.forEntity("entity-2", DOMAIN, TENANT));
        assertEquals(1, remaining.size(), "entity-2's memory must not be erased by entity-1 caller");
    }

    // --- eraseEntity ---

    @Test
    void eraseEntity_removes_all_domains_for_entity() {
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "finance", Map.of(), null, null, null, null));
        store().store(new MemoryInput("entity-1", OTHER_DOMAIN, TENANT, null, "health", Map.of(), null, null, null, null));
        final int deleted = store().eraseEntity("entity-1", TENANT);
        assertTrue(deleted > 0, "eraseEntity must return positive count when records existed");
        assertTrue(store().query(query()).isEmpty());
        assertTrue(store().query(MemoryQuery.forEntity("entity-1", OTHER_DOMAIN, TENANT)).isEmpty());
    }

    @Test
    void eraseEntity_does_not_cross_tenant_boundary() {
        assertThrows(SecurityException.class, () -> store().eraseEntity("entity-1", OTHER_TENANT));
    }

    @Test
    void eraseEntity_leaves_other_entities_intact() {
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "mine", Map.of(), null, null, null, null));
        store().store(new MemoryInput("entity-2", DOMAIN, TENANT, null, "other", Map.of(), null, null, null, null));
        final int deleted = store().eraseEntity("entity-1", TENANT);
        assertTrue(deleted >= 0, "eraseEntity must return non-negative count");
        var e2results = store().query(MemoryQuery.forEntity("entity-2", DOMAIN, TENANT));
        assertEquals(1, e2results.size());
        assertEquals("other", e2results.get(0).text());
    }

    @Test
    void eraseEntity_returns_count_of_deleted_records() {
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "a", Map.of(), null, null, null, null));
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "b", Map.of(), null, null, null, null));
        store().store(new MemoryInput("entity-1", OTHER_DOMAIN, TENANT, null, "c", Map.of(), null, null, null, null));
        assertEquals(3, store().eraseEntity("entity-1", TENANT));
    }

    @Test
    void eraseEntity_returns_zero_when_nothing_stored() {
        assertEquals(0, store().eraseEntity("entity-99", TENANT));
    }

    // --- eraseEntityAcrossTenants ---

    @Test
    void eraseEntityAcrossTenants_throws_SecurityException_when_not_cross_tenant_admin() {
        // Default principal in all contract test subclasses has isCrossTenantAdmin()=false.
        // assertCrossTenantAdmin must reject any non-admin caller.
        assertThrows(SecurityException.class,
            () -> store().eraseEntityAcrossTenants("entity-1", Set.of(TENANT)));
    }

    // --- storeAll ---

    @Test
    void storeAll_empty_returns_empty_result() {
        var result = store().storeAll(List.of());
        assertTrue(result.stored().isEmpty());
        assertTrue(result.allSucceeded());
    }

    @Test
    void storeAll_returns_non_empty_ids_in_input_order() {
        var a = input("entity-1", "fact-a");
        var b = input("entity-2", "fact-b");

        var result = store().storeAll(List.of(a, b));

        assertTrue(result.allSucceeded());
        assertEquals(2, result.stored().size());
        result.stored().forEach(id -> assertFalse(id.isEmpty(), "each returned ID must be non-empty"));
        assertNotEquals(result.stored().get(0), result.stored().get(1));

        // Verify ordering: stored().get(0) must correspond to input a (entity-1).
        // Erase by the first returned ID — only entity-1's entry must disappear.
        store().eraseById(result.stored().get(0), "entity-1", TENANT);
        assertTrue(store().query(MemoryQuery.forEntity("entity-1", DOMAIN, TENANT)).isEmpty(),
            "stored().get(0) must be the ID assigned to the first input (entity-1)");
        assertFalse(store().query(MemoryQuery.forEntity("entity-2", DOMAIN, TENANT)).isEmpty(),
            "erasing stored().get(0) must not affect the second input (entity-2)");
    }

    @Test
    void storeAll_all_entries_queryable_after_call() {
        var a = input("entity-1", "fact-a");
        var b = input("entity-2", "fact-b");

        store().storeAll(List.of(a, b));

        var e1 = store().query(MemoryQuery.forEntity("entity-1", DOMAIN, TENANT));
        var e2 = store().query(MemoryQuery.forEntity("entity-2", DOMAIN, TENANT));
        assertEquals(1, e1.size());
        assertEquals("fact-a", e1.get(0).text());
        assertEquals(1, e2.size());
        assertEquals("fact-b", e2.get(0).text());
    }

    @Test
    void storeAll_all_wrong_tenant_throws_security_exception() {
        var bad = new MemoryInput("entity-1", DOMAIN, OTHER_TENANT, null, "x", Map.of(), null, null, null, null);
        assertThrows(SecurityException.class, () -> store().storeAll(List.of(bad)));
    }

    @Test
    void storeAll_second_item_tenant_mismatch_no_entries_stored() {
        var good = input("entity-1", "fact");
        var bad  = new MemoryInput("entity-2", DOMAIN, OTHER_TENANT, null, "x", Map.of(), null, null, null, null);
        assertThrows(SecurityException.class, () -> store().storeAll(List.of(good, bad)));
        assertTrue(store().query(query()).isEmpty(),
            "first item must not be persisted when second item fails tenant check");
    }

    @Test
    void confidence_roundTrip() {
        var input = new MemoryInput("entity-1", DOMAIN, TENANT, null, "important event", Map.of(), Confidence.unknown(0.8), null, null, null);
        store().store(input);
        var results = store().query(query());
        assertEquals(1, results.size());
        assertEquals(0.8, results.getFirst().confidence().value());
    }

    @Test void confidence_nullDefault() {
        store().store(input("no confidence set"));
        var results = store().query(query());
        assertEquals(1, results.size());
        assertTrue(results.getFirst().confidence() == null);
    }

    @Test void purge_ageBased_recentNotPurged() {
        if (!store().capabilities().contains(MemoryCapability.PURGE)) return;
        store().store(input("recent memory"));
        int purged = store().purge(new MemoryRetentionPolicy(TENANT, DOMAIN, 365, null));
        assertEquals(0, purged);
        assertEquals(1, store().query(query()).size());
    }

    @Test void purge_confidenceBased() {
        if (!store().capabilities().contains(MemoryCapability.PURGE)) return;
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "low confidence", Map.of(), Confidence.unknown(0.1), null, null, null));
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "high confidence", Map.of(), Confidence.unknown(0.9), null, null, null));
        store().purge(new MemoryRetentionPolicy(TENANT, DOMAIN, null, 0.5));
        var results = store().query(query());
        assertEquals(1, results.size());
        assertEquals("high confidence", results.getFirst().text());
    }

    @Test void purge_combined_confidenceProtectsRecent() {
        if (!store().capabilities().contains(MemoryCapability.PURGE)) return;
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "confident recent", Map.of(), Confidence.unknown(0.9), null, null, null));
        store().purge(new MemoryRetentionPolicy(TENANT, DOMAIN, 365, 0.5));
        var results = store().query(query());
        assertEquals(1, results.size());
        assertEquals("confident recent", results.getFirst().text());
    }

    @Test void purge_combined_recentLowConfidence_notPurged() {
        if (!store().capabilities().contains(MemoryCapability.PURGE)) return;
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "recent but low confidence", Map.of(), Confidence.unknown(0.1), null, null, null));
        store().purge(new MemoryRetentionPolicy(TENANT, DOMAIN, 365, 0.5));
        assertEquals(1, store().query(query()).size());
    }

    @Test void purge_nullConfidence_notPurgedByConfidence() {
        if (!store().capabilities().contains(MemoryCapability.PURGE)) return;
        store().store(input("null confidence memory"));
        store().purge(new MemoryRetentionPolicy(TENANT, DOMAIN, null, 0.5));
        assertEquals(1, store().query(query()).size());
    }

    @Test void purge_scopedByDomain() {
        if (!store().capabilities().contains(MemoryCapability.PURGE)) return;
        store().store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "target domain", Map.of(), Confidence.unknown(0.1), null, null, null));
        store().store(new MemoryInput("entity-1", OTHER_DOMAIN, TENANT, null, "other domain", Map.of(), Confidence.unknown(0.1), null, null, null));
        store().purge(new MemoryRetentionPolicy(TENANT, DOMAIN, null, 0.5));
        assertEquals(0, store().query(query()).size());
        assertEquals(1, store().query(MemoryQuery.forEntity("entity-1", OTHER_DOMAIN, TENANT)).size());
    }

// --- visibility filtering ---

    @Test
    void visibility_trulyShared_visibleToAnyCaller() {
        var subject = io.casehub.neocortex.memory.Subject.of("person", "alice");
        store().store(io.casehub.neocortex.memory.MemoryInput.of(subject, DOMAIN, TENANT, "shared note"));
        var results = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("bob")));
        assertEquals(1, results.size());
    }

    @Test
    void visibility_private_visibleOnlyToOwner() {
        var subject = io.casehub.neocortex.memory.Subject.of("person", "alice");
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "private note", PrincipalId.agent("alice")));
        var ownerResults = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("alice")));
        assertEquals(1, ownerResults.size());
        var otherResults = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("bob")));
        assertEquals(0, otherResults.size());
    }

    @Test
    void visibility_ownedShared_visibleToOwnerAndSharedWith() {
        var subject = io.casehub.neocortex.memory.Subject.of("person", "alice");
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "shared with bob", PrincipalId.agent("alice"))
                                                             .withSharedWith(Set.of("agent:bob")));
        assertEquals(1, store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("alice"))).size());
        assertEquals(1, store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("bob"))).size());
        assertEquals(0, store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("charlie"))).size());
    }

    @Test
    void visibility_nullCaller_seesEverything() {
        var subject = io.casehub.neocortex.memory.Subject.of("person", "alice");
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "private", PrincipalId.agent("alice")));
        store().store(io.casehub.neocortex.memory.MemoryInput.of(subject, DOMAIN, TENANT, "shared"));
        var results = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT));
        assertEquals(2, results.size());
    }

    @Test
    void visibility_mixedVisibility_correctFiltering() {
        var subject = io.casehub.neocortex.memory.Subject.of("person", "alice");
        store().store(io.casehub.neocortex.memory.MemoryInput.of(subject, DOMAIN, TENANT, "truly shared"));
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "alice private", PrincipalId.agent("alice")));
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "bob private", PrincipalId.agent("bob")));
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "alice shared with bob", PrincipalId.agent("alice"))
                                                             .withSharedWith(Set.of("agent:bob")));
        var aliceResults = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("alice")));
        assertEquals(3, aliceResults.size());
        var bobResults = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("bob")));
        assertEquals(3, bobResults.size());
        var charlieResults = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("charlie")));
        assertEquals(1, charlieResults.size());
    }

    @Test
    void visibility_subjectRoundTrip_preservesType() {
        var subject = io.casehub.neocortex.memory.Subject.of("person", "alice");
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "typed note", PrincipalId.agent("alice")));
        var results = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("alice")));
        assertEquals(1, results.size());
        assertEquals("person", results.getFirst().subject().type());
        assertEquals("alice", results.getFirst().subject().id());
    }

    @Test
    void visibility_principalIdAndSharedWithRoundTrip() {
        var subject = io.casehub.neocortex.memory.Subject.of("agent", "a1");
        store().store(io.casehub.neocortex.memory.MemoryInput.ownedBy(subject, DOMAIN, TENANT, "owned and shared", PrincipalId.agent("alice"))
                                                             .withSharedWith(Set.of("agent:bob", "agent:charlie")));
        var results = store().query(MemoryQuery.forSubject(subject, DOMAIN, TENANT).withCallerPrincipalId(PrincipalId.agent("alice")));
        assertEquals(1, results.size());
        assertEquals(PrincipalId.agent("alice"), results.getFirst().principalId());
        assertTrue(results.getFirst().sharedWith().contains("agent:bob"));
        assertTrue(results.getFirst().sharedWith().contains("agent:charlie"));
    }

    @Test
    void updateText_changesStoredText() {
        String id = store().store(input("original text"));
        store().updateText(id, "updated text", TENANT);
        var results = store().query(query());
        assertEquals(1, results.size());
        assertEquals("updated text", results.get(0).text());
    }

    @Test
    void updateText_preservesOtherFields() {
        var inp = input("original").withAttributes(Map.of("key", "val"))
                                   .withPad(0.5, 0.3, 0.7);
        String id = store().store(inp);
        store().updateText(id, "updated", TENANT);
        var m = store().query(query()).get(0);
        assertEquals("updated", m.text());
        assertEquals("val", m.attributes().get("key"));
        assertEquals(0.5, m.pleasure(), 0.01);
        assertEquals(0.3, m.arousal(), 0.01);
        assertEquals(0.7, m.dominance(), 0.01);
    }

    @Test
    void updateText_nullText_throws() {
        String id = store().store(input("text"));
        assertThrows(IllegalArgumentException.class,
                     () -> store().updateText(id, null, TENANT));
    }

    @Test
    void updateText_blankText_throws() {
        String id = store().store(input("text"));
        assertThrows(IllegalArgumentException.class,
                     () -> store().updateText(id, "  ", TENANT));
    }

    @Test
    void updateText_unknownMemoryId_throws() {
        assertThrows(IllegalArgumentException.class,
                     () -> store().updateText("nonexistent", "text", TENANT));
    }

    // --- scan contract (O8): order, cursor, principal filter ---

    private boolean supportsScan() {
        return store().capabilities().contains(MemoryCapability.SCAN);
    }

    private List<String> storeSequence(int n) {
        var ids = new java.util.ArrayList<String>();
        for (int i = 0; i < n; i++) {
            ids.add(store().store(input("scan-" + i)));
        }
        return ids;
    }

    private static List<String> idsOf(List<Memory> memories) {
        return memories.stream().map(Memory::memoryId).toList();
    }

    @Test
    void scan_withoutCursor_returnsOldestFirst() {
        if (!supportsScan()) return;
        var ids = storeSequence(5);
        var page = store().scan(new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 3, null));
        assertEquals(ids.subList(0, 3), idsOf(page));
    }

    @Test
    void scan_cursor_continuesInOrderWithoutGapsOrRepeats() {
        if (!supportsScan()) return;
        var ids = storeSequence(5);
        var first = store().scan(new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 2, null));
        var rest = store().scan(new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 10,
                                                      first.get(first.size() - 1).memoryId()));
        var all = new java.util.ArrayList<>(idsOf(first));
        all.addAll(idsOf(rest));
        assertEquals(ids, all);
    }

    @Test
    void scan_cursorOfErasedMemory_stillResumesAfterIt() {
        if (!supportsScan()) return;
        var ids = storeSequence(4);
        store().eraseById(ids.get(1), "entity-1", TENANT);
        var rest = store().scan(new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 10, ids.get(1)));
        assertEquals(ids.subList(2, 4), idsOf(rest));
    }

    @Test
    void scan_newestFirst_returnsMostRecent() {
        if (!supportsScan()) return;
        var ids = storeSequence(5);
        var page = store().scan(MemoryScanRequest.newest(TENANT, DOMAIN.name(), 2));
        assertEquals(List.of(ids.get(4), ids.get(3)), idsOf(page));
        var next = store().scan(MemoryScanRequest.newest(TENANT, DOMAIN.name(), 2)
                .withCursor(page.get(1).memoryId()));
        assertEquals(List.of(ids.get(2), ids.get(1)), idsOf(next));
    }

    @Test
    void scan_principalFilter_appliesQueryVisibilityRule() {
        if (!supportsScan()) return;
        PrincipalId alice = PrincipalId.agent("alice");
        PrincipalId bob   = PrincipalId.agent("bob");
        String unowned  = store().store(input("unowned"));
        String aliceOwn = store().store(input("alice-own").withPrincipalId(alice));
        String bobOwn   = store().store(input("bob-own").withPrincipalId(bob));
        String bobShare = store().store(input("bob-shared").withPrincipalId(bob)
                                                            .withSharedWith(Set.of(alice.value())));

        var forAlice = store().scan(new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 10, null, alice));
        assertEquals(List.of(unowned, aliceOwn, bobShare), idsOf(forAlice));
        assertFalse(idsOf(forAlice).contains(bobOwn));

        var unfiltered = store().scan(new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 10, null));
        assertEquals(4, unfiltered.size());
    }
}
