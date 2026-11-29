package io.casehub.neocortex.memory.jpa;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.testing.CaseMemoryStoreSupersessionContractTest;
import io.casehub.platform.testing.FixedCurrentPrincipal;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/** Supersession contract against JpaMemoryStore on H2 (as JpaMemoryStoreTest). */
@QuarkusTest
@ActivateRequestContext
class JpaSupersessionTest extends CaseMemoryStoreSupersessionContractTest {

    @Inject JpaMemoryStore jpaStore;
    @Inject FixedCurrentPrincipal principal;
    @Inject EntityManager em;

    @BeforeEach
    @Transactional(TxType.REQUIRES_NEW)
    void setup() {
        principal.setTenancyId(TENANT);
        principal.setCrossTenantAdmin(false);
        em.createQuery("DELETE FROM MemoryEntry").executeUpdate();
    }

    @AfterEach
    @Transactional(TxType.REQUIRES_NEW)
    void cleanup() {
        em.createQuery("DELETE FROM MemoryEntry").executeUpdate();
    }

    @Override
    protected CaseMemoryStore store() {
        return jpaStore;
    }
}
