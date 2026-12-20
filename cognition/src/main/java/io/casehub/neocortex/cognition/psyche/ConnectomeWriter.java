package io.casehub.neocortex.cognition.psyche;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class ConnectomeWriter {

    private ConnectomeWriter() {}

    public static String write(Connectome connectome) {
        try {
            return PsycheJson.mapper().writerWithDefaultPrettyPrinter().writeValueAsString(connectome);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Connectome read(String json) {
        try {
            return PsycheJson.mapper().readValue(json, Connectome.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String computeSha(PsycheSnapshot snapshot) {
        String canonical = PsycheJson.canonical(snapshot);
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
