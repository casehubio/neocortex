package io.casehub.neocortex.memory.testing;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.EraseRequest;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryCapability;
import io.casehub.neocortex.memory.MemoryCapabilityException;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.MemorySupersessionStatus;
import io.casehub.neocortex.memory.Subject;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Contract for {@link CaseMemoryStore} supersession ({@link MemoryCapability#SUPERSESSION}). Extend it and
 * return the adapter from {@link #store()}; every test runs against an adapter that declares the
 * capability. Adapters that do not declare it are checked by {@link #anAdapterWithoutTheCapabilityThrows()}
 * only. Cleanup between tests is the subclass's responsibility. Memories are written in {@link #TENANT};
 * the principal the adapter checks must be allowed to act for that tenant and not for {@link #OTHER_TENANT}.
 */
public abstract class CaseMemoryStoreSupersessionContractTest {

    protected static final String TENANT = "tenant-1";
    protected static final String OTHER_TENANT = "tenant-2";
    protected static final MemoryDomain DOMAIN = new MemoryDomain("sup-d");
    protected static final Subject SUBJECT = Subject.of("agent", "sup-entity");

    protected abstract CaseMemoryStore store();

    private boolean supported() {
        return store().capabilities().contains(MemoryCapability.SUPERSESSION);
    }

    private String put(String text) {
        return store().store(new MemoryInput(SUBJECT, DOMAIN, TENANT, null, text, Map.of("k", "v"),
                                             null, 0.1, 0.2, 0.3, null, Set.of()));
    }

    private MemoryQuery query() {
        return MemoryQuery.forSubject(SUBJECT, DOMAIN, TENANT).withLimit(50);
    }

    private MemoryScanRequest scan() {
        return new MemoryScanRequest(TENANT, DOMAIN.name(), null, null, 50, null);
    }

    private static List<String> ids(List<Memory> ms) {
        return ms.stream().map(Memory::memoryId).toList();
    }

    @Test
    void anAdapterWithoutTheCapabilityThrows() {
        if (supported()) {return;}
        assertThatThrownBy(() -> store().supersede("x", null, "r", TENANT)).isInstanceOf(MemoryCapabilityException.class);
    }

    @Test
    void supersededIsLeftOutOfDefaultQueryScanAndTextSearch() {
        if (!supported()) {return;}
        String keep = put("the lighthouse keeper waved");
        String gone = put("the lighthouse was dark");
        assertThat(store().supersede(gone, keep, "replaced", TENANT)).isTrue();

        assertThat(ids(store().query(query()))).containsExactly(keep);
        assertThat(ids(store().scan(scan()))).containsExactly(keep);
        assertThat(ids(store().scan(scan().withOrder(MemoryScanRequest.Order.NEWEST_FIRST)))).containsExactly(keep);
        assertThat(ids(store().query(query().withQuestion("lighthouse").withOrder(MemoryOrder.RELEVANCE))))
                .doesNotContain(gone);
        assertThat(ids(store().query(query().withQuestion("dark").withOrder(MemoryOrder.RELEVANCE)))).doesNotContain(gone);
    }

    @Test
    void theFlagReturnsSupersededMemories() {
        if (!supported()) {return;}
        String keep = put("a");
        String gone = put("b");
        store().supersede(gone, null, "r", TENANT);
        assertThat(ids(store().query(query().withIncludeSuperseded(true)))).containsExactlyInAnyOrder(keep, gone);
        assertThat(ids(store().scan(scan().withIncludeSuperseded(true)))).containsExactly(keep, gone);
    }

    @Test
    void reinstateRestoresTheSameMemoryUnchanged() {
        if (!supported()) {return;}
        String id = put("remember this");
        Memory before = store().query(query()).getFirst();
        assertThat(store().supersede(id, null, "r", TENANT)).isTrue();
        assertThat(store().supersede(id, null, "again", TENANT)).as("already superseded").isFalse();
        assertThat(store().reinstate(id, TENANT)).isTrue();
        assertThat(store().reinstate(id, TENANT)).as("not superseded").isFalse();

        Memory after = store().query(query()).getFirst();
        assertThat(after.memoryId()).isEqualTo(id);
        assertThat(after.createdAt()).isEqualTo(before.createdAt());
        assertThat(after.text()).isEqualTo(before.text());
        assertThat(after.attributes()).isEqualTo(before.attributes());
        assertThat(after.pleasure()).isEqualTo(before.pleasure());
        assertThat(after.arousal()).isEqualTo(before.arousal());
        assertThat(after.dominance()).isEqualTo(before.dominance());
        assertThat(ids(store().scan(scan()))).containsExactly(id);
    }

    @Test
    void statusQueryAndFindSuperseded() {
        if (!supported()) {return;}
        String a = put("a");
        String b = put("b");
        assertThat(store().getSupersessionStatus(a, TENANT).superseded()).isFalse();
        assertThat(store().getSupersessionStatus("no-such-memory", TENANT)).isEqualTo(MemorySupersessionStatus.NOT_SUPERSEDED);

        store().supersede(a, b, "outdated", TENANT);
        var st = store().getSupersessionStatus(a, TENANT);
        assertThat(st.memoryId()).isEqualTo(a);
        assertThat(st.superseded()).isTrue();
        assertThat(st.supersededAt()).isNotNull();
        assertThat(st.supersedingMemoryId()).isEqualTo(b);
        assertThat(st.reason()).isEqualTo("outdated");
        assertThat(st.wasReinstated()).isFalse();
        assertThat(store().findSupersededMemories(DOMAIN, TENANT)).extracting(MemorySupersessionStatus::memoryId)
                                                                  .containsExactly(a);
        assertThat(store().findSupersededMemories(new MemoryDomain("sup-other"), TENANT)).isEmpty();

        store().reinstate(a, TENANT);
        var after = store().getSupersessionStatus(a, TENANT);
        assertThat(after.superseded()).isFalse();
        assertThat(after.wasReinstated()).isTrue();
        assertThat(store().findSupersededMemories(DOMAIN, TENANT)).isEmpty();
    }

    @Test
    void eraseRemovesSupersededMemories() {
        if (!supported()) {return;}
        String a = put("a");
        String b = put("b");
        store().supersede(a, null, "r", TENANT);
        store().supersede(b, null, "r", TENANT);
        store().eraseById(b, SUBJECT, TENANT);
        assertThat(ids(store().query(query().withIncludeSuperseded(true)))).containsExactly(a);
        assertThat(store().erase(new EraseRequest(SUBJECT, DOMAIN, TENANT, null))).isEqualTo(1);
        assertThat(store().query(query().withIncludeSuperseded(true))).isEmpty();
        assertThat(store().scan(scan().withIncludeSuperseded(true))).isEmpty();
        assertThat(store().findSupersededMemories(DOMAIN, TENANT)).isEmpty();
        assertThat(store().getSupersessionStatus(a, TENANT).superseded()).isFalse();
    }

    @Test
    void anotherTenantCannotSupersede() {
        if (!supported()) {return;}
        String id = put("mine");
        boolean changed;
        try {
            changed = store().supersede(id, null, "r", OTHER_TENANT);
        } catch (SecurityException expected) {
            changed = false;
        }
        assertThat(changed).isFalse();
        assertThat(ids(store().query(query()))).containsExactly(id);
        assertThat(store().getSupersessionStatus(id, TENANT).superseded()).isFalse();
    }

    @Test
    void visibilityAppliesToSupersededMemories() {
        if (!supported()) {return;}
        String priv = store().store(MemoryInput.ownedBy(SUBJECT, DOMAIN, TENANT, "private", PrincipalId.agent("alice")));
        store().supersede(priv, null, "r", TENANT);
        var bob = PrincipalId.agent("bob");
        var alice = PrincipalId.agent("alice");
        assertThat(store().query(query().withIncludeSuperseded(true).withCallerPrincipalId(bob))).isEmpty();
        assertThat(store().scan(scan().withIncludeSuperseded(true).withCallerPrincipal(bob))).isEmpty();
        assertThat(ids(store().query(query().withIncludeSuperseded(true).withCallerPrincipalId(alice)))).containsExactly(priv);
        assertThat(store().query(query().withCallerPrincipalId(alice))).isEmpty();
    }
}
