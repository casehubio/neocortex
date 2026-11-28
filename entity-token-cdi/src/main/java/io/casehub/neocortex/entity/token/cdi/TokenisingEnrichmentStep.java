package io.casehub.neocortex.entity.token.cdi;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import io.casehub.neocortex.entity.token.EntityTokeniser;
import io.casehub.neocortex.entity.token.SurfaceFormTrie;
import io.casehub.neocortex.memory.CaseEnrichmentStep;
import io.casehub.neocortex.memory.MemoryInput;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Rewrites stored memory text into entity tokens ({@code {{entity_id:variant:surface}}}).
 *
 * <p>This changes what is persisted, so as a CDI bean it is off unless
 * {@code casehub.entity-token.enrichment.enabled=true}: putting entity-token-cdi on the classpath
 * (which makes its beans discoverable) must not by itself rewrite stored data. Constructing it
 * directly with {@link #TokenisingEnrichmentStep(SurfaceFormTrieManager)} is an explicit opt-in.
 */
@ApplicationScoped
public class TokenisingEnrichmentStep implements CaseEnrichmentStep {

    public static final String ENABLED_PROPERTY = "casehub.entity-token.enrichment.enabled";

    private final SurfaceFormTrieManager trieManager;
    private final boolean enabled;

    @Inject
    public TokenisingEnrichmentStep(SurfaceFormTrieManager trieManager,
                                    @ConfigProperty(name = ENABLED_PROPERTY, defaultValue = "false") boolean enabled) {
        this.trieManager = trieManager;
        this.enabled = enabled;
    }

    /** Enabled: for programmatic composition, where constructing the step is the opt-in. */
    public TokenisingEnrichmentStep(SurfaceFormTrieManager trieManager) {
        this(trieManager, true);
    }

    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean appliesTo(MemoryInput input) {
        return enabled && input.text() != null && !input.text().isBlank();
    }

    @Override
    public MemoryInput enrich(MemoryInput input) {
        if (!enabled) return input;
        SurfaceFormTrie trie = trieManager.getTrieForTenant(input.tenantId());
        String tokenised = EntityTokeniser.tokenise(input.text(), trie);
        if (tokenised.equals(input.text())) return input;
        return input.withText(tokenised);
    }

    @Override
    public int priority() {
        return 100;
    }
}
