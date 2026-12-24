package br.com.orlandoburli.procurement.component.guard;

import java.util.List;

/**
 * Every guard of the app, by the point where it runs. To plug a new one, write a method or
 * a class with the right shape and add it to {@link #standard}.
 *
 * @param questionFilter rewrites the question before anyone reads it
 * @param questionGuards may answer in place of the model; the first that does wins
 * @param toolResultFilter rewrites each text field a tool returns
 * @param answerGuards reject an answer, which is then asked for again
 * @param outputFilter rewrites the text that leaves the app
 */
public record Guardrails(TextFilter questionFilter, List<QuestionGuard> questionGuards,
        TextFilter toolResultFilter, List<AnswerGuard> answerGuards, TextFilter outputFilter) {

    public static Guardrails standard(QuestionClassifier classifier) {
        return new Guardrails(
                PersonalDataRedactor::tokenize,
                List.of(new ClassifierGuard(classifier)),
                TextFilter.chain(InjectionPatterns::remove, PersonalDataRedactor::tokenizeCpfs),
                List.of(PromptLeakGuard::problems),
                TextFilter.chain(TextFilter.ofText(UrlFilter::clean), PersonalDataRedactor::mask));
    }
}
