package io.casehub.examples.rag;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class CorpusTestSupport {

    private static final List<String> CORPUS_FILES = List.of(
        "corpus/tech/cdi-injection.md",
        "corpus/tech/quarkus-lifecycle.md",
        "corpus/tech/onnx-runtime-basics.md",
        "corpus/tech/rest-endpoint-design.md",
        "corpus/tech/reactive-streams.md",
        "corpus/news/central-bank-rates.md",
        "corpus/news/tech-earnings-q1.md",
        "corpus/news/climate-summit.md",
        "corpus/news/ai-regulation.md",
        "corpus/news/supply-chain.md",
        "corpus/legal/lease-termination.md",
        "corpus/legal/data-protection.md",
        "corpus/legal/employment-notice.md",
        "corpus/legal/liability-limitation.md",
        "corpus/legal/intellectual-property.md"
    );

    private CorpusTestSupport() {}

    public static Path copyCorpusToTempDir() throws IOException {
        Path tempDir = Files.createTempDirectory("example-corpus-");
        for (String file : CORPUS_FILES) {
            Path target = tempDir.resolve(file.substring("corpus/".length()));
            Files.createDirectories(target.getParent());
            try (InputStream is = CorpusTestSupport.class.getClassLoader().getResourceAsStream(file)) {
                if (is == null) throw new IllegalStateException("Missing classpath resource: " + file);
                Files.copy(is, target);
            }
        }
        return tempDir;
    }

    public static int documentCount() {
        return CORPUS_FILES.size();
    }
}
