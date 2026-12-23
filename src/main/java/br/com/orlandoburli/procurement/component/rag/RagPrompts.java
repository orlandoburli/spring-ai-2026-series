package br.com.orlandoburli.procurement.component.rag;

/** The prompts of the calls made before the search. */
public final class RagPrompts {

    public static final String REWRITE = """
        Rewrite the question below as a query for a {target} of Brazilian public procurement
        documents: laws, decrees and contracts published on PNCP.
        - Write the query in Portuguese, the language of the documents.
        - Use the terms the documents use, such as dispensa de licitação, pregão, registro de preços.
        - Keep every number, article, control number, state, place, amount and date exactly as written.
        - Drop greetings and context that do not change the answer.
        Reply with the query only.

        Question: {query}
        Query:""";

    private RagPrompts() {
    }
}
