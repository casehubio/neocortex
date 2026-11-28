package io.casehub.neocortex.caps;

/**
 * Thrown by {@link CapsEngine#saveState} when the state being saved was derived from a generation
 * older than the one stored: another writer saved in between, and saving would discard its change.
 * Reload, re-apply the change and save again, or use {@link CapsEngine#updateAndSave}.
 */
public class StaleCapsStateException extends IllegalStateException {

    private final long attemptedGeneration;
    private final long storedGeneration;

    public StaleCapsStateException(String tenantId, String agentId,
                                   long attemptedGeneration, long storedGeneration) {
        super("Stale CAPS state for " + tenantId + "/" + agentId + ": derived from generation "
              + attemptedGeneration + ", stored generation is " + storedGeneration);
        this.attemptedGeneration = attemptedGeneration;
        this.storedGeneration = storedGeneration;
    }

    public long attemptedGeneration() {return attemptedGeneration;}

    public long storedGeneration() {return storedGeneration;}
}
