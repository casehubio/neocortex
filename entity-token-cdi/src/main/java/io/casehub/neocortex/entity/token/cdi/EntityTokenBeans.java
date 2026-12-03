package io.casehub.neocortex.entity.token.cdi;

import io.casehub.neocortex.mindmap.MindMapStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Disposes;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

/**
 * CDI producers for the entity-token runtime.
 *
 * <p>{@link EntityIdentityCache} and {@link SurfaceFormTrieManager} are plain classes with
 * constructor arguments, so without these producers nothing could inject them:
 * {@link TokenisingEnrichmentStep} (and {@code TokenisingBiographyPreprocessor} in
 * entity-token-seeding) had an
 * unsatisfied dependency, and consumers of
 * {@link io.casehub.neocortex.entity.token.SurfaceFormTrieProvider} (for example the
 * sub-thought extractor in mindmap-intelligence) never received a trie.
 *
 * <p>The manager is produced as a {@code SurfaceFormTrieProvider} too (its bean types
 * include the interface), and as a normal bean it displaces any {@code @DefaultBean}
 * provider elsewhere.
 */
@ApplicationScoped
public class EntityTokenBeans {

    @Produces
    @Singleton
    public EntityIdentityCache entityIdentityCache(MindMapStore store) {
        return new EntityIdentityCache(store);
    }

    @Produces
    @Singleton
    public SurfaceFormTrieManager surfaceFormTrieManager(EntityIdentityCache identityCache) {
        return new SurfaceFormTrieManager(identityCache);
    }

    void shutdownTrieManager(@Disposes SurfaceFormTrieManager manager) {
        manager.shutdown();
    }
}
