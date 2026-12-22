package br.com.orlandoburli.procurement.model.chat;

/** What a question gets: an answer, or the calls that wait for a decision. */
public sealed interface AnswerOutcome permits Answered, Paused {
}
