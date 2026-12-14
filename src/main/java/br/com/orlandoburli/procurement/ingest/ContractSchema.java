package br.com.orlandoburli.procurement.ingest;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Runs db/contrato.sql at startup. */
@Component
@Profile("!worker")
@ConditionalOnProperty(name = "procurement.contracts.schema", matchIfMissing = true)
class ContractSchema {

    ContractSchema(DataSource dataSource) {
        new ResourceDatabasePopulator(new ClassPathResource("db/contrato.sql")).execute(dataSource);
    }
}
