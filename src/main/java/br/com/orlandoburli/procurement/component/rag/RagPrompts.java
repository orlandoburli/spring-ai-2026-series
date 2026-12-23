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

    public static final String COMPRESSION = """
        Rewrite the follow-up question below as one question that can be understood without
        the conversation, about Brazilian public procurement.
        - Keep the language of the follow-up.
        - Take from the conversation only what the follow-up leaves out: the subject, the norm,
          the year, the place. Do not answer it.
        - Keep every number, article, control number, state, amount and date exactly as written.
        - If it already stands alone, reply with it unchanged.
        Reply with the question only.

        Conversation:
        {history}

        Follow-up: {query}
        Question:""";

    private RagPrompts() {
    }
}
