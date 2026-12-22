package br.com.orlandoburli.procurement.component.rag;

import java.util.List;

import org.springframework.ai.document.Document;

interface ComparedRetrieval {
    List<Document> retrieve(String question);
}
