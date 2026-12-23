package br.com.orlandoburli.procurement.component.guard;

import br.com.orlandoburli.procurement.model.guard.TokenMap;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PersonalDataRedactorTests {

    private final TokenMap tokens = new TokenMap();

    @Test
    void acceptsOnlyACpfWhoseCheckDigitsAreRight() {
        assertThat(CpfNumbers.valid("12345678909")).isTrue();
        assertThat(CpfNumbers.valid("12345678900")).isFalse();
        assertThat(CpfNumbers.valid("11111111111")).isFalse();
        assertThat(PersonalDataRedactor.tokenize("number 123.456.789-00", tokens)).isEqualTo("number 123.456.789-00");
    }

    @Test
    void tokenizesPersonalDataAndGivesOneTokenToOnePerson() {
        String redacted = PersonalDataRedactor.tokenize(
                "CPF 123.456.789-09, again 12345678909, mail ana@example.com, phone (66) 99999-1234", tokens);

        assertThat(redacted).isEqualTo("CPF [CPF_1], again [CPF_1], mail [EMAIL_1], phone [PHONE_1]");
        assertThat(tokens.restore("[CPF_1] [EMAIL_1]")).isEqualTo("123.456.789-09 ana@example.com");
    }

    @Test
    void leavesCnpjControlNumbersAmountsAndDatesAlone() {
        String text = "CNPJ 03.533.064/0001-46 or 03533064000146, contract 15023922000124-2-000123/2026, "
                + "R$ 12345678.90 on 2026-11-30, Law 14.133/2021";

        assertThat(PersonalDataRedactor.tokenize(text, tokens)).isEqualTo(text);
    }

    @Test
    void masksTokensAndFullCpfs() {
        String redacted = PersonalDataRedactor.tokenize("123.456.789-09", tokens);

        assertThat(PersonalDataRedactor.mask(redacted + " and 12345678909", tokens))
            .isEqualTo("***.456.789-** and ***.456.789-**");
        assertThat(PersonalDataRedactor.forStorage("[EMAIL_1] [PHONE_2]", tokens)).isEqualTo("[EMAIL] [PHONE]");
    }
}
