package br.com.orlandoburli.procurement.service;

import org.springframework.ai.tool.annotation.Tool;

/** Stands for the contract tools, without a database. */
class CountingTools {

    @Tool(description = "Count contracts")
    CountTotals agencyTotals(CountPeriod period) {
        return new CountTotals(30);
    }
}
