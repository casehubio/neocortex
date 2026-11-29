package io.casehub.neocortex.memory.spring.jpa;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.testing.CaseMemoryStoreSupersessionContractTest;
import io.casehub.platform.testing.spring.SpringFixedCurrentPrincipal;
import io.casehub.platform.testing.spring.SpringTestConfig;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

/** Supersession contract against SpringMemoryStore on H2; rows are deleted before each test. */
@DataJpaTest
@org.springframework.test.context.ContextConfiguration(classes = {SpringMemoryStoreTest.TestConfig.class, SpringTestConfig.class})
class SpringSupersessionTest extends CaseMemoryStoreSupersessionContractTest {

    @Autowired CaseMemoryStore store;
    @Autowired SpringFixedCurrentPrincipal principal;
    @Autowired MemoryEntryRepository repository;

    @BeforeEach
    void tenant() {
        principal.setTenancyId(TENANT);
        principal.setCrossTenantAdmin(false);
        repository.deleteAll();
    }

    @Override
    protected CaseMemoryStore store() {
        return store;
    }
}
