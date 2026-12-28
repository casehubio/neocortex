package io.casehub.neocortex.generation.orchestrator;

public record ContentCheckResult(boolean passed, String reason) {

    static final ContentCheckResult PASS = new ContentCheckResult(true, null);

    public static ContentCheckResult fail(String reason) {
        return new ContentCheckResult(false, reason);
    }
}
