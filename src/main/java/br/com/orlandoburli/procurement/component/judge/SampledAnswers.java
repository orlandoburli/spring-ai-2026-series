package br.com.orlandoburli.procurement.component.judge;

import java.util.ArrayList;
import java.util.List;

import br.com.orlandoburli.procurement.component.guard.PersonalDataRedactor;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import br.com.orlandoburli.procurement.model.chat.TurnLog;
import br.com.orlandoburli.procurement.model.judge.SampledAnswer;

/** Builds what the judge reads. It is a model too: it gets no CPF. */
final class SampledAnswers {

    private SampledAnswers() {
    }

    static SampledAnswer of(String question, TurnLog seen, String answer) {
        var tokens = new TokenMap();
        List<String> evidence = new ArrayList<>();
        seen.documents().forEach(d -> evidence.add(String.valueOf(d.getText())));
        seen.toolExchange().forEach(message -> evidence.addAll(ToolText.of(message)));
        return new SampledAnswer(PersonalDataRedactor.mask(question, tokens),
                evidence.stream().map(text -> PersonalDataRedactor.mask(text, tokens)).toList(),
                PersonalDataRedactor.mask(answer, tokens));
    }
}
