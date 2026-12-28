package io.casehub.neocortex.generation.orchestrator;

public class DiscoveryParseException extends RuntimeException {

    public DiscoveryParseException(String message) {
        super(message);
    }

    public DiscoveryParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
