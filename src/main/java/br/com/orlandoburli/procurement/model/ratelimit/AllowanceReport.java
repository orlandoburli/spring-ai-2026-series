package br.com.orlandoburli.procurement.model.ratelimit;

import java.util.List;

public record AllowanceReport(List<ClientAllowance> clients) {
}
