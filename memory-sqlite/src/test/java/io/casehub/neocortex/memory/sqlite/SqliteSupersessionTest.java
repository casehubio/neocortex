package io.casehub.neocortex.memory.sqlite;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.testing.CaseMemoryStoreSupersessionContractTest;
import io.casehub.platform.testing.FixedCurrentPrincipal;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.util.Set;

@QuarkusTest
@ActivateRequestContext
class SqliteSupersessionTest extends CaseMemoryStoreSupersessionContractTest {

    @Inject SqliteMemoryStore sqliteStore;
    @Inject FixedCurrentPrincipal principal;

    @BeforeEach
    void clean() {
        principal.setCrossTenantAdmin(true);
        sqliteStore.eraseSubjectAcrossTenants(SUBJECT, Set.of(TENANT, OTHER_TENANT));
        principal.setCrossTenantAdmin(false);
        principal.setTenancyId(TENANT);
    }

    @AfterEach
    void reset() {
        principal.setTenancyId(TENANT);
        principal.setCrossTenantAdmin(false);
    }

    @Override
    protected CaseMemoryStore store() {
        return sqliteStore;
    }
}
