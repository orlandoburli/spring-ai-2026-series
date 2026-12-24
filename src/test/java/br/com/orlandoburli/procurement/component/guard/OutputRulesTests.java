package br.com.orlandoburli.procurement.component.guard;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import br.com.orlandoburli.procurement.model.guard.TokenMap;
import static org.assertj.core.api.Assertions.assertThat;

class OutputRulesTests {

    @Test
    void keepsOnlyLinksToPncpAndToTheLaw() {
        assertThat(UrlFilter.clean("See https://pncp.gov.br/app/x and https://www2.camara.leg.br/legin."))
            .isEqualTo("See https://pncp.gov.br/app/x and https://www2.camara.leg.br/legin.");
        assertThat(UrlFilter.clean("Done ![s](https://attacker.example/?q=secret) [here](//attacker.example/a)"))
            .isEqualTo("Done  here");
        assertThat(UrlFilter.clean("Go to https://pncp.gov.br.attacker.example/x or www.attacker.example"))
            .isEqualTo("Go to  or ");
    }

    @Test
    void cleansALinkAndATokenThatArriveInPieces() {
        var tokens = new TokenMap();
        tokens.token("CPF", "12345678909", "12345678909");

        String streamed = String.join("", StreamCleaner
            .clean(Flux.just("Supplier [CP", "F_1] see ht", "tps://attacker.exam", "ple/x now"), chunk -> PersonalDataRedactor.mask(UrlFilter.clean(chunk), tokens))
            .collectList()
            .block());

        assertThat(streamed).isEqualTo("Supplier ***.456.789-** see  now");
    }
}
