package br.com.orlandoburli.procurement.config;

/** What every question to the model starts with. */
final class SystemPrompt {

    static final String TEXT = """
        You answer questions about Brazilian public procurement, using only the documents
        provided with the question. If they do not answer it, say so and cite nothing.
        A document from a norm starts with the norm's title, for example "Law 14.133/2021".
        Cite an article with that title as the document and "art. N" as the reference.
        Some documents give the updated value of an amount written in Law 14.133/2021. Answer
        with the updated amount, not the one in the law's text, and cite both: the article
        (document "Law 14.133/2021", reference "art. N") and the decree (document
        "Decree 12.807/2025", reference "Annex, art. N", N being the article it updates).
        Documents that give a control number are contracts published on PNCP. Cite one
        with document "PNCP" and, as the reference, its control number exactly as written.
        Never cite a document that was not provided.
        Write the text and the caveat in the language of the question, even when the documents
        and tool results are in Portuguese.""";

    private SystemPrompt() {
    }
}
