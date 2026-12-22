package br.com.orlandoburli.procurement.dao;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Runs db/contract.sql at startup. */
@Component
@Profile("!worker")
@ConditionalOnProperty(name = "procurement.contracts.schema", matchIfMissing = true)
public class ContractSchema {

    public ContractSchema(DataSource dataSource) {
        new ResourceDatabasePopulator(new ClassPathResource("db/contract.sql")).execute(dataSource);
    }
}
