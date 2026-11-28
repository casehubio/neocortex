package io.casehub.neocortex.entity.token;

/**
 * Supplies the {@link SurfaceFormTrie} of known entity surface forms for a tenant.
 *
 * <p>{@code SurfaceFormTrie} is an immutable value built from a tenant's entities, so it
 * cannot itself be a CDI bean. Consumers that need to recognise entity mentions inject this
 * provider instead and ask for the current trie per tenant.
 */
@FunctionalInterface
public interface SurfaceFormTrieProvider {

    /**
     * @param tenantId tenant scope
     * @return the current trie for the tenant; never {@code null} (an empty trie when the
     *         tenant has no entities)
     */
    SurfaceFormTrie trieForTenant(String tenantId);
}
