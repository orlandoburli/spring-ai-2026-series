package br.com.orlandoburli.procurement.client;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import br.com.orlandoburli.procurement.config.PncpProperties;

/**
 * Thin client for GET /v1/contratos on the PNCP public consultation API.
 * Returns the raw JSON page so nothing is lost before ingestion (part 3).
 */
@Component
public class PncpClient {

    private static final Log log = LogFactory.getLog(PncpClient.class);
    private static final DateTimeFormatter PNCP_DATE = DateTimeFormatter.BASIC_ISO_DATE; // AAAAMMDD

    private final RestClient http;
    private final PncpProperties props;

    public PncpClient(RestClient.Builder builder, PncpProperties props) {
        this.http = builder.baseUrl(props.baseUrl()).build();
        this.props = props;
    }

    /**
     * Fetches one page of contracts published on {@code day}.
     *
     * @return the JSON body, or {@code null} when the API answers 204 (no contracts)
     */
    @Nullable
    public String contractsPage(LocalDate day, int page) {
        return contractsPage(day, day, page, props.agencyCnpj());
    }

    /**
     * One page of the contracts published from {@code from} to {@code to}, of one agency
     * when a CNPJ is given. PNCP accepts up to a year in one request.
     */
    public @Nullable String contractsPage(LocalDate from, LocalDate to, int page, @Nullable String agencyCnpj) {
        String days = from.equals(to) ? from.toString() : from + " to " + to;
        Duration wait = props.backoff();
        for (int attempt = 1; ; attempt++) {
            try {
                ResponseEntity<String> response = http.get()
                        .uri(uri -> {
                            uri.path("/v1/contratos")
                                    .queryParam("dataInicial", PNCP_DATE.format(from))
                                    .queryParam("dataFinal", PNCP_DATE.format(to))
                                    .queryParam("pagina", page)
                                    .queryParam("tamanhoPagina", props.pageSize());
                            if (agencyCnpj != null && !agencyCnpj.isBlank()) {
                                uri.queryParam("cnpjOrgao", agencyCnpj);
                            }
                            return uri.build();
                        })
                        .retrieve()
                        .toEntity(String.class);

                if (response.getStatusCode() == HttpStatus.NO_CONTENT || response.getBody() == null) {
                    return null;
                }
                return response.getBody();
            }
            catch (RestClientException ex) {
                if (attempt >= props.maxAttempts()) {
                    throw new IllegalStateException(
                            "PNCP request failed for %s page %d after %d attempts".formatted(days, page, attempt), ex);
                }
                log.warn("PNCP request failed for %s page %d (attempt %d/%d): %s. Retrying in %s"
                        .formatted(days, page, attempt, props.maxAttempts(), ex.getMessage(), wait));
                sleep(wait);
                wait = wait.multipliedBy(2);
            }
        }
    }

    public static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", ex);
        }
    }
}
