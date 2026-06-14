package io.casehub.examples.rag;

import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import io.casehub.corpus.zip.CorpusConfig;
import io.casehub.corpus.zip.ZipChangeSource;
import io.casehub.corpus.zip.ZipCorpusStore;
import io.casehub.rag.CorpusRef;
import io.casehub.rag.CursorStore;
import io.casehub.rag.EmbeddingIngestor;
import io.casehub.rag.runtime.CorpusIngestionBinding;
import io.casehub.rag.runtime.CorpusIngestionService;
import io.casehub.rag.runtime.YamlFrontmatterExtractor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class ZipCorpusIngestDemo {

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

    public static void run(EmbeddingIngestor ingestor, CursorStore cursorStore, Path corpusDir) throws IOException {
        var config = new CorpusConfig("zip-examples", corpusDir, 4096);
        var store = new ZipCorpusStore(config);

        System.out.println("=== Writing documents to ZIP corpus ===");
        for (String file : CORPUS_FILES) {
            try (InputStream is = ZipCorpusIngestDemo.class.getClassLoader().getResourceAsStream(file)) {
                if (is == null) throw new IllegalStateException("Missing classpath resource: " + file);
                String relativePath = file.substring("corpus/".length());
                store.append(relativePath, is.readAllBytes());
            }
        }

        var changeSource = new ZipChangeSource(store);
        var binding = new CorpusIngestionBinding(
            "zip-examples",
            new CorpusRef("demo-tenant", "zip-examples"),
            changeSource,
            store,
            new YamlFrontmatterExtractor()
        );

        var service = new CorpusIngestionService(ingestor, cursorStore);
        DocumentSplitter splitter = DocumentSplitters.recursive(500, 50);

        System.out.println("=== Ingesting from ZIP corpus ===");
        service.processBinding(binding, splitter);
        System.out.println("Ingestion complete.");
    }
}
