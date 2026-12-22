package br.com.orlandoburli.procurement.model.ingest;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.springframework.ai.document.Document;

public interface DocumentReading {
    List<Document> read(Path file) throws IOException;
}
