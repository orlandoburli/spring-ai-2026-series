package br.com.orlandoburli.procurement.model.judge;

import java.util.List;

/** An answer and what the model had in front of it, with personal data already masked. */
public record SampledAnswer(String question, List<String> evidence, String answer) {
}
